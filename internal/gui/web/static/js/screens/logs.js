import { t, tp, formatNumber, noticeText } from "../i18n.js";

/* The Logs screen (inventory §Logs): the level button (debug → info → warn →
 * error), the Follow toggle, Refresh, the Search row with Clear / Export /
 * Open log folder right-aligned, the log console (card, 24-unit lines, newest
 * at the bottom, tinted by level) and the status line.
 *
 * Everything renders from the store's state envelopes (the controller
 * projection); actions go through the transport and the screen re-renders
 * from the next envelope — "" means accepted, never completed (T1.7). The
 * controller owns the retained buffer (the snapshot merged with live entries,
 * capped at 2000) and the subscription: on mount the screen seeds from the
 * ring (`logs_snapshot`) and subscribes (`logs_subscribe`) at the selected
 * level; on unmount it unsubscribes. The level filter and the search are
 * applied client-side for display (the walk model's rule), while the level
 * also drives the snapshot/subscribe level — changing it re-seeds the buffer
 * at the new level, per the inventory.
 *
 * The `logs_loaded` flag (T3.2) distinguishes "Loading logs..." from a
 * settled empty ring: `logs` is omitted from the wire both before the first
 * snapshot and when the loaded ring is empty, so the flag is the only honest
 * loading signal (the same shape LocationsLoaded has).
 *
 * Follow is the console's auto-tail: any scroll away from the tail turns it
 * off and reaching the tail turns it back on (the scroll position is the
 * single source of truth, so the button word always matches); the Follow
 * button, the level button and the search input jump back to the tail, which
 * turns it on. The console is a role=log region with aria-live off — a
 * streaming 2000-line console must not fire screen-reader announcements —
 * focusable for the inventory's keyboard scrolling. Rows wrap instead of
 * ellipsizing so a long message is never hidden.
 *
 * The screen keeps level/search/follow for the session (module-level state,
 * the walk-era "kept for the next visit" behavior): defaults each launch are
 * level info, follow on, empty search (inventory §Logs, never persisted).
 *
 * Wording authority: the button labels, the status-line priority, the count
 * texts, both placeholder lines and the exact notice strings come from
 * inventory §Logs; the export/open-folder notices and errors are the
 * controller's (T3.2 rulings).
 *
 * The router links css/screens/logs.css from the registry entry.
 */

// The four minimum-level filters. "All" is the engine's debug minimum; the
// chips are the only level control (the toolbar has no duplicate cycle).
const FILTERS = [
  { level: "debug", label: "logs.filter.all" },
  { level: "info", label: "logs.filter.info" },
  { level: "warn", label: "logs.filter.warn" },
  { level: "error", label: "logs.filter.error" },
];

// The engine/controller level order, used only to rank a line against the
// selected minimum.
const LEVELS = ["debug", "info", "warn", "error"];

// The three-letter level tag carried in every line (logging.Level.Tag3):
// severity never rests on colour alone.
const TAG3 = { debug: "DBG", info: "INF", warn: "WRN", error: "ERR" };

// Console metrics: the inventory's 24-unit rows and the wheel's three rows
// per notch; smaller deltas are trackpad-scale and scroll natively.
const ROW_PX = 24;
const WHEEL_ROWS = 3;
const WHEEL_NOTCH_MIN = 40;

// How close to the tail still counts as "at the tail" (sub-pixel rounding).
const TAIL_EPSILON_PX = 4;

// The session-local view state (inventory §Logs "Data sources": defaults each
// launch, never persisted).
const session = { level: "info", follow: true, search: "" };

// unmount()'s teardown, assigned by mount (the router mounts one screen at a
// time, so one slot is enough).
let cleanup = null;

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

/** The level's filter rank; an unknown name sorts as info (never matches). */
function levelRank(level) {
  const index = LEVELS.indexOf(level);
  return index < 0 ? 1 : index;
}

/** The visible entries: level minimum + case-insensitive tag/message search. */
function filterEntries(entries, level, search) {
  const min = levelRank(level);
  const query = String(search || "").trim().toLowerCase();
  const rows = [];
  for (const entry of entries) {
    if (levelRank(entry.level) < min) continue;
    if (query !== "") {
      const haystack = String(entry.tag || "").toLowerCase() + " " + String(entry.msg || "").toLowerCase();
      if (haystack.indexOf(query) < 0) continue;
    }
    rows.push(entry);
  }
  return rows;
}

/** Local wall-clock HH:MM:SS (the inventory's line prefix). */
function localTime(ts) {
  const date = new Date(ts);
  if (isNaN(date.getTime())) return "--:--:--";
  const pad = (n) => String(n).padStart(2, "0");
  return pad(date.getHours()) + ":" + pad(date.getMinutes()) + ":" + pad(date.getSeconds());
}

/** One console line: `HH:MM:SS LVL [tag] message`. */
function lineText(entry) {
  const level = String(entry.level || "info");
  const tag = String(entry.tag || "");
  return localTime(entry.ts) + " " + (TAG3[level] || "INF") + " [" + tag + "] " + String(entry.msg || "");
}

/** One entry's identity for the buffer/row change keys. */
function entryKey(entry) {
  return (entry.ts || "") + "\u0000" + (entry.level || "") + "\u0000" + (entry.tag || "") + "\u0000" + (entry.msg || "");
}

/**
 * The raw buffer's change key: length plus the first and last entries. The
 * controller's buffer only ever appends (with a trim at capacity), clears or
 * is replaced by a snapshot, so equal length plus equal ends means the same
 * buffer — envelopes arrive as fresh object graphs (never aliases), which
 * rules out identity checks.
 */
function bufferKey(entries) {
  if (entries.length === 0) return "0";
  return entries.length + "|" + entryKey(entries[0]) + "|" + entryKey(entries[entries.length - 1]);
}

/** Build the screen's DOM and return its element references. */
function build(host) {
  const root = el("div", "logs");

  // The raised health strip: follow state, counts from the retained buffer
  // (before any level/search filter) and the two triage actions.
  const health = el("div", "logs__health");
  health.setAttribute("role", "group");
  health.setAttribute("aria-label", t("logs.health.aria"));
  const healthMain = el("div", "logs__health-main");
  const healthTitle = el("p", "logs__health-title", t("logs.health.live"));
  const healthFollow = el("p", "logs__health-follow");
  healthMain.append(healthTitle, healthFollow);
  const errorStat = el("span", "logs__stat");
  errorStat.dataset.tone = "loss";
  const warningStat = el("span", "logs__stat");
  warningStat.dataset.tone = "warn";
  const retainedStat = el("span", "logs__stat");
  const stats = el("div", "logs__stats");
  stats.append(errorStat, warningStat, retainedStat);
  const problems = el("button", "button button--tonal logs__problems", t("logs.problems"));
  problems.type = "button";
  problems.setAttribute("aria-label", t("logs.problems.aria"));
  const exportBtn = el("button", "button button--tonal logs__export", t("logs.export"));
  exportBtn.type = "button";
  exportBtn.id = "logs-export";
  health.append(healthMain, stats, problems, exportBtn);

  // Toolbar: labelled search, the four minimum-level filters, and the console
  // actions. The filter chips are the only level control.
  const searchLabel = el("label", "field__label", t("logs.search_label"));
  searchLabel.htmlFor = "logs-search";
  const search = document.createElement("input");
  search.type = "text";
  search.id = "logs-search";
  search.className = "input logs__search-input";
  search.placeholder = t("logs.search_placeholder");
  search.autocomplete = "off";
  search.spellcheck = false;
  search.setAttribute("aria-label", t("logs.search_aria"));
  const field = el("div", "field logs__field");
  field.append(searchLabel, search);

  const filters = el("div", "logs__filters");
  filters.setAttribute("role", "group");
  filters.setAttribute("aria-label", t("logs.filters.aria"));
  const chips = new Map();
  for (const filter of FILTERS) {
    const chip = el("button", "button button--text logs__chip", t(filter.label));
    chip.type = "button";
    chip.dataset.level = filter.level;
    filters.append(chip);
    chips.set(filter.level, { button: chip });
  }

  const follow = el("button", "button button--tonal logs__follow");
  follow.type = "button";
  follow.id = "logs-follow";
  const refresh = el("button", "button button--tonal logs__refresh", t("common.refresh"));
  refresh.type = "button";
  refresh.id = "logs-refresh";
  const clear = el("button", "button button--tonal logs__clear", t("logs.clear"));
  clear.type = "button";
  clear.id = "logs-clear";
  const openFolder = el("button", "button button--tonal logs__open", t("logs.open_folder"));
  openFolder.type = "button";
  openFolder.id = "logs-open-folder";
  const controls = el("div", "logs__controls");
  controls.append(follow, refresh, clear, openFolder);
  const bar = el("div", "logs__bar");
  bar.append(field, filters, controls);

  // The console: a card that scrolls inside its own region (newest at the
  // bottom). role=log is the console's semantic role; aria-live is off on
  // purpose (see the header note). Keyboard focus enables the inventory's
  // Up/Down/PageUp/PageDown/Home/End scrolling.
  const list = el("div", "card logs__list");
  list.id = "logs-list";
  list.tabIndex = 0;
  list.setAttribute("role", "log");
  list.setAttribute("aria-live", "off");
  list.setAttribute("aria-label", t("logs.entries_aria"));

  // The quiet placeholder in place of the card while the stream has no
  // entries at all.
  const empty = el("p", "logs__empty", t("logs.empty"));
  empty.id = "logs-empty";
  empty.hidden = true;

  const status = el("p", "logs__status");
  status.setAttribute("aria-live", "polite");
  status.hidden = true;
  const details = el("p", "logs__details");
  details.dir = "ltr";
  details.hidden = true;

  root.append(health, bar, list, empty, status, details);
  host.append(root);

  return {
    root: root,
    follow: follow,
    refresh: refresh,
    healthFollow: healthFollow,
    errorStat: errorStat,
    warningStat: warningStat,
    retainedStat: retainedStat,
    chips: chips,
    problems: problems,
    search: search,
    clear: clear,
    exportBtn: exportBtn,
    openFolder: openFolder,
    list: list,
    empty: empty,
    status: status,
    details: details,
  };
}

export default {
  mount(host, ctx) {
    const ui = build(host);

    // Per-mount render bookkeeping; the filter/follow state itself lives in
    // the module-level session (kept across visits within the launch).
    const view = {
      renderKey: null,
      entries: [],
      rows: [],
      statusText: null,
      statusTone: null,
      statusDetail: null,
    };

    // Set by unmount: a seed reply that lands after the screen left must not
    // follow through with the chained re-subscribe (no leaked subscription).
    let disposed = false;

    /** Whether the console is scrolled to (or beyond) the tail. */
    function atTail() {
      return ui.list.scrollHeight - ui.list.scrollTop - ui.list.clientHeight <= TAIL_EPSILON_PX;
    }

    function jumpToTail() {
      ui.list.scrollTop = ui.list.scrollHeight;
    }

    /** The scroll position is the follow state: away → off, tail → on. */
    function syncFollow() {
      const tail = atTail();
      if (tail !== session.follow) {
        session.follow = tail;
        renderFollow();
      }
    }

    function renderFollow() {
      const text = t("logs.follow_label", {
        value: t(session.follow ? "common.on" : "common.off"),
      });
      if (ui.follow.textContent !== text) ui.follow.textContent = text;
      ui.follow.setAttribute("aria-pressed", session.follow ? "true" : "false");
      const stateWord = t(session.follow ? "logs.following" : "logs.follow_off");
      if (ui.healthFollow.textContent !== stateWord) ui.healthFollow.textContent = stateWord;
    }

    function renderHealth(snapshot) {
      const entries = snapshot.logs || [];
      let errors = 0;
      let warnings = 0;
      for (const entry of entries) {
        const level = String(entry.level || "").toLowerCase();
        if (level === "error") errors += 1;
        else if (level === "warn") warnings += 1;
      }
      ui.errorStat.textContent = tp("logs.health.errors", errors, { count: formatNumber(errors) });
      ui.warningStat.textContent = tp("logs.health.warnings", warnings, { count: formatNumber(warnings) });
      ui.retainedStat.textContent = tp("logs.health.retained", entries.length, {
        count: formatNumber(entries.length),
      });
      renderFilters();
    }

    /** The four filter chips and the Problems shortcut reflect the session. */
    function renderFilters() {
      for (const filter of FILTERS) {
        ui.chips.get(filter.level).button.setAttribute(
          "aria-pressed", session.level === filter.level ? "true" : "false",
        );
      }
      ui.problems.setAttribute("aria-pressed", session.level === "warn" ? "true" : "false");
    }

    /** Rebuild the console rows for the current buffer and filters. */
    function rebuild() {
      const fragment = document.createDocumentFragment();
      if (view.rows.length === 0 && view.entries.length > 0) {
        // A filter that hides everything inside a non-empty stream: the
        // inventory's first line of the card (the empty-stream placeholder
        // replaces the whole card instead).
        fragment.append(el("div", "logs__nomatch", t("logs.nomatch")));
      }
      for (const entry of view.rows) {
        const line = el("div", "logs__line", lineText(entry));
        line.dir = "ltr";
        line.dataset.level = entry.level || "info";
        fragment.append(line);
      }
      ui.list.replaceChildren(fragment);
      const emptyStream = view.entries.length === 0;
      ui.list.hidden = emptyStream;
      ui.empty.hidden = !emptyStream;
      if (!emptyStream && session.follow) jumpToTail();
    }

    /** The status line, the inventory's priority: error → loading → 10 s
     * notice → count text. A failed load outranks the loading line so an
     * error is never masked. */
    function statusLine(snapshot) {
      const notice = snapshot.logs_notice;
      if (notice && notice.tone === "bad") {
        const presentation = noticeText(notice);
        return { text: presentation.text, tone: "bad", detail: presentation.detail };
      }
      if (!snapshot.logs_loaded) return { text: t("logs.loading"), tone: "", detail: "" };
      if (notice) {
        const presentation = noticeText(notice);
        if (presentation.text) {
          const tone = notice.tone === "good" || notice.tone === "warn" ? notice.tone : "";
          return { text: presentation.text, tone: tone, detail: presentation.detail };
        }
      }
      return { text: countText(), tone: "", detail: "" };
    }

    function countText() {
      const shown = view.rows.length;
      const total = view.entries.length;
      if (total === 0) return t("logs.count.none");
      if (shown === 0) return t("logs.count.nomatch");
      if (shown !== total) {
        return t("logs.count.filtered", {
          shown: formatNumber(shown),
          total: formatNumber(total),
        });
      }
      return tp("logs.count.entries", total, { entries: formatNumber(total) });
    }

    function renderStatus(snapshot) {
      const line = statusLine(snapshot);
      if (line.text === view.statusText && line.tone === view.statusTone && line.detail === view.statusDetail) return;
      view.statusText = line.text;
      view.statusTone = line.tone;
      view.statusDetail = line.detail;
      ui.status.textContent = line.text;
      ui.status.title = line.text;
      if (line.tone) ui.status.dataset.tone = line.tone;
      else delete ui.status.dataset.tone;
      ui.status.hidden = line.text === "";
      ui.details.textContent = line.detail;
      ui.details.hidden = line.detail === "";
    }

    function render() {
      const snapshot = ctx.store.get();
      const entries = snapshot.logs || [];
      const key = session.level + "\u0000" + session.search + "\u0000" + bufferKey(entries);
      if (key !== view.renderKey) {
        view.renderKey = key;
        view.entries = entries;
        view.rows = filterEntries(entries, session.level, session.search);
        rebuild();
      }
      renderFollow();
      renderHealth(snapshot);
      renderStatus(snapshot);
    }

    // seed re-runs the visit sequence: a fresh ring snapshot at the debug
    // floor, then the live subscription at the same floor. The console and the
    // health strip filter locally, so the retained counts never depend on the
    // selected minimum level. The daemon replaces an existing subscription, so
    // a re-seed never leaks one. A reply that lands after unmount is dropped:
    // the chained subscribe must not resurrect a subscription the leave already
    // cancelled.
    function seed() {
      ctx.send("logs_snapshot", { level: "debug" }).then(function (err) {
        if (err) {
          console.warn("kumiho: logs snapshot refused: " + err);
          return;
        }
        if (disposed) return;
        ctx.send("logs_subscribe", { level: "debug" }).then(function (err2) {
          if (err2) console.warn("kumiho: logs subscribe refused: " + err2);
        });
      });
    }

    function setLevel(level) {
      if (session.level === level) return;
      session.level = level;
      session.follow = true;
      render();
      seed();
    }

    function onProblems() {
      setLevel(session.level === "warn" ? "info" : "warn");
    }

    function onFollow() {
      session.follow = !session.follow;
      renderFollow();
      if (session.follow) jumpToTail();
    }

    function onSearch() {
      session.search = ui.search.value;
      session.follow = true;
      render();
    }

    function onRefresh() {
      seed();
    }

    function onClear() {
      ctx.send("logs_clear", {}).then(function (err) {
        if (err) console.warn("kumiho: logs clear refused: " + err);
      });
    }

    // Export writes the currently visible entries: the screen's local level
    // and search ride the payload, and the controller filters its retained
    // buffer with the same rule and hands the rendered text to the host's
    // writer (T3.2 ruling).
    function onExport() {
      ctx.send("logs_export", { level: session.level, search: session.search }).then(function (err) {
        if (err) console.warn("kumiho: logs export refused: " + err);
      });
    }

    function onOpenFolder() {
      ctx.send("open_logs_folder", {}).then(function (err) {
        if (err) console.warn("kumiho: open logs folder refused: " + err);
      });
    }

    function onListKey(event) {
      if (event.altKey || event.ctrlKey || event.metaKey) return;
      switch (event.key) {
        case "ArrowUp":
          ui.list.scrollTop -= ROW_PX;
          break;
        case "ArrowDown":
          ui.list.scrollTop += ROW_PX;
          break;
        case "PageUp":
          ui.list.scrollTop -= ui.list.clientHeight;
          break;
        case "PageDown":
          ui.list.scrollTop += ui.list.clientHeight;
          break;
        case "Home":
          ui.list.scrollTop = 0;
          break;
        case "End":
          jumpToTail();
          break;
        default:
          return;
      }
      event.preventDefault();
      syncFollow();
    }

    function onListWheel(event) {
      if (Math.abs(event.deltaY) < WHEEL_NOTCH_MIN) return;
      event.preventDefault();
      ui.list.scrollTop += (event.deltaY > 0 ? 1 : -1) * WHEEL_ROWS * ROW_PX;
      syncFollow();
    }

    for (const filter of FILTERS) {
      ui.chips.get(filter.level).button.addEventListener("click", function () { setLevel(filter.level); });
    }
    ui.problems.addEventListener("click", onProblems);
    ui.follow.addEventListener("click", onFollow);
    ui.refresh.addEventListener("click", onRefresh);
    ui.search.addEventListener("input", onSearch);
    ui.clear.addEventListener("click", onClear);
    ui.exportBtn.addEventListener("click", onExport);
    ui.openFolder.addEventListener("click", onOpenFolder);
    ui.list.addEventListener("scroll", syncFollow);
    ui.list.addEventListener("keydown", onListKey);
    ui.list.addEventListener("wheel", onListWheel, { passive: false });

    // Restore the session's filters into the input before the first render.
    ui.search.value = session.search;

    const unsubscribe = ctx.store.subscribe(render);
    seed();

    // Teardown: the store subscription, then the daemon-side subscription
    // (fire-and-forget; the controller drops racing events once it clears
    // its flag, and the disposed guard drops an in-flight seed's chained
    // re-subscribe). No leaked subscriptions across navigation.
    cleanup = function () {
      disposed = true;
      unsubscribe();
      ctx.send("logs_unsubscribe", {});
    };
  },

  unmount() {
    if (cleanup) cleanup();
    cleanup = null;
  },
};
