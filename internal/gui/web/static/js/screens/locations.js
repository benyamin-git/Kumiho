/* The Locations screen: the pinned Fastest row above the full server list,
 * the live search, Refresh and Ping-all actions, the locked-list footer
 * action, and the tone-coloured status line.
 *
 * The controller owns every fetch and the latency projection. This screen
 * builds the display rows from `state.locations` (connect target, protocols,
 * Recommended flag, search haystack), filters and orders the full list
 * locally, and sends only actions. The Fastest row never participates in
 * speed order.
 *
 * Ping labels read `state.rtts` while a run is busy and the controller's
 * `state.latency` cache when idle. The run ends only on the daemon's
 * `ping_done_seq` change; there is no settle timer. A completed run with at
 * least one answer switches only the full list to speed order.
 *
 * The list is a listbox, not a tree. The router links
 * css/screens/locations.css from its registry entry.
 */

import { flagIcon } from "../flags.js";
import { t, formatNumber, noticeText } from "../i18n.js";

const SEPARATOR = " · ";
const ROW_PX = 48;

// unmount()'s teardown, assigned by mount (the router mounts one screen at a
// time, so one slot is enough).
let cleanup = null;

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

function normalizedCode(code) {
  return String(code == null ? "" : code).trim().toLowerCase();
}

function isRecommended(country) {
  return normalizedCode(country && country.code) === "rec";
}

function displayCountryName(country) {
  if (isRecommended(country)) return t("locations.recommended");
  const name = String((country && country.name) || "").trim();
  return name || String((country && country.code) || "").trim().toUpperCase();
}

function protocolNames(server) {
  const seen = new Set();
  const names = [];
  for (const protocol of server.protocols || []) {
    const name = String((protocol && protocol.name) || "").trim();
    if (!name || seen.has(name)) continue;
    seen.add(name);
    names.push(name);
  }
  return names;
}

/**
 * The server's HTTP/2 CONNECT host:port, mirroring serverlist.ConnectTarget:
 * prefer the "connect" protocol, fall back to hostname:port when the record
 * has no protocols at all, and reject a record whose protocols lack
 * "connect". A server without a usable target is never listed, selected or
 * pinged.
 */
function connectTarget(server) {
  const protocols = server.protocols || [];
  const usable = function (host, port) {
    return host && port >= 1 && port <= 65535 ? host + ":" + port : null;
  };
  for (const protocol of protocols) {
    if (!protocol || String(protocol.name || "").trim().toLowerCase() !== "connect") continue;
    const host = String(protocol.host || server.hostname || "").trim();
    const port = Number(protocol.port || server.port || 0);
    return usable(host, port);
  }
  if (protocols.length === 0) {
    return usable(String(server.hostname || "").trim(), Number(server.port || 0));
  }
  return null;
}

/** Every display row in the loaded list, before filtering and sorting. */
function buildRows(locations) {
  const rows = [];
  let index = 0;
  for (const country of locations || []) {
    const countryName = displayCountryName(country);
    const rawCountryName = String((country && country.name) || "").trim();
    const countryCode = String((country && country.code) || "").trim();
    const recommended = isRecommended(country);
    const locked = !!country.locked;
    for (const city of (country && country.cities) || []) {
      const cityName = String((city && city.name) || "").trim();
      const cityCode = String((city && city.code) || "").trim();
      const visibleCity = !recommended &&
        cityName &&
        cityName.toLowerCase() !== countryName.toLowerCase() &&
        cityName.toLowerCase() !== rawCountryName.toLowerCase()
        ? cityName
        : "";
      for (const server of (city && city.servers) || []) {
        if (!server || server.quarantined) continue;
        const address = connectTarget(server);
        if (!address) continue;
        const protocols = protocolNames(server);
        const title = visibleCity ? countryName + SEPARATOR + visibleCity : countryName;
        const detail = protocols.length
          ? address + SEPARATOR + protocols.join(", ")
          : address;
        rows.push({
          index: index++,
          countryCode: countryCode,
          countryName: countryName,
          cityCode: cityCode,
          cityName: visibleCity,
          server: server,
          address: address,
          protocols: protocols,
          recommended: recommended,
          locked: locked,
          title: title,
          detail: detail,
          haystack: [
            String((country && country.name) || ""),
            countryName,
            countryCode,
            cityName,
            cityCode,
            String((server && server.hostname) || ""),
            address,
            protocols.join(" "),
          ].join(" ").toLowerCase(),
          key: normalizedCode(countryCode) + "/" + normalizedCode(cityCode) + "/" + address.toLowerCase(),
        });
      }
    }
  }
  return rows;
}

function matchingRows(rows, query) {
  const filter = String(query || "").trim().toLowerCase();
  if (!filter) return rows;
  return rows.filter(function (row) {
    return row.haystack.indexOf(filter) >= 0;
  });
}

function rttValue(label) {
  const match = String(label == null ? "" : label).trim().match(/^(\d+) ms$/);
  return match ? Number(match[1]) : Infinity;
}

function latencySamples(snapshot) {
  const map = {};
  const latency = (snapshot && snapshot.latency) || {};
  for (const key of Object.keys(latency)) {
    map[String(key).toLowerCase()] = latency[key];
  }
  return map;
}

function liveRTTs(snapshot) {
  const map = {};
  const rtts = (snapshot && snapshot.rtts) || {};
  for (const key of Object.keys(rtts)) map[String(key).toLowerCase()] = rtts[key];
  return map;
}

function sampleValue(sample) {
  if (!sample || sample.rtt_ms == null) return Infinity;
  const value = Number(sample.rtt_ms);
  return Number.isFinite(value) ? value : Infinity;
}

function latencyLabel(snapshot, row, busy) {
  const key = String(row.address || "").toLowerCase();
  if (busy) {
    const live = liveRTTs(snapshot)[key];
    return live === undefined ? "—" : formatNumber(live);
  }
  const sample = latencySamples(snapshot)[key];
  if (sample === undefined) return "—";
  return sample.rtt_ms == null
    ? t("locations.timeout")
    : formatNumber(Math.round(Number(sample.rtt_ms))) + " " + t("locations.ms");
}

function compareRows(a, b, sortMode, latency) {
  if (a.recommended !== b.recommended) return a.recommended ? -1 : 1;
  if (sortMode === "speed") {
    const ar = sampleValue(latency[String(a.address).toLowerCase()]);
    const br = sampleValue(latency[String(b.address).toLowerCase()]);
    if (ar !== br) return ar < br ? -1 : 1;
  }
  const country = a.countryName.toLowerCase().localeCompare(b.countryName.toLowerCase());
  if (country !== 0) return country;
  const city = a.cityName.toLowerCase().localeCompare(b.cityName.toLowerCase());
  if (city !== 0) return city;
  const host = String(a.server.hostname || "").toLowerCase().localeCompare(
    String(b.server.hostname || "").toLowerCase(),
  );
  if (host !== 0) return host;
  const address = a.address.toLowerCase().localeCompare(b.address.toLowerCase());
  if (address !== 0) return address;
  return a.index - b.index;
}

function sortRows(rows, sortMode, latency) {
  return rows.slice().sort(function (a, b) {
    return compareRows(a, b, sortMode, latency);
  });
}

/** A cheap identity for the served server list (see syncData). */
function dataSignature(locations) {
  if (!locations) return "";
  let signature = "";
  for (const country of locations) {
    signature += (country.code || "") + "\u0000" + (country.name || "") +
      (country.locked ? "!" : "") + "\u0001";
    for (const city of country.cities || []) {
      signature += (city.code || "") + "\u0000" + (city.name || "") + "\u0001";
      for (const server of city.servers || []) {
        signature += (server.hostname || "") + ":" + (server.port || 0);
        signature += (server.quarantined ? "!" : "") + "=" + (connectTarget(server) || "-");
        for (const protocol of server.protocols || []) {
          signature += "|" + (protocol.name || "") + "," + (protocol.host || "") + "," +
            (protocol.port || 0) + "," + (protocol.scheme || "");
        }
        signature += "\u0001";
      }
    }
  }
  return signature;
}

function isSelected(row, snapshot) {
  const status = snapshot.status || {};
  if (!status.server) return false;
  const location = normalizedCode(status.location);
  if (location && location !== normalizedCode(row.countryCode)) return false;
  return String(status.server).toLowerCase() === row.address.toLowerCase();
}

/** Build the screen's DOM and return its element references. */
function build(host) {
  const root = el("div", "loc");

  const filterLabel = el("label", "field__label", t("locations.search_label"));
  filterLabel.htmlFor = "loc-filter";
  const filter = document.createElement("input");
  filter.type = "text";
  filter.id = "loc-filter";
  filter.className = "input";
  filter.placeholder = t("locations.search_placeholder");
  filter.autocomplete = "off";
  filter.spellcheck = false;
  const filterField = el("div", "field loc__field");
  filterField.append(filterLabel, filter);
  const counts = el("p", "loc__counts");
  counts.setAttribute("aria-live", "polite");
  const toolbar = el("div", "loc__toolbar");
  toolbar.append(filterField, counts);

  const refresh = el("button", "button button--tonal loc__refresh", t("common.refresh"));
  refresh.type = "button";
  const pingAll = el("button", "button button--tonal loc__ping-all", t("locations.ping_all"));
  pingAll.type = "button";
  const locked = el("button", "button button--text loc__locked-action", t("locations.show_locked"));
  locked.type = "button";

  const listHead = el("div", "loc__list-head");
  const listTitle = el("h2", "loc__list-title", t("locations.list_title"));
  const sort = el("p", "loc__sort");
  listHead.append(listTitle, sort);
  const list = el("div", "card loc__list");
  list.setAttribute("role", "listbox");
  list.setAttribute("aria-label", t("locations.list_aria"));
  list.tabIndex = 0;
  list.hidden = true;
  const empty = el("p", "loc__empty");
  empty.hidden = true;
  const listPanel = el("section", "loc__panel");
  listPanel.append(listHead, list, empty);

  const sidecar = el("aside", "loc__sidecar");
  const currentCard = el("section", "card card--accent loc__sidecard");
  const currentTitle = el("h2", "loc__side-title", t("locations.sidecar.current"));
  const currentMain = el("div", "loc__current");
  const currentFlag = el("span", "loc__current-flag icon--keep");
  currentFlag.setAttribute("aria-hidden", "true");
  const currentCopy = el("div", "loc__current-copy");
  const currentName = el("p", "loc__current-name");
  const currentDetail = el("p", "loc__current-detail");
  currentCopy.append(currentName, currentDetail);
  currentMain.append(currentFlag, currentCopy);
  const currentLatency = el("p", "loc__current-latency");
  const currentLatencyText = el("bdi");
  currentLatency.append(currentLatencyText);
  currentCard.append(currentTitle, currentMain, currentLatency);

  const fastest = document.createElement("button");
  fastest.type = "button";
  fastest.className = "card card--low loc__fastest";
  fastest.disabled = true;
  const fastestTitle = el("span", "loc__fastest-title", t("locations.fastest"));
  const fastestName = el("span", "loc__fastest-name");
  const fastestDetail = el("span", "loc__fastest-detail");
  const fastestLatency = el("span", "loc__fastest-latency");
  const fastestLatencyText = el("bdi");
  fastestLatency.append(fastestLatencyText);
  fastest.append(fastestTitle, fastestName, fastestDetail, fastestLatency);

  const actionsCard = el("section", "card card--raised loc__sidecard");
  const actionsTitle = el("h2", "loc__side-title", t("locations.actions"));
  const actionsHint = el("p", "loc__side-hint", t("locations.actions_hint"));
  const actions = el("div", "loc__actions");
  actions.append(refresh, pingAll, locked);
  actionsCard.append(actionsTitle, actionsHint, actions);
  sidecar.append(currentCard, fastest, actionsCard);

  const layout = el("div", "loc__layout");
  layout.append(listPanel, sidecar);

  const status = el("p", "loc__status");
  status.setAttribute("aria-live", "polite");
  status.hidden = true;
  const details = el("p", "loc__details");
  details.dir = "ltr";
  details.hidden = true;

  root.append(toolbar, layout, status, details);
  host.append(root);

  return {
    root: root,
    refresh: refresh,
    pingAll: pingAll,
    locked: locked,
    filterField: filterField,
    filter: filter,
    counts: counts,
    sort: sort,
    list: list,
    empty: empty,
    currentFlag: currentFlag,
    currentName: currentName,
    currentDetail: currentDetail,
    currentLatency: currentLatency,
    currentLatencyText: currentLatencyText,
    fastest: fastest,
    fastestName: fastestName,
    fastestDetail: fastestDetail,
    fastestLatency: fastestLatency,
    fastestLatencyText: fastestLatencyText,
    status: status,
    details: details,
  };
}

export default {
  mount(host, ctx) {
    const ui = build(host);

    // Per-mount view state. The store hands parsed snapshots (a fresh object
    // graph per envelope), so identity checks use signatures, never
    // references.
    const view = {
      dataSignature: null,
      locations: [],
      filter: "",
      rows: [],
      fullRows: [],
      fastest: null,
      rowsSignature: "",
      rowEls: [],
      current: 0,
      sortMode: "country",
      scrollToTop: false,
      // Ping-all run state. The daemon's ping_done_seq ends it.
      pingBusy: false,
      pingSawBusy: false,
      pingHosts: [],
      pingBaseline: {},
      pingAnswered: false,
      pingDoneSeq: 0,
      frozenLatency: null,
      // DOM-render bookkeeping so envelopes only touch what changed.
      placeholder: null,
      statusText: null,
      statusTone: null,
      statusDetail: null,
    };

    function isSpeedFailure(notice) {
      return !!notice && notice.code === "locations.ping.failed";
    }

    function loadError(snapshot) {
      const notice = snapshot.locations_notice;
      if (!notice || notice.tone !== "bad" || isSpeedFailure(notice)) return "";
      return noticeText(notice).text;
    }

    function visibleRows(snapshot) {
      const allowLocked = !!snapshot.allow_locked;
      return buildRows(view.locations).filter(function (row) {
        return !row.locked || allowLocked;
      });
    }

    function sectionsFor(snapshot) {
      const rows = visibleRows(snapshot);
      const latency = latencySamples(snapshot);

      let fastest = null;
      let fastestValue = Infinity;
      for (const row of rows) {
        if (row.recommended) continue;
        const value = sampleValue(latency[row.address.toLowerCase()]);
        if (value < fastestValue) {
          fastestValue = value;
          fastest = row;
        }
      }

      const sortLatency = view.pingBusy && view.frozenLatency ? view.frozenLatency : latency;
      const full = sortRows(
        matchingRows(rows, view.filter),
        view.sortMode,
        sortLatency,
      );
      return { fastest: fastest, full: full };
    }

    function allTargets() {
      const snapshot = ctx.store.get();
      const seen = new Set();
      const hosts = [];
      for (const row of visibleRows(snapshot)) {
        const key = row.address.toLowerCase();
        if (seen.has(key)) continue;
        seen.add(key);
        hosts.push(row.address);
      }
      return hosts;
    }

    /**
     * Adopt new served data. A changed list is a new visit: country order,
     * top of the list and no stale local latency ordering. Pinned state
     * changes arrive in the same state envelope and update markers without
     * resetting the list.
     */
    function syncData(snapshot) {
      const signature = dataSignature(snapshot.locations);
      if (signature === view.dataSignature) return;
      view.dataSignature = signature;
      view.locations = snapshot.locations || [];
      view.sortMode = "country";
      view.current = 0;
      view.scrollToTop = true;
      view.frozenLatency = null;
    }

    function rebuildRows() {
      const frag = document.createDocumentFragment();
      const els = [];
      view.rows.forEach(function (row, index) {
        const rowEl = el("div", "loc__row");
        if (row.disabled) rowEl.classList.add("loc__row--disabled");
        rowEl.id = "loc-row-" + index;
        rowEl.dataset.index = String(index);
        rowEl.setAttribute("role", "option");
        rowEl.setAttribute("aria-selected", "false");
        if (row.disabled) rowEl.setAttribute("aria-disabled", "true");

        const flag = el("span", "loc__flag icon--keep");
        flag.setAttribute("aria-hidden", "true");
        if (row.countryCode) flag.append(flagIcon(row.countryCode));
        rowEl.append(flag);

        const main = el("span", "loc__main");
        const detail = el("span", "loc__detail");
        detail.append(el("bdi", null, row.detail));
        main.append(
          el("span", "loc__title", row.title),
          detail,
        );
        rowEl.append(main);

        const trailing = el("span", "loc__trailing");
        if (row.locked) {
          const badge = el("span", "loc__locked-badge", t("locations.locked"));
          badge.setAttribute("aria-label", t("locations.locked"));
          trailing.append(badge);
        }
        const latency = el("span", "loc__latency");
        const latencyText = el("bdi");
        latency.append(latencyText);
        const check = el("span", "loc__check icon--keep", "✓");
        check.setAttribute("aria-hidden", "true");
        check.hidden = true;
        trailing.append(latency, check);
        rowEl.append(trailing);

        frag.append(rowEl);
        els.push({ el: rowEl, latency: latencyText, check: check });
      });
      ui.list.replaceChildren(frag);
      view.rowEls = els;
    }

    function clampCurrent() {
      if (view.rows.length === 0) {
        view.current = 0;
        return;
      }
      view.current = Math.max(0, Math.min(view.current, view.rows.length - 1));
    }

    /** Per-envelope row updates: latency, selected mark and current. */
    function renderRowState(snapshot, live) {
      for (let i = 0; i < view.rows.length; i++) {
        const row = view.rows[i];
        const entry = view.rowEls[i];
        const label = latencyLabel(snapshot, row, view.pingBusy);
        const latency = label || "—";
        if (entry.latency.textContent !== latency) entry.latency.textContent = latency;

        const selected = isSelected(row, snapshot);
        const wantSelected = selected ? "true" : "false";
        if (entry.el.getAttribute("aria-selected") !== wantSelected) {
          entry.el.setAttribute("aria-selected", wantSelected);
        }
        entry.check.hidden = !selected;
        const current = i === view.current ? "true" : "false";
        if (entry.el.dataset.current !== current) entry.el.dataset.current = current;
      }
      if (view.rows.length > 0 && view.rowEls[view.current]) {
        ui.list.setAttribute("aria-activedescendant", view.rowEls[view.current].el.id);
      } else {
        ui.list.removeAttribute("aria-activedescendant");
      }
    }

    function renderList(snapshot) {
      const empty = view.rows.length === 0;
      ui.list.hidden = empty;
      ui.empty.hidden = !empty;
      let placeholder = "";
      if (empty) {
        placeholder = !snapshot.locations_loaded && !loadError(snapshot)
          ? t("locations.loading")
          : view.filter.trim() !== ""
            ? t("locations.no_match")
            : t("locations.empty");
      }
      if (placeholder !== view.placeholder) {
        view.placeholder = placeholder;
        ui.empty.textContent = placeholder;
      }
      if (view.scrollToTop) {
        view.scrollToTop = false;
        ui.list.scrollTop = 0;
      }
    }

    function statusLine(snapshot) {
      const error = loadError(snapshot);
      const notice = snapshot.locations_notice;
      if (!snapshot.locations_loaded && !error) return { text: t("locations.loading_status"), tone: "", detail: "" };
      if (error) {
        return { text: error, tone: "bad", detail: noticeText(notice).detail };
      }
      if (view.pingBusy) {
        return { text: t("locations.pinging", { count: formatNumber(view.pingHosts.length) }), tone: "", detail: "" };
      }
      if (isSpeedFailure(notice)) {
        const failed = noticeText(notice);
        return { text: failed.text, tone: "bad", detail: failed.detail };
      }
      if (snapshot.locations_loaded && view.fullRows.length === 0 && view.filter.trim() !== "") {
        return { text: t("locations.no_match_status"), tone: "", detail: "" };
      }
      const shared = snapshot.notice;
      if (shared) {
        const presentation = noticeText(shared);
        if (presentation.text) return { text: presentation.text, tone: shared.tone || "", detail: presentation.detail };
      }
      return { text: "", tone: "", detail: "" };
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

    function renderActions(snapshot) {
      const busy = view.pingBusy;
      ui.refresh.disabled = busy;
      ui.pingAll.disabled = busy || allTargets().length === 0;
      const showLocked = !!snapshot.allow_locked;
      const label = t(showLocked ? "locations.hide_locked" : "locations.show_locked");
      if (ui.locked.textContent !== label) ui.locked.textContent = label;
      ui.locked.setAttribute("aria-pressed", showLocked ? "true" : "false");
      ui.sort.textContent = t(view.sortMode === "speed" ? "locations.sort_speed" : "locations.sort_country");
    }

    function renderCounts(snapshot) {
      const rows = visibleRows(snapshot).filter(function (row) { return !row.recommended; });
      const countries = new Set(rows.map(function (row) { return row.countryCode; })).size;
      ui.counts.textContent = t("locations.counts", {
        countries: formatNumber(countries),
        servers: formatNumber(rows.length),
      });
    }

    function renderSidecar(snapshot) {
      const selected = visibleRows(snapshot).find(function (row) {
        return isSelected(row, snapshot);
      });
      ui.currentFlag.replaceChildren();
      if (selected) {
        ui.currentFlag.append(flagIcon(selected.countryCode));
        ui.currentName.textContent = selected.title;
        ui.currentDetail.textContent = selected.detail;
        ui.currentLatencyText.textContent = latencyLabel(snapshot, selected, view.pingBusy);
      } else {
        ui.currentName.textContent = t("locations.sidecar.empty");
        ui.currentDetail.textContent = t("locations.sidecar.empty_detail");
        ui.currentLatencyText.textContent = "";
      }
      ui.currentLatency.hidden = ui.currentLatencyText.textContent === "";

      const fastest = view.fastest;
      ui.fastest.disabled = !fastest;
      ui.fastestName.textContent = fastest ? fastest.title : t("locations.fastest");
      ui.fastestDetail.textContent = fastest ? fastest.detail : t("locations.fastest_empty_detail");
      ui.fastestLatencyText.textContent = fastest ? latencyLabel(snapshot, fastest, view.pingBusy) : "";
      ui.fastestLatency.hidden = ui.fastestLatencyText.textContent === "";
      ui.fastest.setAttribute("aria-label", fastest
        ? t("locations.fastest_with", { title: fastest.title })
        : t("locations.fastest_empty_detail"));
    }

    function endPing() {
      view.pingBusy = false;
      view.pingHosts = [];
      view.pingBaseline = {};
      view.pingAnswered = false;
      view.frozenLatency = null;
    }

    function finishPing(answered) {
      if (!view.pingBusy) return;
      endPing();
      if (answered) {
        view.sortMode = "speed";
        view.current = 0;
        view.scrollToTop = true;
      }
    }

    /**
     * pollPing ends the run only on a ping_done_seq change. Results merely
     * update labels and record whether anything answered.
     */
    function pollPing(snapshot) {
      if (!view.pingBusy) return;
      const seq = Number(snapshot.ping_done_seq || 0);
      if (seq !== view.pingDoneSeq) {
        finishPing(view.pingAnswered);
        return;
      }
      const busy = !!snapshot.ping_busy;
      if (busy) {
        view.pingSawBusy = true;
      } else if (view.pingSawBusy) {
        finishPing(view.pingAnswered);
        return;
      }
      const rtts = liveRTTs(snapshot);
      for (const host of view.pingHosts) {
        const key = host.toLowerCase();
        const now = rtts[key];
        if (now === undefined) continue;
        if (view.pingBaseline[key] === undefined || now !== view.pingBaseline[key]) {
          view.pingAnswered = true;
        }
      }
    }

    function render() {
      const snapshot = ctx.store.get();
      syncData(snapshot);
      pollPing(snapshot);

      const built = sectionsFor(snapshot);
      view.rows = built.full;
      view.fullRows = built.full;
      view.fastest = built.fastest;
      const signature = view.rows.map(function (row) {
        return [
          row.key || row.address,
          row.title,
          row.detail,
          row.locked ? "l" : "",
        ].join("\u0000");
      }).join("\n");
      if (signature !== view.rowsSignature) {
        view.rowsSignature = signature;
        rebuildRows();
      }
      clampCurrent();
      renderRowState(snapshot);
      renderList(snapshot);
      renderStatus(snapshot);
      renderActions(snapshot);
      renderCounts(snapshot);
      renderSidecar(snapshot);
    }

    function beginPing(hosts) {
      const snapshot = ctx.store.get();
      const baseline = {};
      for (const host of hosts) {
        baseline[host.toLowerCase()] = liveRTTs(snapshot)[host.toLowerCase()];
      }
      view.pingBusy = true;
      view.pingSawBusy = false;
      view.pingHosts = hosts.slice();
      view.pingBaseline = baseline;
      view.pingAnswered = false;
      view.pingDoneSeq = Number(snapshot.ping_done_seq || 0);
      view.frozenLatency = latencySamples(snapshot);
      render();
    }

    function onPingAll() {
      if (view.pingBusy) return;
      const hosts = allTargets();
      if (hosts.length === 0) return;
      beginPing(hosts);
      ctx.send("ping", { hosts: hosts }).then(function (err) {
        if (!err) return;
        if (view.pingBusy) {
          finishPing(false);
          render();
        }
        console.warn("kumiho: locations ping all refused: " + err);
      });
    }

    function onRefresh() {
      if (view.pingBusy) return;
      view.sortMode = "country";
      view.current = 0;
      view.frozenLatency = null;
      view.scrollToTop = true;
      render();
      ctx.send("refresh", { locations: true }).then(function (err) {
        if (err) console.warn("kumiho: locations refresh refused: " + err);
      });
    }

    function onLocked() {
      const snapshot = ctx.store.get();
      const next = snapshot.allow_locked ? "off" : "on";
      ctx.send("settings_set", { key: "allow_locked", value: next }).then(function (err) {
        if (err) console.warn("kumiho: locations allow_locked refused: " + err);
      });
    }

    function selectServer(row) {
      if (!row || row.disabled) return;
      if (row.fastest) {
        ctx.send("select_location", { fastest: true }).then(function (err) {
          if (err) console.warn("kumiho: locations select_location refused: " + err);
        });
        return;
      }
      ctx.send("select_location", {
        country_code: row.countryCode,
        city_code: row.cityCode,
        server: row.address,
      }).then(function (err) {
        if (err) console.warn("kumiho: locations select_location refused: " + err);
      });
    }

    function selectFastest() {
      if (!view.fastest) return;
      ctx.send("select_location", { fastest: true }).then(function (err) {
        if (err) console.warn("kumiho: locations select_location refused: " + err);
      });
    }

    function viewportRows() {
      const height = ui.list.clientHeight - 2 * 8;
      return Math.max(1, Math.floor(height / ROW_PX));
    }

    function setCurrent(index) {
      if (view.rows.length === 0) return;
      view.current = Math.max(0, Math.min(index, view.rows.length - 1));
    }

    function scrollCurrentIntoView() {
      const entry = view.rowEls[view.current];
      if (entry) entry.el.scrollIntoView({ block: "nearest" });
    }

    function onListKey(event) {
      if (event.altKey || event.ctrlKey || event.metaKey) return;
      switch (event.key) {
        case "ArrowDown":
          setCurrent(view.current + 1);
          break;
        case "ArrowUp":
          setCurrent(view.current - 1);
          break;
        case "PageDown":
          setCurrent(view.current + Math.max(1, viewportRows() - 1));
          break;
        case "PageUp":
          setCurrent(view.current - Math.max(1, viewportRows() - 1));
          break;
        case "Home":
          setCurrent(0);
          break;
        case "End":
          setCurrent(view.rows.length - 1);
          break;
        case "Enter":
        case " ":
          if (view.rows[view.current]) selectServer(view.rows[view.current]);
          break;
        default:
          return;
      }
      event.preventDefault();
      render();
      scrollCurrentIntoView();
    }

    function onListClick(event) {
      const rowEl = event.target.closest(".loc__row");
      if (!rowEl || !ui.list.contains(rowEl)) return;
      view.current = Number(rowEl.dataset.index);
      ui.list.focus({ preventScroll: true });
      selectServer(view.rows[view.current]);
      render();
    }

    function onFilter() {
      view.filter = ui.filter.value;
      view.current = 0;
      view.scrollToTop = true;
      render();
    }

    ui.fastest.addEventListener("click", selectFastest);
    ui.refresh.addEventListener("click", onRefresh);
    ui.pingAll.addEventListener("click", onPingAll);
    ui.locked.addEventListener("click", onLocked);
    ui.filter.addEventListener("input", onFilter);
    ui.list.addEventListener("keydown", onListKey);
    ui.list.addEventListener("click", onListClick);

    const unsubscribe = ctx.store.subscribe(render);

    // Teardown: only the subscription outlives the screen's nodes (every
    // listener above dies with the router's replaceChildren).
    cleanup = function () {
      unsubscribe();
    };
  },

  unmount() {
    if (cleanup) cleanup();
    cleanup = null;
  },
};
