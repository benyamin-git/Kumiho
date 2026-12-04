/* The Dashboard screen (inventory §Dashboard, D13): the Connect/Disconnect +
 * Options + Refresh action row, the Connect options popover, the nine-row
 * status card, and the persistent notice row with its conditional Retry.
 *
 * Everything renders from the store's state envelopes (the controller
 * projection); actions go through the transport and the screen re-renders
 * from the next envelope — "" means accepted, never completed (T1.7). The
 * primary button's busy guard therefore holds from the click until the
 * controller's completion signals arrive — the shared notice, the
 * reachability gate or the first-status error — and, as the safety net for
 * an action that changes nothing at all (an identical repeat failure: the
 * notice repeats byte-for-byte), until a short settle after the click. The
 * daemon's transitional state word (CONNECTING, RECONNECTING, …) is
 * deliberately NOT a release signal: it arrives while the action is still in
 * flight, and the inventory keeps the primary disabled until the action
 * settles. The controller exposes no busy flag and the State carries none;
 * this screen-side guard is the closest the data allows (reported as a
 * projection gap, T2.2).
 *
 * The router links the screen's stylesheet (css/screens/dashboard.css, from
 * the registry entry) on mount relative to the document — the shell's
 * per-run token path stays intact and CSP default-src 'self' allows the
 * same-origin link.
 *
 * Wording authority: the button label rule, the Retry rule, and the row order
 * come from inventory §Dashboard; connectionStatus (store.js) supplies the
 * state word the header shows — the state word lives in the shell header, not
 * on this screen.
 */

import { t, formatBytes, formatDate, formatDateTime, formatDuration, noticeText } from "../i18n.js";
import { flagIcon } from "../flags.js";
import { connectionStatus } from "../store.js";

// The busy guard's settle: an action whose signals repeat byte-for-byte (an
// identical repeat failure) stops blocking after this long (see the file
// header).
const BUSY_SETTLE_MS = 3000;

// The status card's rows in the inventory's canonical order.
const ROWS = [
  ["uptime", "dashboard.row.uptime"],
  ["location", "dashboard.row.location"],
  ["exit_ip", "dashboard.row.exit_ip"],
  ["rates", "dashboard.row.rates"],
  ["totals", "dashboard.row.totals"],
  ["kill_switch", "dashboard.row.kill_switch"],
  ["autoconnect", "dashboard.row.autoconnect"],
  ["token_expiry", "dashboard.row.token_expiry"],
  ["pass_expiry", "dashboard.row.pass_expiry"],
];

// The raw controller states whose primary label is `Disconnect` (inventory
// §Dashboard action row). Every other state — IDLE, FATAL, UNAUTHENTICATED,
// and the pre-status/unreachable words — keeps `Connect`.
const DISCONNECT_STATES = [
  "CONNECTED",
  "PROXY_ONLY",
  "CONNECTING",
  "RECONNECTING",
  "WAITING_NETWORK",
];

// unmount()'s teardown, assigned by mount (the router mounts one screen at a
// time, so one slot is enough).
let cleanup = null;

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

/** A Latin technical value kept intact inside the surrounding RTL row. */
function bdi(text) {
  return el("bdi", null, text);
}

/** Build the screen's DOM and return its element references. */
function build(host, ctx) {
  const root = el("div", "dash");

  const primary = el("button", "button button--filled dash__primary", t("dashboard.connect"));
  primary.type = "button";

  const deck = el("section", "dash__deck");
  const panel = el("div", "card card--accent dash__panel");
  const copy = el("div", "dash__copy");
  const stateLine = el("p", "eyebrow dash__state");
  stateLine.setAttribute("aria-hidden", "true");
  const stateDot = el("span", "status-dot");
  const stateWord = el("span");
  stateLine.append(stateDot, stateWord);
  const title = el("h2", "dash__title");
  const sub = el("p", "dash__sub");
  const subServer = el("bdi");
  const subSep = el("span", "meta-separator", "·");
  const subExit = el("bdi");
  sub.append(subServer, subSep, subExit);
  const meta = el("p", "dash__meta");
  copy.append(stateLine, title, sub, meta);

  // The Connect options disclosure (D13): a plain aria-expanded + controls
  // trigger, not a menu — the popover holds a small form, and Tab/Esc are its
  // whole keyboard story.
  const trigger = el("button", "button button--tonal", t("dashboard.options"));
  trigger.type = "button";
  trigger.setAttribute("aria-expanded", "false");
  trigger.setAttribute("aria-controls", "dash-connect-options");

  const popover = el("div", "dash__options");
  popover.id = "dash-connect-options";
  popover.setAttribute("role", "group");
  popover.setAttribute("aria-label", t("dashboard.connect_options_aria"));
  popover.hidden = true;

  const locationLabel = el("label", "field__label", t("dashboard.location_label"));
  locationLabel.htmlFor = "dash-opt-location";
  const location = document.createElement("select");
  location.className = "input";
  location.id = "dash-opt-location";
  const locationFlag = el("span", "dash__flag icon--keep");
  locationFlag.setAttribute("aria-hidden", "true");
  locationFlag.hidden = true;
  const locationControl = el("div", "dash__location");
  locationControl.append(location, locationFlag);
  const locationField = el("div", "field");
  locationField.append(locationLabel, locationControl);

  const proxyInput = document.createElement("input");
  proxyInput.type = "checkbox";
  proxyInput.id = "dash-opt-proxy";
  const proxyLabel = el("label", null);
  proxyLabel.htmlFor = "dash-opt-proxy";
  proxyLabel.append(t("dashboard.proxy_only"), el("span", "dash__hint", t("dashboard.proxy_hint")));
  const proxyRow = el("div", "dash__check");
  proxyRow.append(proxyInput, proxyLabel);

  const killGroup = document.createElement("fieldset");
  killGroup.className = "dash__group";
  const killLegend = el("legend", "field__label", t("dashboard.kill_switch"));
  const killRadios = [];
  const killOptions = el("div", "dash__radios");
  for (const [value, text] of [["on", t("common.on")], ["off", t("common.off")], ["last", t("common.last")]]) {
    const wrap = el("label", "dash__radio");
    const input = document.createElement("input");
    input.type = "radio";
    input.name = "dash-kill-switch";
    input.value = value;
    wrap.append(input, text);
    killOptions.append(wrap);
    killRadios.push(input);
  }
  const killHint = el("span", "dash__hint", t("dashboard.kill_switch_hint"));
  killGroup.append(killLegend, killOptions, killHint);

  const optConnect = el("button", "button button--filled", t("dashboard.connect"));
  optConnect.type = "button";

  popover.append(locationField, proxyRow, killGroup, optConnect);

  const menu = el("div", "dash__menu");
  menu.append(trigger, popover);

  const refresh = el("button", "button button--tonal dash__refresh", t("common.refresh"));
  refresh.type = "button";

  const actions = el("div", "dash__actions");
  actions.append(menu, refresh);
  copy.append(actions);

  const power = el("div", "dash__power");
  power.append(primary);
  panel.append(copy);
  deck.append(panel, power);

  const tiles = el("div", "dash__tiles");
  const tile = function (key, labelKey) {
    const node = el("article", "card card--low dash__tile");
    const label = el("h3", "dash__tile-label", t(labelKey));
    const value = el("p", "dash__tile-value");
    const note = el("p", "dash__tile-note");
    node.append(label, value, note);
    node.hidden = true;
    tiles.append(node);
    return { node: node, value: value, note: note };
  };
  const tileDownload = tile("download", "dashboard.tile.download");
  const tileUpload = tile("upload", "dashboard.tile.upload");
  const tileSession = tile("session", "dashboard.tile.session");
  const tileExit = tile("exit", "dashboard.tile.exit");

  const card = document.createElement("dl");
  card.className = "card dash__card";
  const rows = new Map();
  for (const [key, labelKey] of ROWS) {
    const dt = el("dt", null, t(labelKey));
    const dd = document.createElement("dd");
    const value = el("span", "dash__value");
    dd.append(value);
    // Rows are always present in canonical order and hidden while empty.
    dt.hidden = true;
    dd.hidden = true;
    card.append(dt, dd);
    rows.set(key, { dt: dt, dd: dd, value: value });
  }
  const detailsBox = el("details", "dash__more");
  const detailsSummary = el("summary", "dash__more-summary", t("dashboard.details.summary"));
  detailsBox.append(detailsSummary, card);

  const notice = el("p", "dash__notice");
  notice.setAttribute("aria-live", "polite");
  notice.hidden = true;
  const retry = el("button", "button button--tonal dash__retry", t("common.retry"));
  retry.type = "button";
  retry.hidden = true;
  const guide = el("button", "button button--tonal dash__retry", t("dashboard.blocked_region_guide"));
  guide.type = "button";
  guide.hidden = true;
  guide.addEventListener("click", function () {
    ctx.navigate("blocked-region");
  });
  const noticeRow = el("div", "dash__notice-row");
  noticeRow.append(notice, retry, guide);
  const details = el("p", "dash__details");
  details.dir = "ltr";
  details.hidden = true;

  root.append(deck, tiles, noticeRow, detailsBox, details);
  host.append(root);

  return {
    root: root,
    primary: primary,
    trigger: trigger,
    popover: popover,
    location: location,
    locationFlag: locationFlag,
    proxyInput: proxyInput,
    killRadios: killRadios,
    optConnect: optConnect,
    refresh: refresh,
    stateLine: stateLine,
    stateWord: stateWord,
    title: title,
    subServer: subServer,
    subSep: subSep,
    subExit: subExit,
    meta: meta,
    rows: rows,
    tileDownload: tileDownload,
    tileUpload: tileUpload,
    tileSession: tileSession,
    tileExit: tileExit,
    notice: notice,
    retry: retry,
    guide: guide,
    details: details,
  };
}

/** "CC" or "CC (server)" (inventory §Dashboard Location row). */
function locationText(status) {
  if (!status.location) return "";
  return status.server ? status.location + " (" + status.server + ")" : status.location;
}

/** "IP" or "IP (country)" (inventory §Dashboard Exit IP row). */
function exitText(status) {
  if (!status.exit_ip) return "";
  return status.exit_country ? status.exit_ip + " (" + status.exit_country + ")" : status.exit_ip;
}

/** A cheap identity for the served country list (see rebuildLocations). */
function locationsSignature(locations) {
  if (!locations) return "";
  let signature = "";
  for (const country of locations) signature += country.code + "\u0000" + country.name + "\u0001";
  return signature;
}

export default {
  mount(host, ctx) {
    const ui = build(host, ctx);

    // Per-mount view state. The store hands parsed snapshots (a fresh object
    // graph per envelope), so identity checks use signatures, never
    // references.
    const view = {
      busy: false,
      busyMark: "",
      busyTimer: 0,
      disconnect: false,
      open: false,
      locationsSignature: null,
      locations: null,
      options: {
        location: "",
        proxyOnly: false,
        killSwitch: "",
        killSwitchTouched: false,
        killSwitchBase: "",
      },
    };

    // The controller's connect/disconnect completion signals: the shared
    // notice, the reachability gate and the first-status error. Everything
    // else on this screen ticks (uptime) or is the action itself, so one of
    // these bytes changing is what ends the busy guard early; the settle
    // timer covers an action that moves none of them. The daemon's
    // transitional state word is deliberately excluded — it moves while the
    // action is still in flight (inventory §Dashboard keeps the primary
    // disabled until the action settles).
    function fingerprint(snapshot) {
      const notice = snapshot.notice || {};
      return [
        notice.message || "",
        notice.tone || "",
        snapshot.reachable === true,
        snapshot.status_error || "",
      ].join("\u0000");
    }

    function endBusy() {
      view.busy = false;
      clearTimeout(view.busyTimer);
      view.busyTimer = 0;
    }

    function beginBusy() {
      view.busy = true;
      view.busyMark = fingerprint(ctx.store.get());
      clearTimeout(view.busyTimer);
      view.busyTimer = setTimeout(function () {
        view.busyTimer = 0;
        if (view.busy) {
          endBusy();
          render();
        }
      }, BUSY_SETTLE_MS);
      // Disable the button in the click's own turn: another click before the
      // next envelope must find it disabled.
      render();
    }

    // run() sends one action; a non-empty reply is a bridge-level refusal
    // (the action never reached the controller), which clears the guard and
    // is logged, never shown as a daemon notice.
    function run(name, payload, busy) {
      if (busy) beginBusy();
      ctx.send(name, payload).then(function (err) {
        if (!err || !busy) return;
        endBusy();
        render();
        console.warn("kumiho: dashboard " + name + " refused: " + err);
      });
    }

    function render() {
      const snapshot = ctx.store.get();
      if (view.busy && fingerprint(snapshot) !== view.busyMark) endBusy();
      renderActions(snapshot);
      renderDeck(snapshot);
      renderTiles(snapshot);
      renderOptions(snapshot);
      renderRows(snapshot.status || null);
      renderNotice(snapshot);
    }

    function renderActions(snapshot) {
      const state = snapshot.status && snapshot.status.state
        ? String(snapshot.status.state).toUpperCase()
        : "";
      view.disconnect = DISCONNECT_STATES.indexOf(state) >= 0;
      ui.primary.textContent = t(view.disconnect ? "dashboard.disconnect" : "dashboard.connect");
      ui.optConnect.textContent = t("dashboard.connect");
      ui.primary.disabled = view.busy;
      ui.optConnect.disabled = view.busy || view.disconnect;
    }

    function activeState(status) {
      return status && status.state ? String(status.state).toUpperCase() : "";
    }

    function countryName(snapshot, status) {
      if (!status) return "";
      const code = String(status.location || "").trim();
      if (!code) return "";
      if (code.toUpperCase() === "REC") return t("locations.recommended");
      const country = (snapshot.locations || []).find(function (entry) {
        return String(entry.code || "").toUpperCase() === code.toUpperCase();
      });
      return country && country.name ? country.name : code;
    }

    function renderDeck(snapshot) {
      const status = snapshot.status || null;
      const connection = connectionStatus(snapshot, true);
      ui.stateWord.textContent = connection.word;
      const tone = connection.tone === "plain" ? "" : connection.tone;
      if (tone) ui.stateLine.dataset.tone = tone;
      else delete ui.stateLine.dataset.tone;

      const name = countryName(snapshot, status);
      ui.title.textContent = name || t("dashboard.deck.no_location");
      ui.subServer.textContent = status && status.server ? status.server : "";
      ui.subExit.textContent = status ? exitText(status) : "";
      ui.subServer.hidden = !ui.subServer.textContent;
      ui.subExit.hidden = !ui.subExit.textContent;
      ui.subSep.hidden = ui.subServer.hidden || ui.subExit.hidden;

      const parts = [];
      if (status && status.since) {
        parts.push(t("dashboard.deck.uptime", {
          value: formatDuration(Math.max(0, Date.now() / 1000 - Number(status.since))),
        }));
      }
      if (status) {
        parts.push(t("dashboard.row.kill_switch") + " " + t(status.kill_switch ? "common.on" : "common.off"));
        parts.push(t("dashboard.row.autoconnect") + " " + t(status.autoconnect ? "common.on" : "common.off"));
      }
      ui.meta.textContent = parts.join(" · ");
    }

    function renderTiles(snapshot) {
      const status = snapshot.status || null;
      const active = status && activeState(status) !== "IDLE" && activeState(status) !== "UNAUTHENTICATED" && activeState(status) !== "FATAL";
      const setTile = function (entry, show, value, note) {
        entry.node.hidden = !show;
        if (!show) return;
        entry.value.textContent = value;
        entry.note.textContent = note;
        entry.note.hidden = !note;
      };

      const hasDown = !!(status && typeof status.rates_down === "number");
      const hasUp = !!(status && typeof status.rates_up === "number");
      const hasTotalDown = !!(status && typeof status.totals_down === "number");
      const hasTotalUp = !!(status && typeof status.totals_up === "number");
      const hasTotals = hasTotalDown && hasTotalUp;
      const up = hasUp ? status.rates_up : 0;
      const down = hasDown ? status.rates_down : 0;
      const totalDown = hasTotalDown ? status.totals_down : 0;
      const totalUp = hasTotalUp ? status.totals_up : 0;
      setTile(
        ui.tileDownload,
        !!(active && hasDown),
        hasDown ? formatBytes(down) + "/s" : "",
        hasTotalDown ? t("dashboard.tile.total", { value: formatBytes(totalDown) }) : "",
      );
      setTile(
        ui.tileUpload,
        !!(active && hasUp),
        hasUp ? formatBytes(up) + "/s" : "",
        hasTotalUp ? t("dashboard.tile.total", { value: formatBytes(totalUp) }) : "",
      );
      setTile(
        ui.tileSession,
        !!(active && status && (status.since || hasTotals)),
        uptimeText(status),
        hasTotals ? t("dashboard.tile.total", { value: formatBytes(totalUp + totalDown) }) : "",
      );
      setTile(
        ui.tileExit,
        !!(active && status && status.exit_ip),
        active && status && status.exit_ip ? status.exit_ip : "",
        active && status && status.exit_country ? status.exit_country : "",
      );
    }

    function renderOptions(snapshot) {
      const signature = locationsSignature(snapshot.locations);
      if (signature !== view.locationsSignature) {
        view.locationsSignature = signature;
        view.locations = snapshot.locations || [];
        rebuildLocations();
      }
      // The kill-switch choice defaults to the configured setting until the
      // user touches it (D13 "defaults from settings"); only an actual change
      // is sent with Connect, mirroring the CLI's optional --kill-switch.
      const killSwitch = snapshot.settings && snapshot.settings.kill_switch;
      if (killSwitch && !view.options.killSwitchTouched) {
        view.options.killSwitch = killSwitch;
        view.options.killSwitchBase = killSwitch;
      }
      ui.location.value = view.options.location;
      renderLocationFlag();
      ui.proxyInput.checked = view.options.proxyOnly;
      for (const radio of ui.killRadios) radio.checked = radio.value === view.options.killSwitch;
    }

    // renderLocationFlag draws the decorative companion beside the native
    // select; the option text itself stays text-only.
    function renderLocationFlag() {
      const code = ui.location.value;
      ui.locationFlag.replaceChildren();
      if (!code) {
        // Reserve the flag slot so hiding it never shifts the native select.
        ui.locationFlag.hidden = true;
        return;
      }
      ui.locationFlag.hidden = false;
      ui.locationFlag.append(flagIcon(code));
    }

    // rebuildLocations renders "Saved selection" plus every country as the
    // daemon serves it (REC first, inventory §Locations), keeping the user's
    // choice while it survives the list.
    function rebuildLocations() {
      let found = false;
      const options = [el("option", null, t("dashboard.saved_selection"))];
      options[0].value = "";
      for (const country of view.locations) {
        const option = el("option", null, country.name + " (" + country.code + ")");
        option.value = country.code;
        if (country.code === view.options.location) found = true;
        options.push(option);
      }
      ui.location.replaceChildren.apply(ui.location, options);
      if (!found) view.options.location = "";
      ui.location.value = view.options.location;
      renderLocationFlag();
    }

    function setRow(entry, text, tone) {
      entry.value.replaceChildren();
      if (typeof text === "string") entry.value.textContent = text;
      else if (text) entry.value.append(text);
      if (tone) entry.value.dataset.tone = tone;
      else delete entry.value.dataset.tone;
      const show = text !== "";
      entry.dt.hidden = !show;
      entry.dd.hidden = !show;
    }

    function uptimeText(status) {
      if (!status || !status.since) return "";
      return formatDuration(Math.max(0, Date.now() / 1000 - Number(status.since)));
    }

    function ratesText(status) {
      if (!status) return "";
      if (typeof status.rates_up !== "number" && typeof status.rates_down !== "number") return "";
      return t("dashboard.rates_value", {
        up: formatBytes(status.rates_up || 0),
        down: formatBytes(status.rates_down || 0),
      });
    }

    function totalsText(status) {
      if (!status) return "";
      if (typeof status.totals_up !== "number" && typeof status.totals_down !== "number") return "";
      return t("dashboard.totals_value", {
        up: formatBytes(status.totals_up || 0),
        down: formatBytes(status.totals_down || 0),
      });
    }

    function expiryText(seconds) {
      return typeof seconds === "number" && seconds > 0 ? formatDateTime(seconds) : "";
    }

    function renderRows(status) {
      setRow(ui.rows.get("uptime"), uptimeText(status));
      setRow(ui.rows.get("location"), status ? bdi(locationText(status)) : "");
      setRow(ui.rows.get("exit_ip"), status ? bdi(exitText(status)) : "");
      setRow(ui.rows.get("rates"), ratesText(status));
      setRow(ui.rows.get("totals"), totalsText(status));
      // Kill switch and Autoconnect are hidden until the first status; a
      // false bool is omitted from the wire, so the off word is the default.
      setRow(ui.rows.get("kill_switch"), status ? (status.kill_switch ? t("common.on") : t("common.off")) : "", status ? (status.kill_switch ? "good" : "warn") : "");
      setRow(ui.rows.get("autoconnect"), status ? (status.autoconnect ? t("common.on") : t("common.off")) : "");
      setRow(ui.rows.get("token_expiry"), expiryText(status && status.token_expires));
      setRow(ui.rows.get("pass_expiry"), expiryText(status && status.pass_expires));
    }

    function renderNotice(snapshot) {
      const notice = snapshot.notice;
      const presentation = noticeText(notice);
      if (presentation.text) {
        ui.notice.textContent = presentation.text;
        ui.notice.title = presentation.text;
        if (presentation.tone) ui.notice.dataset.tone = presentation.tone;
        else delete ui.notice.dataset.tone;
        ui.notice.hidden = false;
      } else {
        ui.notice.textContent = "";
        ui.notice.title = "";
        delete ui.notice.dataset.tone;
        ui.notice.hidden = true;
      }
      ui.details.textContent = presentation.detail;
      ui.details.hidden = presentation.detail === "";
      // Retry (same action as Refresh) only for a failed first status load
      // on a reachable daemon; the unreachable case is the shell's gate.
      ui.retry.hidden = !(snapshot.status === undefined && notice && snapshot.reachable === true);
      // The region fix lives in the reusable guide: offer it beside the
      // notice when the daemon asks for the blocked-region flow or the raw
      // connect error names the 451/prepared-pass path.
      const code = (notice && notice.code) || "";
      const blocked = code === "dashboard.region.failed" || code === "dashboard.prepare.failed" ||
        (code === "dashboard.connect.failed" && /HTTP 451|prepared pass|region/i.test(presentation.detail));
      ui.guide.hidden = !(notice && notice.tone === "bad" && blocked);
    }

    function optionsPayload() {
      const payload = {};
      if (view.options.location) payload.location_code = view.options.location;
      if (view.options.proxyOnly) payload.proxy_only = true;
      if (view.options.killSwitchTouched && view.options.killSwitch && view.options.killSwitch !== view.options.killSwitchBase) {
        payload.kill_switch = view.options.killSwitch;
      }
      return payload;
    }

    function openPopover(focus) {
      if (view.open) return;
      view.open = true;
      ui.popover.hidden = false;
      ui.trigger.setAttribute("aria-expanded", "true");
      if (focus) ui.location.focus();
    }

    function closePopover(focus) {
      if (!view.open) return;
      view.open = false;
      ui.popover.hidden = true;
      ui.trigger.setAttribute("aria-expanded", "false");
      if (focus) ui.trigger.focus();
    }

    function onPrimary() {
      if (view.disconnect) run("disconnect", {}, true);
      else run("connect", {}, true);
    }

    function onOptionsConnect() {
      closePopover(true);
      run("connect", optionsPayload(), true);
    }

    function onTrigger() {
      if (view.open) closePopover(true);
      else openPopover(true);
    }

    function onLocation() {
      view.options.location = ui.location.value;
      renderLocationFlag();
    }

    function onProxy() {
      view.options.proxyOnly = ui.proxyInput.checked;
    }

    function onKillSwitch(event) {
      if (!event.target.checked) return;
      view.options.killSwitch = event.target.value;
      view.options.killSwitchTouched = true;
    }

    function onDocPointer(event) {
      if (!view.open) return;
      if (ui.popover.contains(event.target) || ui.trigger.contains(event.target)) return;
      closePopover(false);
    }

    function onDocKey(event) {
      if (!view.open || event.key !== "Escape") return;
      closePopover(true);
    }

    function onRefresh() {
      run("refresh", {});
    }

    ui.primary.addEventListener("click", onPrimary);
    ui.optConnect.addEventListener("click", onOptionsConnect);
    ui.refresh.addEventListener("click", onRefresh);
    ui.retry.addEventListener("click", onRefresh);
    ui.trigger.addEventListener("click", onTrigger);
    ui.location.addEventListener("change", onLocation);
    ui.proxyInput.addEventListener("change", onProxy);
    for (const radio of ui.killRadios) radio.addEventListener("change", onKillSwitch);
    document.addEventListener("pointerdown", onDocPointer);
    document.addEventListener("keydown", onDocKey);

    const unsubscribe = ctx.store.subscribe(render);

    // Capture hint: #/dashboard?state=connect-options opens the popover
    // directly (scripts/visual/README.md M2/M3 contract).
    if (ctx.hint === "connect-options") openPopover(false);

    // Teardown: the document listeners outlive the screen's nodes, so they
    // must go explicitly; the node listeners die with the router's
    // replaceChildren and need no removal.
    cleanup = function () {
      unsubscribe();
      clearTimeout(view.busyTimer);
      document.removeEventListener("pointerdown", onDocPointer);
      document.removeEventListener("keydown", onDocKey);
    };
  },

  unmount() {
    if (cleanup) cleanup();
    cleanup = null;
  },
};
