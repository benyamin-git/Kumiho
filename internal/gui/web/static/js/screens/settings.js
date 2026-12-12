/* The Settings screen (inventory §Settings): the Account section (account
 * management, Add account and the session-wide sign-out, mounted from
 * js/account-section.js) first, then the `Kumiho app` rows (theme, accent,
 * start at login, and the version row's manual update check per D9/A3) above
 * the nineteen `Background service` rows with their immediate-vs-next-connect
 * tooltips, `overridden` marks and Reset buttons, the Refresh action row, and
 * the status line.
 *
 * Everything renders from the store's state envelopes (the controller
 * projection); actions go through the transport and the screen re-renders
 * from the next envelope — "" means accepted, never completed (T1.7). The
 * daemon-row mutation guard is screen-side for the same reason as the
 * dashboard's (the state carries no busy flag, reported as a projection
 * gap): every service control is ignored while one change is in flight, and
 * the guard ends on the change's completion evidence — the settings notice
 * moving or the reloaded settings snapshot changing — or at the settle timer,
 * so a byte-identical repeat failure can never stick (T2.2's pattern). The
 * update check and the daemon mutations are mutually exclusive — a check
 * refuses while a change runs and vice versa — because both end their guard
 * on the one shared settings-notice slot (inventory §Settings: one change at
 * a time).
 *
 * Wording authority: the row labels, order, cues, section headings, the
 * `overridden`/Reset treatment, the status-line priority and the tooltip
 * seeds come from inventory §Settings and the walk-era row model
 * (settingsmodel.go at 282d63c); the tooltips are the walk model's hints,
 * sentence-cased. The update row is new in v0.3.0 (D9): the version is the
 * controller's UpdateInfo.Current, the check is manual, its result is the
 * controller's settings notice, and the release link goes through the frozen
 * open_external action.
 *
 * The five v0.4.0 rows (TLS split, HTTP proxy, HTTP proxy port, Solve
 * challenges, Keepalive profile) follow the TUI's row model
 * (internal/tui/settings.go): the same order, kinds and enum orders, with the
 * same hints, sentence-cased like the others.
 *
 * Current-choice marks read the appearance the page actually renders — the
 * server-injected theme block — not State.Theme/State.Accent, which hold the
 * shell's construction values: a live change reloads the page without
 * mutating them (T1.7/T1.10), so they go stale for the rest of the process
 * and would ring the wrong option after every change (reported to the
 * controller). The injected values cannot go stale: they are what the user
 * sees. `Start at login` reads the host's persisted gui.toml flag through
 * State.Autostart (T4.2: the shell seeds it and republishes it after every
 * prefs_set), with the click's own value on top and the page's session record
 * (sessionStorage) only as a fallback for hosts that do not project it (the
 * dev harness). The documented first-run default `on` (D11) remains the last
 * fallback, and the host's `Start at login saved` / failure notices arrive on
 * the shared settings status line below.
 *
 * Scrolling follows the inventory's deliberate treatment: the rows pane never
 * draws a scrollbar, the wheel moves it three rows per notch, and Tab moves
 * focus through every row and brings it into view.
 *
 * The router links css/screens/settings.css and css/account-section.css from
 * the registry entry.
 */

// The mutation guard's settle (the dashboard/locations T2.2 pattern): a
// change whose completion evidence repeats byte-for-byte stops blocking
// after this long.
import { t, currentLanguage, setLanguage, formatNumber, noticeText } from "../i18n.js";
import accountSection from "../account-section.js";

const SETTLE_MS = 3000;

// Wheel/scroll metrics: the house 40px control rows, three rows per notch,
// and the trackpad threshold (smaller deltas scroll natively).
const ROW_PX = 40;
const WHEEL_ROWS = 3;
const WHEEL_NOTCH_MIN = 40;

// The `Kumiho app` rows (inventory §Settings table plus the D9 update row).
const THEME_OPTIONS = [
  ["light", "settings.theme.light"],
  ["dark", "settings.theme.dark"],
  ["oled", "settings.theme.oled"],
];
const ACCENT_OPTIONS = [
  ["blue", "settings.accent.blue"],
  ["teal", "settings.accent.teal"],
  ["green", "settings.accent.green"],
  ["orange", "settings.accent.orange"],
  ["rose", "settings.accent.rose"],
  ["violet", "settings.accent.violet"],
];
const LANGUAGE_OPTIONS = [
  ["system", "onboarding.language.system"],
  ["en", "onboarding.language.english"],
  ["fa", "onboarding.language.persian"],
];
const FONT_OPTIONS = [
  ["app", "settings.font.app"],
  ["system", "settings.font.system"],
];
const AUTOSTART_KEY = "kumiho.gui.autostart";

// The `Background service` rows in the inventory's canonical order: key,
// label, control kind, enum order, cue and tooltip (the walk row model's
// hints, sentence-cased; the inventory lists all 19 rows).
const SERVICE_ROWS = [
  { key: "kill_switch", label: "Kill switch", kind: "toggle", immediate: true,
    hint: "Block all tunnel traffic while the tunnel is down; applies immediately" },
  { key: "autoconnect", label: "Autoconnect", kind: "toggle",
    hint: "Connect automatically when the daemon starts" },
  { key: "log_level", label: "Log level", kind: "cycle", immediate: true, options: ["debug", "info", "warn", "error"],
    hint: "Minimum level recorded into the log ring; applies immediately" },
  { key: "redact_targets", label: "Redact targets", kind: "toggle", immediate: true,
    hint: "Mask hostnames and IPs in log messages; applies immediately" },
  { key: "exit_check", label: "Exit check", kind: "toggle",
    hint: "Probe the public exit IP after connecting; next connect" },
  { key: "doh_provider", label: "DoH provider", kind: "cycle",
    options: ["automatic", "cloudflare", "google", "quad9", "off"],
    hint: "In-tunnel DNS-over-HTTPS resolver; next connect" },
  { key: "dns_upstream", label: "DNS upstream", kind: "text", cue: "(provider default)",
    hint: "Resolver IP for DoH; empty = provider default; next connect" },
  { key: "edge_address", label: "Edge address", kind: "text", cue: "(resolve)",
    hint: "Pin the Fastly edge IP; empty = resolve normally; next connect" },
  { key: "upstream_proxy", label: "Upstream proxy", kind: "text", cue: "(direct)",
    hint: "Chain the edge connection through a proxy URL; empty = direct; next connect" },
  { key: "exclude_cidrs", label: "Exclude CIDRs", kind: "text", cue: "(none)",
    hint: "Comma-separated ranges that bypass the tunnel; next connect" },
  { key: "allow_lan", label: "Allow LAN", kind: "toggle",
    hint: "Keep the local subnet outside the tunnel; next connect" },
  { key: "mtu", label: "MTU", kind: "number",
    hint: "Tun device MTU; next connect" },
  { key: "socks_port", label: "SOCKS port", kind: "number",
    hint: "Loopback SOCKS5 listener; next connect" },
  { key: "tls_split", label: "TLS split", kind: "cycle",
    options: ["off", "first-byte", "sni"],
    hint: "Split the TLS ClientHello across writes; next connect" },
  { key: "http_proxy", label: "HTTP proxy", kind: "toggle",
    hint: "Loopback HTTP/CONNECT proxy through the tunnel; next connect" },
  { key: "http_proxy_port", label: "HTTP proxy port", kind: "number",
    hint: "Loopback HTTP proxy listener; next connect" },
  { key: "solve_challenges", label: "Solve challenges", kind: "toggle", immediate: true,
    hint: "Solve FxA and edge challenges automatically; applies immediately" },
  { key: "keepalive_profile", label: "Keepalive profile", kind: "cycle",
    options: ["standard", "slow"],
    hint: "Keepalive ping timeout profile; next connect" },
];

// The six house accents, as the sRGB hue of their primary colour (the house
// table's documented primary values; each accent's light and dark variants
// sit within a few degrees). The applied --primary is matched to the nearest
// reference; the references are >= ~20deg apart, so the mapping is
// unambiguous. The colours themselves are never restated here — only read
// back from the page (ban 9).
const ACCENT_HUES = [
  ["teal", 180],
  ["green", 125],
  ["blue", 213],
  ["violet", 264],
  ["rose", 355],
  ["orange", 19],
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

// Outline section icons: account, app preferences, daemon service, region.
const ICON_NS = "http://www.w3.org/2000/svg";
const SECTION_ICONS = {
  account: [
    ["circle", { cx: "12", cy: "8", r: "4" }],
    ["path", { d: "M4 21v-1a8 8 0 0 1 16 0v1" }],
  ],
  app: [
    ["path", { d: "M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M1 14h6M9 8h6M17 16h6" }],
  ],
  service: [
    ["rect", { x: "3", y: "4", width: "18", height: "7", rx: "2" }],
    ["rect", { x: "3", y: "13", width: "18", height: "7", rx: "2" }],
    ["path", { d: "M7 7.5h.01M7 16.5h.01" }],
  ],
  region: [
    ["circle", { cx: "12", cy: "12", r: "9" }],
    ["path", { d: "M3 12h18M12 3a15 15 0 0 1 0 18M12 3a15 15 0 0 0 0 18" }],
  ],
};

function sectionIcon(name) {
  const svg = document.createElementNS(ICON_NS, "svg");
  svg.setAttribute("viewBox", "0 0 24 24");
  svg.setAttribute("aria-hidden", "true");
  svg.setAttribute("focusable", "false");
  svg.setAttribute("fill", "none");
  svg.setAttribute("stroke", "currentColor");
  svg.setAttribute("stroke-width", "2");
  svg.setAttribute("stroke-linecap", "round");
  svg.setAttribute("stroke-linejoin", "round");
  svg.classList.add("set__heading-icon");
  for (const [tag, attrs] of SECTION_ICONS[name] || []) {
    const node = document.createElementNS(ICON_NS, tag);
    for (const key in attrs) node.setAttribute(key, attrs[key]);
    svg.append(node);
  }
  return svg;
}

/** One accordion group: a native <details> whose summary is the heading. */
function sectionBlock(text, icon, open) {
  const section = document.createElement("details");
  section.className = "set__section";
  section.open = !!open;
  const summary = el("summary", "set__heading");
  const now = el("span", "set__heading-now");
  summary.append(sectionIcon(icon), el("span", "set__heading-text", text), now);
  const body = el("div", "set__body");
  section.append(summary, body);
  return { section: section, summary: summary, body: body, now: now };
}

/** "#rgb"/"#rrggbb"/"rgb(…)" to [r, g, b], or null. */
function parseColor(value) {
  const text = String(value || "").trim();
  let m = /^#([0-9a-f]{3})$/i.exec(text);
  if (m) {
    return [
      parseInt(m[1][0], 16) * 17,
      parseInt(m[1][1], 16) * 17,
      parseInt(m[1][2], 16) * 17,
    ];
  }
  m = /^#([0-9a-f]{6})$/i.exec(text);
  if (m) {
    return [
      parseInt(m[1].slice(0, 2), 16),
      parseInt(m[1].slice(2, 4), 16),
      parseInt(m[1].slice(4, 6), 16),
    ];
  }
  m = /^rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)/.exec(text);
  if (m) return [Number(m[1]), Number(m[2]), Number(m[3])];
  return null;
}

/** The hue (0..360) of an RGB triple. */
function rgbHue(rgb) {
  const r = rgb[0] / 255;
  const g = rgb[1] / 255;
  const b = rgb[2] / 255;
  const max = Math.max(r, g, b);
  const min = Math.min(r, g, b);
  const d = max - min;
  if (d === 0) return 0;
  let h;
  if (max === r) h = 60 * (((g - b) / d) % 6);
  else if (max === g) h = 60 * ((b - r) / d + 2);
  else h = 60 * ((r - g) / d + 4);
  return (h + 360) % 360;
}

/**
 * The appearance the page actually renders: the theme from the injected
 * color-scheme (Light is the only light theme; of the two dark ones only
 * OLED's background is pure black) and the accent from the applied
 * --primary's hue. Unreadable values come back empty and the caller falls
 * back to the state's names.
 */
function appliedAppearance() {
  const out = { theme: "", accent: "" };
  try {
    const root = getComputedStyle(document.documentElement);
    const scheme = root.colorScheme;
    if (scheme === "light") {
      out.theme = "light";
    } else if (scheme === "dark") {
      const bg = parseColor(getComputedStyle(document.body).backgroundColor);
      out.theme = bg && bg[0] === 0 && bg[1] === 0 && bg[2] === 0 ? "oled" : "dark";
    }
    const primary = parseColor(root.getPropertyValue("--primary"));
    if (primary) {
      const hue = rgbHue(primary);
      let best = "";
      let bestDist = 361;
      for (const [name, ref] of ACCENT_HUES) {
        let dist = Math.abs(hue - ref);
        if (dist > 180) dist = 360 - dist;
        if (dist < bestDist) {
          bestDist = dist;
          best = name;
        }
      }
      out.accent = best;
    }
  } catch (err) {
    // Fall through to the state fallback.
  }
  return out;
}

/**
 * The font the page actually renders, from the injected --ui-font token. The
 * theme block is the applied truth during a reload (State.Theme/State.Accent
 * are construction values), and the font follows the same rule.
 */
function appliedFont() {
  try {
    const value = getComputedStyle(document.documentElement)
      .getPropertyValue("--ui-font").trim();
    return value === "app" || value === "system" ? value : "";
  } catch (err) {
    return "";
  }
}

/** Whether two release tags name the same version (leading "v" ignored). */
function sameRelease(a, b) {
  const norm = (v) => String(v || "").trim().toLowerCase().replace(/^v/, "");
  const x = norm(a);
  return x !== "" && x === norm(b);
}

function storedAutostart() {
  try {
    const v = sessionStorage.getItem(AUTOSTART_KEY);
    return v === "on" || v === "off" ? v : "";
  } catch (err) {
    return "";
  }
}

function storeAutostart(v) {
  try {
    sessionStorage.setItem(AUTOSTART_KEY, v);
  } catch (err) {
    // Session storage is a convenience; the click's value still shows.
  }
}

/**
 * The host's persisted Start at login value from State.Autostart (T4.2):
 * "on"/"off", or "" when the host does not project it (the harness). This is
 * authoritative over the page's session record.
 */
function projectedAutostart(snapshot) {
  if (snapshot && snapshot.autostart === true) return "on";
  if (snapshot && snapshot.autostart === false) return "off";
  return "";
}

/** The daemon setting's display/effective value from a settings snapshot. */
function settingValue(settings, key) {
  switch (key) {
    case "allow_locked":
      return settings.allow_locked ? "on" : "off";
    case "relay_url":
      return settings.relay_url || "";
    case "kill_switch":
      return settings.kill_switch_effective ? "on" : "off";
    case "autoconnect":
      return settings.autoconnect_effective ? "on" : "off";
    case "log_level":
      return settings.log_level || "";
    case "redact_targets":
      return settings.redact_targets ? "on" : "off";
    case "exit_check":
      return settings.exit_check ? "on" : "off";
    case "doh_provider":
      return settings.doh_provider || "";
    case "dns_upstream":
      return settings.dns_upstream || "";
    case "edge_address":
      return settings.edge_address || "";
    case "upstream_proxy":
      return settings.upstream_proxy || "";
    case "exclude_cidrs":
      return (settings.exclude_cidrs || []).join(", ");
    case "allow_lan":
      return settings.allow_lan ? "on" : "off";
    case "mtu":
      return String(settings.mtu);
    case "socks_port":
      return String(settings.socks_port);
    case "tls_split":
      return settings.tls_split || "";
    case "http_proxy":
      return settings.http_proxy ? "on" : "off";
    case "http_proxy_port":
      return String(settings.http_proxy_port);
    case "solve_challenges":
      return settings.solve_challenges ? "on" : "off";
    case "keepalive_profile":
      return settings.keepalive_profile || "";
  }
  return "";
}

/** A cheap identity for the settings snapshot (see syncService). */
function settingsSignature(settings) {
  return settings ? JSON.stringify(settings) : "";
}

/** The notice identity used by the mutation guards. */
function noticeMark(notice) {
  if (!notice) return "";
  return JSON.stringify({
    code: notice.code || "",
    params: notice.params || {},
    tone: notice.tone || "",
  });
}

/** One catalog key for a daemon setting. */
function settingKey(key, suffix) {
  return "settings." + key + "." + suffix;
}

/** The localized label for one daemon setting key. */
function settingLabel(key) {
  if (!key) return "";
  if (key === "language") return t("onboarding.language.label");
  if (key === "allow_locked") return t("settings.allow_locked.label");
  if (key === "relay_url") return t("settings.relay_url.label");
  if (key === "relay_token") return t("settings.relay_token.label");
  if (SERVICE_ROWS.some(function (spec) { return spec.key === key; })) {
    return t(settingKey(key, "label"));
  }
  return key;
}

/** The localized label for one [value, key] option table. */
function choiceLabel(options, value) {
  const found = options.find(function (option) { return option[0] === value; });
  return found ? t(found[1]) : value;
}

/** The display word for one setting value (toggle or cycle). */
function optionText(spec, value) {
  if (value === "on") return t("common.on");
  if (value === "off") return t("common.off");
  if (spec && spec.kind === "cycle") return t(settingKey(spec.key, "option." + value));
  return value;
}

/** One settings notice with its localized summary and raw error detail. */
function settingsNoticeText(notice) {
  const presentation = noticeText(notice);
  if (!notice) return presentation;
  const code = notice.code || "";
  const params = notice.params || {};
  if (code === "settings.saved") {
    return {
      text: t("notice.settings.saved", { setting: settingLabel(params.key) }),
      detail: presentation.detail,
      tone: presentation.tone,
    };
  }
  if (code === "settings.reset") {
    return {
      text: t("notice.settings.reset", { setting: settingLabel(params.key) }),
      detail: presentation.detail,
      tone: presentation.tone,
    };
  }
  if (code === "settings.relay.unreachable" && !presentation.detail && params.status) {
    return { text: presentation.text, detail: "HTTP " + params.status, tone: presentation.tone };
  }
  return presentation;
}

/** One relay probe result as the settings copy the spec pins. */
function relayText(result) {
  if (!result) return "";
  if (result.ok) {
    return result.latency_ms == null
      ? t("settings.relay.ok")
      : t("settings.relay.ok_latency", { latency: formatNumber(Math.round(Number(result.latency_ms))) });
  }
  if (result.status === 401 || result.status === 403) {
    return t("settings.relay.rejected");
  }
  if (result.error) return t("settings.relay.unreachable_error", { error: result.error });
  if (result.status) return t("settings.relay.unreachable_status", { status: result.status });
  return t("settings.relay.unreachable");
}

/** Build one app-section row: label, control area, no override treatment. */
function appRow(labelText, hint, control) {
  const row = el("div", "set__row");
  row.title = hint;
  const label = el("span", "set__label", labelText);
  const area = el("div", "set__control");
  area.append(control);
  row.append(label, area);
  return { row: row, control: area };
}

/** Build one choice-button group: accessible names `<Row>: <Option>`. */
function choiceGroup(labelText, options, onChoose) {
  const group = el("div", "set__choices");
  group.setAttribute("role", "group");
  group.setAttribute("aria-label", labelText);
  const buttons = new Map();
  for (const [value, text] of options) {
    const button = el("button", "button button--outline set__choice", text);
    button.type = "button";
    button.dataset.value = value;
    button.setAttribute("aria-label", labelText + ": " + text);
    button.addEventListener("click", () => onChoose(value));
    group.append(button);
    buttons.set(value, button);
  }
  return { group: group, buttons: buttons };
}

/** Build the screen's DOM and return its element references. */
function build(host, handlers) {
  const root = el("div", "set");

  const refresh = el("button", "button button--tonal set__refresh", t("common.refresh"));
  refresh.type = "button";
  const actions = el("div", "set__actions");
  actions.append(refresh);

  const pane = el("div", "set__rows");
  pane.hidden = true;

  const accountGroup = el("div", "set__account");
  const accountHost = el("div", "set__account-body");
  accountGroup.append(accountHost);

  const appGroup = sectionBlock(t("settings.group.app"), "app", true);
  const appSection = appGroup.section;
  const appBody = appGroup.body;
  // At wide widths the app body is two columns (language/theme/autostart on
  // the leading side, accent/version on the trailing side); narrow stays one.
  const appGrid = el("div", "set__app-grid");
  const appLeading = el("div", "set__app-col");
  const appTrailing = el("div", "set__app-col");
  appGrid.append(appLeading, appTrailing);
  appBody.append(appGrid);

  // Language row: the same three-option control as onboarding, first in the
  // Kumiho app group.
  const language = choiceGroup(t("onboarding.language.label"),
    LANGUAGE_OPTIONS.map(function (option) { return [option[0], t(option[1])]; }), handlers.onLanguage);
  const languageNote = el("p", "set__note");
  languageNote.hidden = true;
  const languageControl = el("div", "set__language");
  languageControl.append(language.group, languageNote);
  const languageRow = appRow(t("onboarding.language.label"), t("settings.language.hint"), languageControl);
  appLeading.append(languageRow.row);

  // Theme row.
  const theme = choiceGroup(t("settings.theme.label"),
    THEME_OPTIONS.map(function (option) { return [option[0], t(option[1])]; }), handlers.onTheme);
  const themeRow = appRow(t("settings.theme.label"), t("settings.theme.hint"), theme.group);
  appLeading.append(themeRow.row);

  // Font row.
  const font = choiceGroup(t("settings.font.label"),
    FONT_OPTIONS.map(function (option) { return [option[0], t(option[1])]; }), handlers.onFont);
  const fontRow = appRow(t("settings.font.label"), t("settings.font.hint"), font.group);
  appLeading.append(fontRow.row);

  // Accent row.
  const accent = choiceGroup(t("settings.accent.label"),
    ACCENT_OPTIONS.map(function (option) { return [option[0], t(option[1])]; }), handlers.onAccent);
  const accentRow = appRow(t("settings.accent.label"), t("settings.accent.hint"), accent.group);
  appTrailing.append(accentRow.row);

  // Start at login row.
  const autostart = el("button", "button button--tonal set__toggle", t("common.on"));
  autostart.type = "button";
  autostart.addEventListener("click", handlers.onAutostart);
  const autostartRow = appRow(
    t("settings.autostart.label"),
    t("settings.autostart.hint"),
    autostart
  );
  appLeading.append(autostartRow.row);

  // Version and the manual update check (D9).
  const version = el("span", "set__version");
  const updateCheck = el("button", "button button--tonal set__update-check", t("settings.update.check"));
  updateCheck.type = "button";
  updateCheck.addEventListener("click", handlers.onUpdateCheck);
  const updateResult = el("span", "set__update-result");
  updateResult.hidden = true;
  const updateLink = el("button", "button button--text set__update-link", t("settings.update.open"));
  updateLink.type = "button";
  updateLink.hidden = true;
  updateLink.addEventListener("click", handlers.onUpdateLink);
  const updateArea = el("div", "set__control set__control--wrap");
  updateArea.append(version, updateCheck, updateResult, updateLink);
  const versionRow = appRow(
    t("settings.version.label"),
    t("settings.version.hint"),
    updateArea
  );
  appTrailing.append(versionRow.row);

  // The Background service rows in the inventory's canonical order.
  const serviceGroup = sectionBlock(t("settings.group.service"), "service", false);
  const serviceSection = serviceGroup.section;
  const serviceBody = serviceGroup.body;
  const serviceRows = [];
  for (const spec of SERVICE_ROWS) {
    const labelText = t(settingKey(spec.key, "label"));
    const hintText = t(settingKey(spec.key, "hint"));
    const row = el("div", "set__row");
    row.title = hintText;
    const label = el("span", "set__label", labelText);
    const area = el("div", "set__control");
    const entry = { spec: spec, row: row, value: "", label: labelText };
    if (spec.kind === "toggle" || spec.kind === "cycle") {
      const button = el("button", "button button--tonal set__toggle");
      button.type = "button";
      button.addEventListener("click", () => handlers.onActivate(entry));
      entry.button = button;
      area.append(button);
      if (spec.immediate) {
        area.append(el("span", "set__chip-now", t("common.now")));
      }
    } else {
      const input = document.createElement("input");
      input.className = "input set__edit";
      input.type = spec.kind === "number" ? "number" : "text";
      input.autocomplete = "off";
      input.spellcheck = false;
      input.id = "set-" + spec.key;
      input.placeholder = spec.cue ? t(settingKey(spec.key, "cue")) : "";
      input.setAttribute("aria-label", labelText);
      input.addEventListener("keydown", (event) => {
        if (event.key === "Enter") {
          event.preventDefault();
          handlers.onApply(entry);
        }
      });
      const apply = el("button", "button button--tonal set__apply", t("settings.action.apply"));
      apply.type = "button";
      apply.setAttribute("aria-label", t("settings.action.apply_aria", { label: labelText }));
      apply.addEventListener("click", () => handlers.onApply(entry));
      entry.input = input;
      entry.apply = apply;
      area.append(input, apply);
    }
    const mark = el("span", "set__override", t("settings.action.overridden"));
    mark.hidden = true;
    const reset = el("button", "button button--tonal set__reset", t("settings.action.reset"));
    reset.type = "button";
    reset.setAttribute("aria-label", t("settings.action.reset_aria", { label: labelText }));
    reset.hidden = true;
    reset.addEventListener("click", () => handlers.onReset(entry));
    entry.mark = mark;
    entry.reset = reset;
    row.append(label, area, mark, reset);
    serviceBody.append(row);
    serviceRows.push(entry);
  }

  // Region controls. These sit in the Background service pane after the
  // canonical rows: allow_locked, the control-plane relay URL, the
  // write-only token, and the one-shot relay probe.
  const regionRow = el("div", "set__row");
  regionRow.title = t("settings.allow_locked.hint");
  const regionLabel = el("span", "set__label", t("settings.allow_locked.label"));
  const regionArea = el("div", "set__control");
  const allowLocked = el("button", "button button--tonal set__toggle");
  allowLocked.type = "button";
  allowLocked.addEventListener("click", () => handlers.onAllowLocked());
  const allowLockedMark = el("span", "set__override", t("settings.action.overridden"));
  allowLockedMark.hidden = true;
  const allowLockedReset = el("button", "button button--tonal set__reset", t("settings.action.reset"));
  allowLockedReset.type = "button";
  allowLockedReset.setAttribute("aria-label", t("settings.action.reset_aria", { label: t("settings.allow_locked.label") }));
  allowLockedReset.hidden = true;
  allowLockedReset.addEventListener("click", () => handlers.onResetKey("allow_locked"));
  regionArea.append(allowLocked);
  regionRow.append(regionLabel, regionArea, allowLockedMark, allowLockedReset);

  const relayRow = el("div", "set__row");
  relayRow.title = t("settings.relay_url.hint");
  const relayLabel = el("span", "set__label", t("settings.relay_url.label"));
  const relayArea = el("div", "set__control");
  const relayInput = document.createElement("input");
  relayInput.className = "input set__edit";
  relayInput.type = "url";
  relayInput.autocomplete = "off";
  relayInput.spellcheck = false;
  relayInput.id = "set-relay_url";
  relayInput.placeholder = "https://relay.example.test";
  relayInput.setAttribute("aria-label", t("settings.relay_url.label"));
  relayInput.addEventListener("keydown", (event) => {
    if (event.key === "Enter") {
      event.preventDefault();
      handlers.onSaveRelayURL();
    }
  });
  const relayApply = el("button", "button button--tonal set__apply", t("settings.action.apply"));
  relayApply.type = "button";
  relayApply.setAttribute("aria-label", t("settings.action.apply_aria", { label: t("settings.relay_url.label") }));
  relayApply.addEventListener("click", () => handlers.onSaveRelayURL());
  relayArea.append(relayInput, relayApply);
  const relayMark = el("span", "set__override", t("settings.action.overridden"));
  relayMark.hidden = true;
  const relayReset = el("button", "button button--tonal set__reset", t("settings.action.reset"));
  relayReset.type = "button";
  relayReset.setAttribute("aria-label", t("settings.action.reset_aria", { label: t("settings.relay_url.label") }));
  relayReset.hidden = true;
  relayReset.addEventListener("click", () => handlers.onResetKey("relay_url"));
  relayRow.append(relayLabel, relayArea, relayMark, relayReset);

  const tokenRow = el("div", "set__row");
  tokenRow.title = t("settings.relay_token.hint");
  const tokenLabel = el("span", "set__label", t("settings.relay_token.label"));
  const tokenArea = el("div", "set__control");
  const tokenInput = document.createElement("input");
  tokenInput.className = "input set__edit";
  tokenInput.type = "password";
  tokenInput.autocomplete = "new-password";
  tokenInput.spellcheck = false;
  tokenInput.id = "set-relay_token";
  tokenInput.placeholder = t("settings.relay_token.placeholder");
  tokenInput.setAttribute("aria-label", t("settings.relay_token.label"));
  tokenInput.addEventListener("keydown", (event) => {
    if (event.key === "Enter") {
      event.preventDefault();
      handlers.onSaveRelayToken();
    }
  });
  const tokenSave = el("button", "button button--tonal set__apply", t("settings.relay_token.save"));
  tokenSave.type = "button";
  tokenSave.setAttribute("aria-label", t("settings.relay_token.save_aria"));
  tokenSave.addEventListener("click", () => handlers.onSaveRelayToken());
  const tokenClear = el("button", "button button--tonal set__reset", t("settings.relay_token.clear"));
  tokenClear.type = "button";
  tokenClear.setAttribute("aria-label", t("settings.relay_token.clear_aria"));
  tokenClear.addEventListener("click", () => handlers.onClearRelayToken());
  tokenArea.append(tokenInput, tokenSave, tokenClear);
  const tokenSet = el("span", "set__token-state", t("settings.relay_token.not_set"));
  tokenRow.append(tokenLabel, tokenArea, tokenSet);

  const testRow = el("div", "set__row");
  testRow.title = t("settings.relay.test.hint");
  const testLabel = el("span", "set__label", t("settings.relay.test.label"));
  const testArea = el("div", "set__control");
  const testButton = el("button", "button button--tonal set__apply", t("settings.relay.test.label"));
  testButton.type = "button";
  testButton.setAttribute("aria-label", t("settings.relay.test.label"));
  testButton.addEventListener("click", () => handlers.onRelayTest());
  const testResult = el("span", "set__relay-result");
  testResult.hidden = true;
  testArea.append(testButton, testResult);
  testRow.append(testLabel, testArea);

  const guideRow = el("div", "set__row");
  guideRow.title = t("settings.blocked_region.guide.hint");
  const guideLabel = el("span", "set__label", t("settings.blocked_region.guide.label"));
  const guideArea = el("div", "set__control");
  const guideButton = el("button", "button button--tonal set__apply", t("settings.blocked_region.guide.open"));
  guideButton.type = "button";
  guideButton.setAttribute("aria-label", t("settings.blocked_region.guide.open_aria"));
  guideButton.addEventListener("click", () => handlers.onOpenGuide());
  guideArea.append(guideButton);
  guideRow.append(guideLabel, guideArea);

  const regionGroup = sectionBlock(t("settings.group.region"), "region", false);
  const regionSection = regionGroup.section;
  const regionBody = regionGroup.body;
  regionBody.append(guideRow, regionRow, relayRow, tokenRow, testRow);

  pane.append(accountGroup, appSection, serviceSection, regionSection);

  const status = el("p", "set__status");
  status.setAttribute("aria-live", "polite");
  status.hidden = true;
  const details = el("p", "set__details");
  details.dir = "ltr";
  details.hidden = true;

  root.append(actions, pane, status, details);
  host.append(root);

  return {
    root: root,
    refresh: refresh,
    pane: pane,
    accountHost: accountHost,
    themeButtons: theme.buttons,
    accentButtons: accent.buttons,
    fontButtons: font.buttons,
    languageButtons: language.buttons,
    languageNote: languageNote,
    appNow: appGroup.now,
    serviceNow: serviceGroup.now,
    regionNow: regionGroup.now,
    autostart: autostart,
    version: version,
    updateCheck: updateCheck,
    updateResult: updateResult,
    updateLink: updateLink,
    serviceRows: serviceRows,
    region: {
      allowLocked: allowLocked,
      allowLockedMark: allowLockedMark,
      allowLockedReset: allowLockedReset,
      relayInput: relayInput,
      relayApply: relayApply,
      relayMark: relayMark,
      relayReset: relayReset,
      tokenInput: tokenInput,
      tokenSave: tokenSave,
      tokenClear: tokenClear,
      tokenSet: tokenSet,
      testButton: testButton,
      testResult: testResult,
    },
    status: status,
    details: details,
  };
}

export default {
  mount(host, ctx) {
    // Per-mount view state. The store hands parsed snapshots (a fresh object
    // graph per envelope), so identity checks use signatures, never
    // references.
    const view = {
      busy: false,
      busyMark: "",
      busyTimer: 0,
      updateBusy: false,
      updateMark: "",
      updateTimer: 0,
      settingsMark: null,
      // The click's own choice, shown until the page re-reads the applied
      // appearance (theme/accent) or the session ends (autostart).
      picked: { theme: "", accent: "", font: "", autostart: "" },
      statusText: null,
      statusTone: null,
      statusDetail: null,
      languageError: "",
    };

    function setBusyTimer(which) {
      if (which === "update") {
        clearTimeout(view.updateTimer);
        view.updateTimer = setTimeout(function () {
          view.updateTimer = 0;
          if (view.updateBusy) {
            endUpdate();
            render();
          }
        }, SETTLE_MS);
      } else {
        clearTimeout(view.busyTimer);
        view.busyTimer = setTimeout(function () {
          view.busyTimer = 0;
          if (view.busy) {
            endBusy();
            render();
          }
        }, SETTLE_MS);
      }
    }

    // beginBusy/endBusy guard the daemon-row mutations: one change at a time,
    // every service control ignored until it settles (inventory §Settings).
    function beginBusy() {
      view.busy = true;
      view.busyMark = fingerprint(ctx.store.get());
      setBusyTimer("mutate");
      render();
    }

    function endBusy() {
      view.busy = false;
      clearTimeout(view.busyTimer);
      view.busyTimer = 0;
    }

    function beginUpdate() {
      view.updateBusy = true;
      view.updateMark = updateFingerprint(ctx.store.get());
      setBusyTimer("update");
      render();
    }

    function endUpdate() {
      view.updateBusy = false;
      clearTimeout(view.updateTimer);
      view.updateTimer = 0;
    }

    // The daemon mutation's completion evidence: the settings notice moving
    // (success or failure) or the reloaded snapshot changing (values/marks).
    // A byte-identical repeat moves neither and ends at the settle timer.
    function fingerprint(snapshot) {
      return (
        noticeMark(snapshot.settings_notice) + "\u0000" + settingsSignature(snapshot.settings)
      );
    }

    // The update check's completion evidence: the settings notice (its
    // result) or the Update projection changing.
    function updateFingerprint(snapshot) {
      return noticeMark(snapshot.settings_notice) + "\u0000" + JSON.stringify(snapshot.update || null);
    }

    function run(name, payload) {
      return ctx.send(name, payload).then(function (err) {
        if (err) console.warn("kumiho: settings " + name + " refused: " + err);
        return err;
      });
    }

    function render() {
      const snapshot = ctx.store.get();
      if (view.busy && fingerprint(snapshot) !== view.busyMark) endBusy();
      if (view.updateBusy && updateFingerprint(snapshot) !== view.updateMark) endUpdate();
      renderActions();
      renderPane(snapshot);
      renderStatus(snapshot);
    }

    function renderActions() {
      // Both guards are visible on the update button: while either an update
      // check or a daemon change is in flight the check is ignored, and the
      // button says so (since the mutual refusals below are silent).
      ui.updateCheck.disabled = view.updateBusy || view.busy;
    }

    function renderPane(snapshot) {
      const settings = snapshot.settings || null;
      // The rows pane is hidden entirely until the first successful snapshot
      // (inventory §Settings "Rows pane states").
      const hidden = !settings;
      if (ui.pane.hidden !== hidden) ui.pane.hidden = hidden;
      renderApp(snapshot);
      if (settings && settingsSignature(settings) !== view.settingsMark) {
        view.settingsMark = settingsSignature(settings);
        syncService(settings);
      }
      renderRegion(snapshot, settings);
      renderServiceDisabled();
    }

    /**
     * The appearance marks: the page's applied values (which survive the
     * shell's reload) with the click's own choice on top, and the state's
     * names as the last-resort fallback.
     */
    function renderApp(snapshot) {
      const applied = appliedAppearance();
      const theme = view.picked.theme || applied.theme || snapshot.theme || "";
      const accent = view.picked.accent || applied.accent || snapshot.accent || "";
      const font = view.picked.font || appliedFont() || "app";
      for (const [value, button] of ui.themeButtons) {
        const selected = value === theme;
        button.setAttribute("aria-pressed", selected ? "true" : "false");
      }
      for (const [value, button] of ui.accentButtons) {
        const selected = value === accent;
        button.setAttribute("aria-pressed", selected ? "true" : "false");
      }
      for (const [value, button] of ui.fontButtons) {
        const selected = value === font;
        button.setAttribute("aria-pressed", selected ? "true" : "false");
      }

      const autostart =
        view.picked.autostart || projectedAutostart(snapshot) || storedAutostart() || "on";
      ui.autostart.textContent = t(autostart === "on" ? "common.on" : "common.off");
      ui.autostart.setAttribute("aria-label", t("settings.autostart.aria", { value: ui.autostart.textContent }));

      const preference = (snapshot.settings && snapshot.settings.language) || "system";
      for (const [value, button] of ui.languageButtons) {
        const selected = value === preference;
        button.setAttribute("aria-pressed", selected ? "true" : "false");
      }
      const systemCode = snapshot.system_language === "fa" || snapshot.system_language === "en"
        ? snapshot.system_language
        : "en";
      const systemName = t(systemCode === "fa" ? "onboarding.language.persian" : "onboarding.language.english");
      ui.languageNote.textContent = t("onboarding.language.system_note", { language: systemName });
      ui.languageNote.hidden = preference !== "system";
      ui.appNow.textContent = t("summary.app", {
        theme: choiceLabel(THEME_OPTIONS, theme),
        accent: choiceLabel(ACCENT_OPTIONS, accent),
        language: choiceLabel(LANGUAGE_OPTIONS, preference),
      });

      const up = snapshot.update || {};
      ui.version.textContent = up.current || "";
      if (up.checked_at && up.latest && !sameRelease(up.current, up.latest)) {
        ui.updateResult.textContent = t("settings.update.available", { version: up.latest });
        ui.updateResult.hidden = false;
        ui.updateLink.hidden = !up.url;
      } else if (up.checked_at) {
        ui.updateResult.textContent = t("settings.update.current");
        ui.updateResult.hidden = false;
        ui.updateLink.hidden = true;
      } else {
        ui.updateResult.hidden = true;
        ui.updateLink.hidden = true;
      }
    }

    /** Push one settings snapshot into the service rows (values and marks). */
    function syncService(settings) {
      const overridden = {};
      for (const key of settings.overridden || []) overridden[key] = true;
      for (const entry of ui.serviceRows) {
        const value = settingValue(settings, entry.spec.key);
        entry.value = value;
        if (entry.button) {
          const display = optionText(entry.spec, value);
          entry.button.textContent = display;
          entry.button.setAttribute("aria-label", entry.label + ": " + display);
        }
        if (entry.input && entry.input.value !== value) entry.input.value = value;
        const marked = !!overridden[entry.spec.key];
        entry.mark.hidden = !marked;
        entry.reset.hidden = !marked;
      }
      function onOff(value) {
        return t(value === "on" ? "common.on" : "common.off");
      }
      ui.serviceNow.textContent = t("summary.service", {
        kill_switch: onOff(settingValue(settings, "kill_switch")),
        autoconnect: onOff(settingValue(settings, "autoconnect")),
      });
    }

    /** Push the Region block values, marks and probe result. */
    function renderRegion(snapshot, settings) {
      if (!settings) return;
      const overridden = new Set(settings.overridden || []);
      const allow = !!settings.allow_locked;
      const allowWord = t(allow ? "common.on" : "common.off");
      ui.region.allowLocked.textContent = allowWord;
      ui.region.allowLocked.setAttribute("aria-label", t("settings.allow_locked.aria", { value: allowWord }));
      ui.region.allowLockedMark.hidden = !overridden.has("allow_locked");
      ui.region.allowLockedReset.hidden = !overridden.has("allow_locked");

      const url = settings.relay_url || "";
      if (document.activeElement !== ui.region.relayInput &&
          ui.region.relayInput.value !== url) {
        ui.region.relayInput.value = url;
      }
      ui.region.relayMark.hidden = !overridden.has("relay_url");
      ui.region.relayReset.hidden = !overridden.has("relay_url");
      const relay = !!(url || settings.relay_token_set);
      ui.regionNow.textContent = t("summary.region", {
        relay: t(relay ? "summary.relay.configured" : "summary.relay.not_configured"),
        locked: allowWord,
      });

      // The token input is write-only: never populated from state, and the
      // snapshot only carries the boolean.
      ui.region.tokenSet.textContent = settings.relay_token_set
        ? t("settings.relay_token.set")
        : t("settings.relay_token.not_set");
      const result = relayText(snapshot.relay_test);
      ui.region.testResult.textContent = result;
      ui.region.testResult.hidden = !result;
      if (snapshot.relay_test && snapshot.relay_test.ok === false) {
        ui.region.testResult.dataset.tone = "bad";
      } else {
        delete ui.region.testResult.dataset.tone;
      }
    }

    /**
     * Enable/disable the service controls with the mutation guard: every
     * daemon-row control is ignored while one change is in flight
     * (inventory §Settings).
     */
    function renderServiceDisabled() {
      for (const entry of ui.serviceRows) {
        if (entry.button) entry.button.disabled = view.busy;
        if (entry.input) entry.input.disabled = view.busy;
        if (entry.apply) entry.apply.disabled = view.busy;
        if (entry.reset) entry.reset.disabled = view.busy;
      }
      const region = ui.region;
      region.allowLocked.disabled = view.busy;
      region.allowLockedReset.disabled = view.busy;
      region.relayInput.disabled = view.busy;
      region.relayApply.disabled = view.busy;
      region.relayReset.disabled = view.busy;
      region.tokenInput.disabled = view.busy;
      region.tokenSave.disabled = view.busy;
      region.tokenClear.disabled = view.busy;
      region.testButton.disabled = view.busy || view.updateBusy;
    }

    function renderStatus(snapshot) {
      const notice = snapshot.settings_notice;
      const presentation = settingsNoticeText(notice);
      let text = "";
      let tone = "";
      let detail = "";
      if (view.languageError) {
        text = t("onboarding.language.save_failed");
        tone = "bad";
        detail = view.languageError;
      } else if (view.busy) {
        text = t("settings.status.applying");
      } else if (view.updateBusy) {
        text = t("settings.status.checking");
      } else if (!snapshot.settings && !(notice && notice.tone === "bad")) {
        text = t("settings.status.loading");
      } else if (notice && notice.tone === "bad") {
        text = presentation.text;
        tone = "bad";
        detail = presentation.detail;
      } else if (presentation.text) {
        text = presentation.text;
        if (notice.tone === "good") tone = "good";
        else if (notice.tone === "warn") tone = "warn";
        detail = presentation.detail;
      }
      if (text === view.statusText && tone === view.statusTone && detail === view.statusDetail) return;
      view.statusText = text;
      view.statusTone = tone;
      view.statusDetail = detail;
      ui.status.textContent = text;
      ui.status.title = text;
      if (tone) ui.status.dataset.tone = tone;
      else delete ui.status.dataset.tone;
      ui.status.hidden = text === "";
      ui.details.textContent = detail;
      ui.details.hidden = detail === "";
    }

    /**
     * One daemon-row mutation through the busy guard. A mutation is refused
     * while an update check is in flight as well: the two share the settings
     * notice slot, so letting them overlap would let one completion release
     * the other's guard (inventory §Settings: one change at a time).
     */
    function mutate(payload) {
      if (view.busy || view.updateBusy) return;
      beginBusy();
      run("settings_set", payload).then(function (err) {
        if (!err) return;
        endBusy();
        render();
      });
    }

    function effectiveLanguage(choice, snapshot) {
      if (choice === "en" || choice === "fa") return choice;
      if (snapshot.system_language === "en" || snapshot.system_language === "fa") {
        return snapshot.system_language;
      }
      return currentLanguage();
    }

    const handlers = {
      onLanguage(value) {
        const snapshot = ctx.store.get() || {};
        const previous = currentLanguage();
        const effective = effectiveLanguage(value, snapshot);
        view.languageError = "";
        setLanguage(effective).catch(function (err) {
          console.error("kumiho: language switch failed", err);
        });
        ctx.send("settings_set", { key: "language", value: value }).then(function (err) {
          if (!err) {
            return ctx.send("prefs_set", { language: effective }).then(function (cacheErr) {
              if (cacheErr) console.warn("kumiho: could not cache the language: " + cacheErr);
            });
          }
          view.languageError = err;
          setLanguage(previous).catch(function (switchErr) {
            console.error("kumiho: language rollback failed", switchErr);
          });
          render();
          console.warn("kumiho: language change refused: " + err);
        });
      },

      onTheme(value) {
        view.picked.theme = value;
        render();
        run("prefs_set", { theme: value }).then(function (err) {
          if (!err) return;
          view.picked.theme = "";
          render();
        });
      },

      onAccent(value) {
        view.picked.accent = value;
        render();
        run("prefs_set", { accent: value }).then(function (err) {
          if (!err) return;
          view.picked.accent = "";
          render();
        });
      },

      onFont(value) {
        view.picked.font = value;
        render();
        run("prefs_set", { font: value }).then(function (err) {
          if (!err) return;
          view.picked.font = "";
          render();
        });
      },

      onAutostart() {
        const current =
          view.picked.autostart || projectedAutostart(ctx.store.get()) || storedAutostart() || "on";
        const next = current === "on" ? false : true;
        view.picked.autostart = next ? "on" : "off";
        storeAutostart(view.picked.autostart);
        render();
        run("prefs_set", { autostart: next }).then(function (err) {
          if (!err) return;
          // A host refusal means nothing was saved: show the prior value
          // again (the session record included).
          view.picked.autostart = current;
          storeAutostart(current);
          render();
        });
      },

      onUpdateCheck() {
        // The check is refused while a daemon change is in flight (the
        // mutation guard's mirror; see mutate).
        if (view.updateBusy || view.busy) return;
        beginUpdate();
        run("update_check", {}).then(function (err) {
          if (!err) return;
          endUpdate();
          render();
        });
      },

      onUpdateLink() {
        const url = (ctx.store.get().update || {}).url;
        if (!url) return;
        run("open_external", { url: url });
      },

      onActivate(entry) {
        if (view.busy || view.updateBusy) return;
        const spec = entry.spec;
        if (spec.kind === "toggle") {
          mutate({ key: spec.key, value: entry.value === "on" ? "off" : "on" });
          return;
        }
        const index = spec.options.indexOf(entry.value);
        const next = spec.options[(index + 1) % spec.options.length];
        mutate({ key: spec.key, value: next });
      },

      onApply(entry) {
        // The row's raw text; the daemon validates (inventory §Settings).
        mutate({ key: entry.spec.key, value: entry.input.value });
      },

      onReset(entry) {
        mutate({ key: entry.spec.key, reset: true });
      },

      onAllowLocked() {
        const settings = ctx.store.get().settings || {};
        mutate({ key: "allow_locked", value: settings.allow_locked ? "off" : "on" });
      },

      onSaveRelayURL() {
        mutate({ key: "relay_url", value: ui.region.relayInput.value });
      },

      onResetKey(key) {
        mutate({ key: key, reset: true });
      },

      onSaveRelayToken() {
        const value = ui.region.tokenInput.value;
        if (!value) return;
        // Clear the field before the round trip: the token is write-only and
        // must not linger in the DOM after Save.
        ui.region.tokenInput.value = "";
        mutate({ key: "relay_token", value: value });
      },

      onClearRelayToken() {
        ui.region.tokenInput.value = "";
        mutate({ key: "relay_token", reset: true });
      },

      onRelayTest() {
        if (view.busy || view.updateBusy) return;
        run("relay_test", {}).then(function (err) {
          if (err) console.warn("kumiho: settings relay_test refused: " + err);
        });
      },

      onOpenGuide() {
        ctx.navigate("blocked-region");
      },
    };

    const ui = build(host, handlers);

    // The Account section owns its own store subscription, account dialogs and
    // browser flow; Settings only gives it a slot and its lifecycle.
    accountSection.mount(ui.accountHost, ctx);

    // Refresh restores every row's stored value (the walk screen's rule):
    // re-sync from the last known snapshot immediately, then ask for a fresh
    // one.
    function onRefresh() {
      view.settingsMark = null;
      render();
      run("settings_get", {});
      accountSection.refresh();
    }

    // The rows pane's deliberate scrolling: three rows per notch, small
    // deltas (trackpads) native, and Tab revealing the focused row.
    function onWheel(event) {
      if (Math.abs(event.deltaY) < WHEEL_NOTCH_MIN) return;
      event.preventDefault();
      ui.pane.scrollTop += (event.deltaY > 0 ? 1 : -1) * WHEEL_ROWS * ROW_PX;
    }

    function onFocusIn(event) {
      if (!ui.pane.contains(event.target)) return;
      event.target.scrollIntoView({ block: "nearest" });
    }

    ui.refresh.addEventListener("click", onRefresh);
    ui.pane.addEventListener("wheel", onWheel, { passive: false });
    ui.pane.addEventListener("focusin", onFocusIn);

    const unsubscribe = ctx.store.subscribe(render);

    cleanup = function () {
      unsubscribe();
      accountSection.unmount();
      clearTimeout(view.busyTimer);
      clearTimeout(view.updateTimer);
    };
  },

  unmount() {
    if (cleanup) cleanup();
    cleanup = null;
  },
};
