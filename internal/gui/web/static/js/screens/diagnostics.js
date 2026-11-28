import { t, tp, formatNumber, formatDateTime, noticeText } from "../i18n.js";

/* The Diagnostics screen (inventory §Diagnostics, D16/D17): the action row
 * (`Re-run checks`, `Copy details`, `Open log folder`, `Cleanup…`), the
 * service card (the SCM state and Start/Stop via UAC), the results list of
 * friendly check cards with status chips, and the status line.
 *
 * Everything renders from the store's state envelopes; actions go through
 * the transport and the screen re-renders from the next envelope — "" means
 * accepted, never completed (T1.7). The doctor suite runs in-process in the
 * controller (doctor_run) on the first visit only, and the previous report
 * survives later visits until `Re-run checks` (inventory §Diagnostics); the
 * first-visit decision waits for a state envelope so a page that already
 * carries a report never re-runs the suite.
 *
 * Copy details is UI-side: `navigator.clipboard.writeText` with the
 * controller-rendered payload (`doctor.details`: the app version, a blank
 * line, the full report JSON). Its success/failure notices and the cleanup
 * busy guard are screen-local; the cleanup/service outcomes arrive as the
 * controller's `diagnostics_notice`.
 *
 * The service card and the elevated actions are D17/D16: the Windows shell
 * owns the UAC calls and publishes `service` (installed/state/busy) and the
 * notices; the dev harness substitutes stub implementations. Start/Stop are
 * inert while an action is in flight (the wire's `service.busy`, plus a
 * click-to-wire guard), and the shell is the authoritative guard.
 *
 * Wording authority: the action labels and widths, the chip words (OK,
 * Warning, Failed, Skipped), the three status-line summary forms, the
 * placeholders (`Checking…`, `No checks yet.`), the copy notices and the
 * check-card anatomy (`Fix: <remediation>` only for Warning/Failed) come
 * from inventory §Diagnostics. The service card and cleanup dialog copy are
 * T3.3 rulings (D16/D17), worded around the CLI's cleanup result text.
 *
 * The router links css/screens/diagnostics.css from the registry entry.
 */

// Screen-local notice lifetime (the inventory's 10 s rule for copy results).
const COPY_NOTICE_MS = 10000;

// The cleanup busy guard's settle (the T2.2/T3.1 house pattern): a cleanup
// whose completion evidence repeats byte-for-byte stops blocking after this
// long; the shell's own in-flight guard stays authoritative.
const CLEANUP_SETTLE_MS = 3000;

// The click-to-wire guard for Start/Stop: covers the window between the
// click and the controller's `service.busy` reaching the screen.
const SERVICE_CLICK_MS = 1500;

// List scrolling: the wheel's three items per notch (inventory §Diagnostics
// "List keyboard"); smaller deltas are trackpad-scale and scroll natively.

// unmount()'s teardown, assigned by mount (the router mounts one screen at a
// time, so one slot is enough).
let cleanup = null;

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

/** The inventory's run summary: failed wording (bad), warning wording
 * (warn), or `All N check(s) passed` (good). */
function summaryLine(checks) {
  let failed = 0;
  let warned = 0;
  let skipped = 0;
  for (const check of checks) {
    if (check.status === "fail") failed += 1;
    else if (check.status === "warn") warned += 1;
    else if (check.status === "skip") skipped += 1;
  }
  const ok = checks.length - failed - warned - skipped;
  const checksWord = tp("diagnostics.checks", checks.length, {
    checks: formatNumber(checks.length),
  });
  const warningsWord = tp("diagnostics.warnings", warned, {
    warnings: formatNumber(warned),
  });
  if (failed > 0) {
    return {
      text: t("diagnostics.summary.failed", {
        checks: checksWord,
        failed: formatNumber(failed),
        warnings: warningsWord,
      }),
      tone: "bad",
    };
  }
  if (warned > 0) {
    return {
      text: t("diagnostics.summary.warn", {
        checks: checksWord,
        ok: formatNumber(ok),
        warnings: warningsWord,
        skipped: formatNumber(skipped),
      }),
      tone: "warn",
    };
  }
  return { text: t("diagnostics.summary.all", { checks: checksWord }), tone: "good" };
}

/** The localized chip word for one doctor status. */
function statusWord(status) {
  return t(("diagnostics.status.") + status);
}

/** One grouped result card: a quiet heading, count and its check rows. */
function groupCard(title, count, checks, kind) {
  const card = el("section", "card diag__group-card diag__group-card--" + kind);
  const head = el("div", "diag__group-head");
  head.append(
    el("h3", "diag__group-title", title),
    el("span", "diag__group-count", formatNumber(count)),
  );
  const rows = el("ul", "diag__rows");
  for (const check of checks) rows.append(checkBlock(check, kind !== "attention"));
  card.append(head, rows);
  return card;
}

/** One check block: title + status chip, then up to three small lines. */
function checkBlock(check, compact) {
  const item = el("li", compact ? "diag__check diag__check--compact" : "diag__check");
  item.dataset.check = check.name || "";

  const head = el("div", "diag__check-head");
  const title = el("p", "diag__check-title", check.title || check.name || "");
  title.dir = "ltr";
  head.append(title);
  const word = check.status ? statusWord(check.status) : (check.status_word || "");
  const chip = el("span", "chip diag__check-chip", word);
  if (check.tone) chip.dataset.tone = check.tone;
  head.append(chip);
  item.append(head);

  if (!compact && check.explanation) {
    const explanation = el("p", "diag__check-line", check.explanation);
    explanation.dir = "ltr";
    item.append(explanation);
  }
  if (check.detail) {
    const detail = el("p", "diag__check-line", check.detail);
    detail.dir = "ltr";
    item.append(detail);
  }
  if (check.remediation && (check.status === "warn" || check.status === "fail")) {
    const fix = el("p", "diag__check-line diag__check-fix");
    // The label is localized, the remediation stays the English doctor fact;
    // the bdi keeps the fact intact without turning the whole line LTR.
    fix.dir = "auto";
    fix.append(t("diagnostics.fix") + " ", el("bdi", null, check.remediation));
    if (check.tone) fix.dataset.tone = check.tone;
    item.append(fix);
  }
  return item;
}

/** The service card's rendering model for one State.Service snapshot. */
function serviceView(service) {
  const s = service || {};
  const state = String(s.state || "").toLowerCase();
  const installed = !!s.installed;
  const busy = !!s.busy;
  const view = {
    chip: t("diagnostics.service.unknown"),
    tone: "",
    detail: t("diagnostics.service.detail"),
    start: false,
    stop: false,
  };
  switch (state) {
    case "running":
      view.chip = t("diagnostics.service.running");
      view.tone = "good";
      view.stop = true;
      break;
    case "stopped":
      view.chip = t("diagnostics.service.stopped");
      view.tone = "warn";
      view.start = true;
      break;
    case "start pending":
      view.chip = t("diagnostics.service.starting");
      break;
    case "stop pending":
      view.chip = t("diagnostics.service.stopping");
      break;
    case "paused":
      view.chip = t("diagnostics.service.paused");
      view.tone = "warn";
      view.stop = true;
      break;
    case "not installed":
      view.chip = t("diagnostics.service.not_installed");
      view.tone = "warn";
      view.detail = t("diagnostics.service.not_installed_detail");
      break;
    case "":
      break;
    default:
      view.chip = state.charAt(0).toUpperCase() + state.slice(1);
      break;
  }
  if (busy || !installed) {
    view.start = false;
    view.stop = false;
  }
  return view;
}

/** The notice identity used by the cleanup busy guard. */
function noticeMark(notice) {
  if (!notice) return "";
  return JSON.stringify({
    code: notice.code || "",
    params: notice.params || {},
    tone: notice.tone || "",
  });
}

/** Build the screen's DOM and return its element references. */
function build(host) {
  const root = el("div", "diag");

  // Action row (inventory order, then the D16 Cleanup… action).
  const rerun = el("button", "button button--tonal diag__rerun", t("diagnostics.rerun"));
  rerun.type = "button";
  rerun.id = "diag-rerun";
  const copy = el("button", "button button--tonal diag__copy", t("diagnostics.copy"));
  copy.type = "button";
  copy.id = "diag-copy";
  const openFolder = el("button", "button button--tonal diag__open", t("logs.open_folder"));
  openFolder.type = "button";
  openFolder.id = "diag-open-folder";
  const cleanupBtn = el("button", "button button--tonal diag__cleanup", t("diagnostics.cleanup"));
  cleanupBtn.type = "button";
  cleanupBtn.id = "diag-cleanup";
  const actions = el("div", "diag__actions");
  actions.append(rerun, copy, openFolder, cleanupBtn);

  // The run summary: the last completion time above four status counts and
  // the action row. It stays visible before the first run so Re-run and the
  // other actions are never unavailable.
  const summary = el("section", "card card--raised diag__summary");
  const summaryHead = el("div", "diag__summary-head");
  const summaryLabel = el("p", "eyebrow", t("diagnostics.summary.title"));
  const summaryTime = el("p", "diag__summary-time");
  summaryHead.append(summaryLabel, summaryTime);
  const stats = el("div", "diag__stats");
  const statValues = new Map();
  for (const [key, labelKey] of [
    ["fail", "diagnostics.count.failed"],
    ["warn", "diagnostics.count.warning"],
    ["ok", "diagnostics.count.passed"],
    ["skip", "diagnostics.count.skipped"],
  ]) {
    const stat = el("div", "diag__stat");
    stat.dataset.status = key;
    const value = el("p", "diag__stat-value", "0");
    const label = el("p", "diag__stat-label", t(labelKey));
    stat.append(value, label);
    stats.append(stat);
    statValues.set(key, value);
  }
  summary.append(summaryHead, stats, actions);

  // The service card (D17): state chip, explanation, Start/Stop.
  const serviceCard = el("section", "card diag__service");
  serviceCard.id = "diag-service";
  serviceCard.setAttribute("aria-label", t("diagnostics.service.title"));
  const serviceHead = el("div", "diag__service-head");
  serviceHead.append(el("p", "diag__service-title", t("diagnostics.service.title")));
  const serviceChip = el("span", "chip diag__service-chip", t("diagnostics.service.unknown"));
  serviceChip.id = "diag-service-chip";
  serviceHead.append(serviceChip);
  const serviceDetail = el("p", "diag__service-detail", t("diagnostics.service.detail"));
  serviceDetail.id = "diag-service-detail";
  const serviceActions = el("div", "diag__service-actions");
  const serviceStart = el("button", "button button--tonal diag__service-start", t("diagnostics.service.start"));
  serviceStart.type = "button";
  serviceStart.id = "diag-service-start";
  const serviceStop = el("button", "button button--tonal diag__service-stop", t("diagnostics.service.stop"));
  serviceStop.type = "button";
  serviceStop.id = "diag-service-stop";
  serviceActions.append(serviceStart, serviceStop);
  serviceCard.append(serviceHead, serviceDetail, serviceActions);

  // The results grid: attention spans the row, skipped/passed share the
  // second row above 1024 px. The page scrolls, not an inner list.
  const results = el("div", "diag__results");
  results.id = "diag-results";
  results.setAttribute("aria-label", t("diagnostics.list_aria"));

  // The quiet placeholder in place of the card while there is nothing to
  // show: `Checking…` while a run is in flight, `No checks yet.` before the
  // first one.
  const empty = el("p", "diag__empty", t("diagnostics.no_checks"));
  empty.id = "diag-empty";

  const status = el("p", "diag__status");
  status.setAttribute("aria-live", "polite");
  status.hidden = true;
  const details = el("p", "diag__details");
  details.dir = "ltr";
  details.hidden = true;

  // The cleanup confirmation: the shared house dialog pattern, driven
  // natively; the confirm changes system network state, so it carries the
  // loss colour (the account sign-out pattern).
  const dialog = el("dialog", "dialog diag__dialog");
  const title = el("h2", "dialog__title", t("diagnostics.cleanup.title"));
  title.id = "diag-cleanup-title";
  const question = el("p", "dialog__body", t("diagnostics.cleanup.question"));
  question.id = "diag-cleanup-question";
  const detail = el("p", "dialog__body", t("diagnostics.cleanup.detail"));
  detail.id = "diag-cleanup-detail";
  dialog.setAttribute("aria-labelledby", title.id);
  dialog.setAttribute("aria-describedby", question.id + " " + detail.id);
  const cancel = el("button", "button button--tonal diag__cleanup-cancel", t("common.cancel"));
  cancel.type = "button";
  cancel.id = "diag-cleanup-cancel";
  const confirm = el("button", "button button--danger diag__cleanup-confirm", t("diagnostics.cleanup"));
  confirm.type = "button";
  confirm.id = "diag-cleanup-confirm";
  const dialogActions = el("div", "dialog__actions");
  dialogActions.append(cancel, confirm);
  dialog.append(title, question, detail, dialogActions);

  // The status notice belongs directly under the summary: it reports the run,
  // cleanup and service outcomes, so it must be visible without scrolling.
  root.append(summary, status, details, serviceCard, results, empty, dialog);
  host.append(root);

  return {
    root: root,
    rerun: rerun,
    copy: copy,
    openFolder: openFolder,
    cleanupBtn: cleanupBtn,
    summary: summary,
    summaryTime: summaryTime,
    stats: stats,
    statValues: statValues,
    serviceChip: serviceChip,
    serviceDetail: serviceDetail,
    serviceStart: serviceStart,
    serviceStop: serviceStop,
    results: results,
    empty: empty,
    status: status,
    details: details,
    dialog: dialog,
    cancel: cancel,
    confirm: confirm,
  };
}

export default {
  mount(host, ctx) {
    const ui = build(host);

    // Per-mount view state; the doctor report itself lives in the
    // controller (it survives screen visits).
    const view = {
      renderKey: null,
      statusText: null,
      statusTone: null,
      statusDetail: null,
      statusCode: null,
      statusVerb: null,
      copyNotice: "",
      copyError: "",
      copyErrorDetail: "",
      copyTimer: 0,
      cleanupBusy: false,
      cleanupMark: "",
      cleanupTimer: 0,
      serviceClick: false,
      serviceTimer: 0,
      firstVisit: true,
    };

    let disposed = false;

    // ------------------------------------------------------------- doctor

    /** Whether the wire says a doctor run is in flight. */
    function doctorRunning() {
      const doctor = ctx.store.get().doctor;
      return !!(doctor && doctor.running);
    }

    function runDoctor() {
      ctx.send("doctor_run", {}).then(function (err) {
        if (err) console.warn("kumiho: doctor run refused: " + err);
      });
    }

    /**
     * The inventory's first-visit rule: run the suite once, and only when no
     * report exists yet (later visits keep the previous report until Re-run).
     * The decision waits for the first state envelope, so a reload of a page
     * that already holds a report never re-runs the suite.
     */
    function maybeFirstRun() {
      if (!view.firstVisit) return;
      if (!ctx.store.hasState()) return;
      view.firstVisit = false;
      if (ctx.store.get().doctor) return;
      runDoctor();
    }

    /** The list's render key: the running flag plus the projected checks. */
    function listKey(doctor) {
      return (doctor && doctor.running ? "1" : "0") + "\u0000" +
        JSON.stringify((doctor && doctor.checks) || []);
    }

    function showPlaceholder(text) {
      ui.results.hidden = true;
      ui.empty.hidden = false;
      if (ui.empty.textContent !== text) ui.empty.textContent = text;
    }

    function rebuildList(running, checks) {
      if (running) {
        showPlaceholder(t("diagnostics.checking"));
        return;
      }
      if (checks.length === 0) {
        showPlaceholder(t("diagnostics.no_checks"));
        return;
      }
      const attention = checks.filter(function (check) {
        return check.status === "fail" || check.status === "warn";
      });
      const skipped = checks.filter(function (check) { return check.status === "skip"; });
      const passed = checks.filter(function (check) { return check.status === "ok"; });
      const fragment = document.createDocumentFragment();
      if (attention.length > 0) {
        fragment.append(groupCard(
          t("diagnostics.attention.title"),
          attention.length,
          attention,
          "attention",
        ));
      }
      if (skipped.length > 0) {
        fragment.append(groupCard(
          t("diagnostics.skipped.title"),
          skipped.length,
          skipped,
          "skipped",
        ));
      }
      if (passed.length > 0) {
        fragment.append(groupCard(
          t("diagnostics.passed.title"),
          passed.length,
          passed,
          "passed",
        ));
      }
      ui.results.replaceChildren(fragment);
      ui.empty.hidden = true;
      ui.results.hidden = false;
    }

    function renderSummary(doctor) {
      const running = !!(doctor && doctor.running);
      const checks = (doctor && doctor.checks) || [];
      ui.summary.hidden = false;
      ui.summaryTime.textContent = running
        ? t("diagnostics.checking")
        : doctor
          ? (doctor.finished_at
            ? t("diagnostics.summary.meta", {
              checks: tp("diagnostics.checks", checks.length, { checks: formatNumber(checks.length) }),
              time: t("diagnostics.summary.finished", { time: formatDateTime(doctor.finished_at) }),
            })
            : t("diagnostics.summary.meta", {
              checks: tp("diagnostics.checks", checks.length, { checks: formatNumber(checks.length) }),
              time: "",
            }))
          : t("diagnostics.summary.not_run");
      const counts = { ok: 0, warn: 0, fail: 0, skip: 0 };
      for (const check of checks) {
        if (counts[check.status] !== undefined) counts[check.status] += 1;
      }
      for (const [status, node] of ui.statValues) {
        node.textContent = running || !doctor ? "—" : formatNumber(counts[status]);
      }
      ui.stats.hidden = running;
    }

    function renderList(snapshot) {
      const doctor = snapshot.doctor || null;
      const key = listKey(doctor);
      if (key === view.renderKey) return;
      view.renderKey = key;
      rebuildList(!!(doctor && doctor.running), (doctor && doctor.checks) || []);
    }

    // --------------------------------------------------------------- copy

    function copyText(text) {
      if (!navigator.clipboard || typeof navigator.clipboard.writeText !== "function") {
        return Promise.reject(new Error("the clipboard is not available"));
      }
      return navigator.clipboard.writeText(text).then(
        function () {},
        function (err) {
          throw new Error((err && err.message) || "the clipboard refused the text");
        }
      );
    }

    function clearCopyState() {
      view.copyNotice = "";
      view.copyError = "";
      view.copyErrorDetail = "";
      clearTimeout(view.copyTimer);
      view.copyTimer = 0;
    }

    function onCopy() {
      const doctor = ctx.store.get().doctor;
      if (!doctor || doctor.running || !(doctor.checks || []).length) return;
      copyText(doctor.details || "").then(
        function () {
          view.copyError = "";
          view.copyErrorDetail = "";
          view.copyNotice = t("diagnostics.copy.done");
          clearTimeout(view.copyTimer);
          view.copyTimer = setTimeout(function () {
            view.copyTimer = 0;
            view.copyNotice = "";
            render();
          }, COPY_NOTICE_MS);
          render();
        },
        function (err) {
          view.copyNotice = "";
          clearTimeout(view.copyTimer);
          view.copyTimer = 0;
          view.copyError = t("diagnostics.copy.failed");
          view.copyErrorDetail = err.message;
          render();
        }
      );
    }

    function onRerun() {
      if (doctorRunning()) return;
      clearCopyState();
      runDoctor();
    }

    function onOpenFolder() {
      ctx.send("open_logs_folder", { notice: "diagnostics" }).then(function (err) {
        if (err) console.warn("kumiho: open logs folder refused: " + err);
      });
    }

    // ------------------------------------------------------------ cleanup

    function endCleanup() {
      view.cleanupBusy = false;
      clearTimeout(view.cleanupTimer);
      view.cleanupTimer = 0;
    }

    function beginCleanup() {
      view.cleanupBusy = true;
      view.cleanupMark = noticeMark(ctx.store.get().diagnostics_notice);
      clearTimeout(view.cleanupTimer);
      view.cleanupTimer = setTimeout(function () {
        view.cleanupTimer = 0;
        if (view.cleanupBusy) {
          endCleanup();
          render();
        }
      }, CLEANUP_SETTLE_MS);
      render();
    }

    function openDialog() {
      if (ui.dialog.open) return;
      ui.dialog.showModal();
      // Cancel takes focus when the popup opens (the account dialog rule).
      ui.cancel.focus();
    }

    function closeDialog(refocus) {
      if (ui.dialog.open) ui.dialog.close();
      if (refocus) returnFocus();
    }

    /** Focus returns to the trigger when it can still take focus. */
    function returnFocus() {
      if (!ui.cleanupBtn.disabled) {
        ui.cleanupBtn.focus();
        return;
      }
      if (!ui.rerun.disabled) ui.rerun.focus();
    }

    function onCleanup() {
      if (ui.cleanupBtn.disabled) return;
      openDialog();
    }

    function onCleanupConfirm() {
      closeDialog(false);
      beginCleanup();
      ctx.send("cleanup", {}).then(function (err) {
        if (!err) return;
        endCleanup();
        render();
        console.warn("kumiho: cleanup refused: " + err);
      });
    }

    // ------------------------------------------------------------ service

    function endServiceClick() {
      view.serviceClick = false;
      clearTimeout(view.serviceTimer);
      view.serviceTimer = 0;
    }

    function beginServiceClick() {
      view.serviceClick = true;
      clearTimeout(view.serviceTimer);
      view.serviceTimer = setTimeout(function () {
        view.serviceTimer = 0;
        view.serviceClick = false;
        render();
      }, SERVICE_CLICK_MS);
      render();
    }

    function onService(start) {
      if (view.serviceClick) return;
      beginServiceClick();
      ctx.send(start ? "service_start" : "service_stop", {}).then(function (err) {
        if (!err) return;
        endServiceClick();
        render();
        console.warn("kumiho: service action refused: " + err);
      });
    }

    function renderService(snapshot) {
      const v = serviceView(snapshot.service);
      if (ui.serviceChip.textContent !== v.chip) ui.serviceChip.textContent = v.chip;
      if (v.tone) ui.serviceChip.dataset.tone = v.tone;
      else delete ui.serviceChip.dataset.tone;
      if (ui.serviceDetail.textContent !== v.detail) ui.serviceDetail.textContent = v.detail;
      const startDisabled = view.serviceClick || !v.start;
      const stopDisabled = view.serviceClick || !v.stop;
      if (ui.serviceStart.disabled !== startDisabled) ui.serviceStart.disabled = startDisabled;
      if (ui.serviceStop.disabled !== stopDisabled) ui.serviceStop.disabled = stopDisabled;
    }

    // ------------------------------------------------------------- status

    /**
     * The status line, the inventory's priority: Running health checks... →
     * error → 10 s notice → run summary. The copy failure is a persistent
     * error; a bad controller notice (cleanup/service) persists until the
     * next run replaces it. The line is empty before the first run.
     */
    function statusLine(snapshot) {
      const doctor = snapshot.doctor || null;
      if (doctor && doctor.running) {
        return { text: t("diagnostics.running"), tone: "", detail: "" };
      }
      if (view.copyError) {
        return { text: view.copyError, tone: "bad", detail: view.copyErrorDetail };
      }
      const notice = snapshot.diagnostics_notice;
      if (notice && notice.tone === "bad") {
        const presentation = noticeText(notice);
        return {
          text: presentation.text,
          tone: "bad",
          detail: presentation.detail,
          code: notice.code || "",
          verb: (notice.params && notice.params.verb) || "",
        };
      }
      if (notice) {
        const presentation = noticeText(notice);
        if (presentation.text) {
          const tone = notice.tone === "good" || notice.tone === "warn" ? notice.tone : "";
          return {
            text: presentation.text,
            tone: tone,
            detail: presentation.detail,
            code: notice.code || "",
            verb: (notice.params && notice.params.verb) || "",
          };
        }
      }
      if (view.copyNotice) {
        return { text: view.copyNotice, tone: "good", detail: "", code: "diagnostics.copy.done" };
      }
      const checks = (doctor && doctor.checks) || [];
      if (checks.length > 0) return Object.assign(summaryLine(checks), { detail: "" });
      return { text: "", tone: "", detail: "" };
    }

    function renderStatus(snapshot) {
      const line = statusLine(snapshot);
      const code = line.code || "";
      const verb = line.verb || "";
      if (line.text === view.statusText && line.tone === view.statusTone &&
          line.detail === view.statusDetail && code === view.statusCode &&
          verb === view.statusVerb) return;
      view.statusText = line.text;
      view.statusTone = line.tone;
      view.statusDetail = line.detail;
      view.statusCode = code;
      view.statusVerb = verb;
      ui.status.textContent = line.text;
      ui.status.title = line.text;
      if (line.tone) ui.status.dataset.tone = line.tone;
      else delete ui.status.dataset.tone;
      if (code) ui.status.dataset.code = code;
      else delete ui.status.dataset.code;
      if (verb) ui.status.dataset.verb = verb;
      else delete ui.status.dataset.verb;
      ui.status.hidden = line.text === "";
      ui.details.textContent = line.detail;
      ui.details.hidden = line.detail === "";
    }

    function renderButtons(snapshot) {
      const doctor = snapshot.doctor || null;
      const running = !!(doctor && doctor.running);
      const finished = !running && !!(doctor && (doctor.checks || []).length);
      if (ui.rerun.disabled !== running) ui.rerun.disabled = running;
      if (ui.copy.disabled !== !finished) ui.copy.disabled = !finished;
      if (ui.cleanupBtn.disabled !== view.cleanupBusy) ui.cleanupBtn.disabled = view.cleanupBusy;
    }

    function render() {
      const snapshot = ctx.store.get();
      const doctor = snapshot.doctor || null;
      // A fresh run clears the stale copy result (the walk-era run reset).
      if (doctor && doctor.running && (view.copyNotice || view.copyError)) clearCopyState();
      // The cleanup guard ends as soon as the outcome notice moves; the
      // service click guard hands over to the wire's busy flag.
      if (view.cleanupBusy && noticeMark(snapshot.diagnostics_notice) !== view.cleanupMark) endCleanup();
      if (view.serviceClick && snapshot.service && snapshot.service.busy) endServiceClick();
      renderList(snapshot);
      renderSummary(doctor);
      renderService(snapshot);
      renderButtons(snapshot);
      renderStatus(snapshot);
      maybeFirstRun();
    }

    ui.rerun.addEventListener("click", onRerun);
    ui.copy.addEventListener("click", onCopy);
    ui.openFolder.addEventListener("click", onOpenFolder);
    ui.cleanupBtn.addEventListener("click", onCleanup);
    ui.cancel.addEventListener("click", function () {
      closeDialog(true);
    });
    ui.confirm.addEventListener("click", onCleanupConfirm);
    // Esc closes the dialog natively (cancel → close); every close returns
    // focus to the trigger.
    ui.dialog.addEventListener("close", function () {
      if (disposed) return;
      returnFocus();
      render();
    });
    ui.serviceStart.addEventListener("click", function () {
      onService(true);
    });
    ui.serviceStop.addEventListener("click", function () {
      onService(false);
    });

    // The capture hint opens the dialog on mount (`?state=cleanup-confirm`,
    // scripts/visual/README.md).
    if (ctx.hint === "cleanup-confirm") openDialog();

    const unsubscribe = ctx.store.subscribe(render);

    // Teardown: the timers, the store subscription and an open dialog
    // outlive the screen's nodes (the router replaces the host's children
    // next).
    cleanup = function () {
      disposed = true;
      unsubscribe();
      clearTimeout(view.copyTimer);
      clearTimeout(view.cleanupTimer);
      clearTimeout(view.serviceTimer);
      if (ui.dialog.open) ui.dialog.close();
    };
  },

  unmount() {
    if (cleanup) cleanup();
    cleanup = null;
  },
};
