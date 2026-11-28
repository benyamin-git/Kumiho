# GUI redesign and Android visual parity — implementation plan (2026-11-28)

**Status:** Draft for review. No app code has been changed.
**Design authority:** the six directions approved in the 2026-11-28 review. The
session references are `/tmp/opencode/kumiho-mockups/2-deck.html`,
`loc-2.html`, `set-4.html`, `log-4.html`, `diag-2.html` and `guide-1.html`;
the decisions are restated below so this plan is self-contained.
**Goal:** ship the approved Control deck, Sidecar, Accordion, Triage,
Attention and Guide stack directions on the Windows GUI, then bring the
Android phone and TV screens into the same visual language without changing
engine behavior, IPC, or protocol v1.

## Decision log

| # | Decision | Rationale | Status | Source |
| --- | --- | --- | --- | --- |
| D1 | Dashboard: **Control deck** | One connection banner with the power control and four live tiles reads in one glance. | decided | user |
| D2 | Locations: **Sidecar** | Keeps the server list flat and puts selection, Fastest and actions in a stable rail. | decided | user |
| D3 | Settings: **Accordion** | Long service and region groups need live summaries instead of a wall of rows. | decided | user |
| D4 | Logs: **Triage** | Health counts and a Problems shortcut make the stream actionable. | decided | user |
| D5 | Diagnostics: **Attention** | Failed and warning checks need explanations and fixes; passed checks can stay compact. | decided | user |
| D6 | Blocked region: **Guide stack** | Prepared pass first, network evidence second, fallbacks third. | decided | user |
| D7 | Shared desktop language: raised `surface-container-3` cards, `surface-container-2` low tiles, hairlines, 40 px controls, 4 px spacing, no shadows or gradients, blue default accent. | Matches the approved mockups and the house design floor. | decided | user + mockups |
| D8 | Do not add the mockups' illustrative header refresh. Keep each page's existing screen-specific refresh action. | Every refresh sends a different action; a second header control would duplicate or mislead. | assumed | recommendation |
| D9 | Add `finished_at` to the Diagnostics GUI projection from `doctor.Report.Time`; omit run duration. | The report has a timestamp but no duration; do not invent one. | assumed | recommendation |
| D10 | Logs health counts describe the retained 2000-entry buffer, not the whole file. **Problems only** is a shortcut to the Warn+ view, not a separate filter. | The client cannot know file totals; one filter state avoids contradictions. | assumed | recommendation |
| D11 | The Settings account strip keeps full account management in a collapsed **Manage accounts** disclosure. | The mock shows one account, but account switching, rename, remove and add must remain reachable. | assumed | recommendation |
| D12 | Settings starts with **Kumiho app** open; **Background service** and **Region** closed with live summaries. | Keeps the page short while preserving immediate access. | decided | approved guide notes |
| D13 | Guide: merge current Option 1 and the prepared-pass handoff into the hero; Option 2 starts open, Option 3 collapsed. | The approved guide stack is one action path, not four competing cards. | decided | user |
| D14 | Widen Windows content beyond the current 720 px cap; use responsive single-column fallbacks. Android adapts the sidecar into a stacked, then side-by-side, summary rather than a literal desktop rail. | The mock layouts need width; phone width needs a different composition. | assumed | recommendation |
| D15 | Android keeps its account rows directly in Settings instead of hiding switching behind a second desktop-style disclosure. | Touch-first account management is more direct; the visual hierarchy still matches. | assumed | recommendation |
| D16 | Android TV keeps its ten-foot layout, applying the same card levels, summaries and status words rather than copying phone grids. | TV focus and distance rules take precedence over literal parity. | assumed | recommendation |
| D17 | Refresh README desktop/phone/TV screenshots and the affected docs after the visual changes. | The shipped visual record would otherwise contradict the UI. | assumed | recommendation |
| D18 | Android Gradle/emulator suites are run by the user or CI, not from this T3 thread. | Keeps the shared service and emulator stable. | decided | project rules |

No open questions.

## Scope

### In scope

- The six Windows GUI screens named in the brief: Dashboard, Locations,
  Settings, Logs, Diagnostics and the Blocked region guide route.
- Shared Windows card and layout primitives needed by those screens.
- Android phone and TV parity for the same hierarchy: control deck, flat
  locations with selection/Fastest summary, accordion settings, logs health,
  diagnostics attention grouping, and the guide stack.
- English and Persian catalog updates, RTL checks, Light/Dark/OLED checks.
- Visual-capture selectors/state names, README screenshots and user docs.

### Non-goals

- No engine, IPC or protocol v1 changes. `DoctorView` is a GUI projection,
  not a wire type.
- No new daemon commands, settings keys, navigation destinations or account
  operations.
- No redesign of onboarding, the TUI, the CLI, the tray menu or the Android
  setup/permission flows beyond inherited card styling.
- No new runtime dependency, icon package, font or image asset.
- No rewrite of the Windows shell or its 200 px rail.
- No Android behavior change to VPN, split tunneling, update or widget flows.

## Global constraints

- Preserve every existing action and its guard: connect/disconnect, options,
  refresh, search, ping, locked toggle, settings writes and reset, log level,
  follow, clear, export, open folder, doctor run/copy/cleanup/service,
  prepare/connect/recheck/relay and account actions.
- Protocol v1 stays byte-compatible. The only Go behavior change in this plan
  is the additive `finished_at` field on the internal `gui.DoctorView`.
- All user-visible text goes through the catalogs. `en.json` and `fa.json`
  must keep identical keys and placeholders; `internal/gui/web/i18n_test.go`
  and `internal/gui/i18n_test.go` must pass. Android `strings.xml` and
  `values-fa/strings.xml` stay in sync.
- Colour comes from injected theme roles only. Status is always a word plus a
  tone, never colour alone. Use logical CSS properties and test RTL.
- Desktop controls stay at least 40 px; Android touch targets at least 48 dp.
  Use the 4 px spacing grid and the existing type scale.
- Cards use a 1 px hairline, 12 px radius and no shadow. Raised cards use
  `--surface-container-3`; low/nested tiles use `--surface-container-2`.
- No inline colour literals in CSS, no gradients, no decorative icons where a
  word is enough. Technical values (IPs, hosts, URLs) stay LTR with `bdi` or
  the existing `ltrTechnical` helper.
- The Windows content column may grow to 1120 px; prose and forms keep a
  readable measure. At the 900 px minimum window, layouts stack instead of
  clipping.
- Keep dirty-tree safety: inspect `git status` before each task; never revert
  unrelated user changes.

## Shared Windows foundation (Task 0)

**Files**

- `internal/gui/web/static/css/tokens.css`
- `internal/gui/web/static/css/app.css`

**Changes**

1. Add `--content-wide: 1120px` to the layout tokens (or the nearest existing
   content token) and use it from the page styles. Keep `--min-width` and the
   200 px rail untouched.
2. Add shared card modifiers in `app.css`:
   - `.card--raised { background: var(--surface-container-3); }`
   - `.card--low { background: var(--surface-container-2); }`
   The base `.card` stays as-is so onboarding and dialogs do not move
   accidentally.
3. Add shared presentation helpers used by more than one page:
   - `.eyebrow` for the 12 px uppercase-ish label above a title (normal case,
     not letter-spaced beyond the house style).
   - `.status-dot` as an 8 px `currentColor` dot for the deck and health
     strips. The adjacent word remains the source of truth.
   - `.meta-separator` for the `·` separators, with RTL-safe spacing.
4. Add a single responsive rule set for page grids in the page CSS, not in
   `app.css`: two-column layouts collapse at 1023 px viewport width unless a
   page has a more specific breakpoint.
5. Do not change the shell header, rail, dialogs or focus ring.

**Verification**

- `gofmt` not needed for CSS; `go test ./internal/gui/web` still passes.
- Harness at 1080×720 and 900×700: shell header, rail and scrollbars unchanged;
  no horizontal scrollbar; Light/Dark/OLED still resolve.
- `git diff --check`.

**Commit:** `style: add shared raised-card and wide-content primitives`

## Windows screen tasks

### Task 1 — Dashboard: Control deck

**Files**

- `internal/gui/web/static/js/screens/dashboard.js`
- `internal/gui/web/static/css/screens/dashboard.css`
- `internal/gui/web/static/i18n/en.json`
- `internal/gui/web/static/i18n/fa.json`

**Layout**

1. Replace the action row + status card stack with one raised deck:
   - left copy: status word with dot, location title, server and exit IP line,
     and a meta line for uptime, kill switch and autoconnect;
   - right: the existing primary Connect/Disconnect control, visually larger
     than a normal button but with the same text and busy guard;
   - a compact action row inside the deck for **Connect options** and
     **Refresh**. The options popover stays anchored to its trigger.
2. Put the notice/guide slot immediately below the deck. Keep its live region.
3. Add four live tiles in a `repeat(auto-fit, minmax(150px, 1fr))` grid:
   **Download**, **Upload**, **Session**, **Exit IP**. Each tile is a
   `.card--low`; hide a tile when its data is absent. Use real values only:
   rates, totals, uptime and exit IP; never zero-fill a disconnected session.
4. Add a collapsed **Connection details** disclosure at the bottom containing
   the existing canonical rows (location, exit IP, rates, totals, uptime,
   kill switch, autoconnect, token expiry, pass expiry). This preserves every
   value that leaves the tiles.
5. The deck is the only prominent surface. Do not add a second status card or
   a duplicate connect button.

**Data and behavior**

- Consume the existing `status`, `locations`, `rates`, `totals`, `notice` and
  `guide` snapshot fields; emit the existing `connect`, `disconnect`,
  `refresh` and options actions.
- Resolve the deck title from the served country name when possible; fall back
  to the existing location text, then the state word. Handle `REC`/recommended
  without inventing a country.
- Keep the options form exactly as today: saved selection, per-connect
  location, proxy-only, kill switch and the connect button.
- Mark the duplicated deck status word `aria-hidden="true"` if the shell
  header already announces status, so screen readers do not hear it twice.
- Use `<details>`/`<summary>` for connection details; no custom disclosure
  state.

**Copy**

New families (both catalogs): `dashboard.deck.*`, `dashboard.tile.download`,
`dashboard.tile.upload`, `dashboard.tile.session`, `dashboard.tile.exit`,
`dashboard.details.summary`. Reuse existing row labels and state words.
Remove any dashboard key that becomes unreferenced.

**Verification**

- Harness states: loading, not signed in, off, connecting, connected, proxy
  only, error, daemon unreachable.
- At 1080×720 and 900×700: deck stays readable, tiles wrap 4→2, no horizontal
  scroll, options popover stays on-screen, connection details keyboard-toggle.
- Light/Dark/OLED and Persian RTL: dot, separators, IP/server LTR.
- `node --check internal/gui/web/static/js/screens/dashboard.js`,
  `go test ./internal/gui/web`, `git diff --check`.

**Commit:** `feat: redesign the dashboard as a control deck`

### Task 2 — Locations: Sidecar

**Files**

- `internal/gui/web/static/js/screens/locations.js`
- `internal/gui/web/static/css/screens/locations.css`
- `internal/gui/web/static/i18n/en.json`
- `internal/gui/web/static/i18n/fa.json`

**Layout**

1. Page toolbar: an always-visible labelled search field and a compact count
   line (“11 countries · 18 servers”). Remove the separate search toggle and
   its expand state; filtering behavior and the clear/keyboard behavior stay.
2. Main grid: flat server list on the left, 280 px sidecar on the right.
   - list card: header **All locations** plus the current sort (“By country”
     or “By speed”), then one flat list of country/server rows. Remove the
     **Fastest** pinned row and the section heading split.
   - sidecar: **Current selection** (flag, country, server, latency if known,
     selected check), **Fastest** card (lowest fresh RTT, disabled hint until
     Ping all produces one), and **Actions** (Refresh, Ping all, Show/Hide
     locked) with the existing hints.
3. At viewport widths below 1024 px, stack the sidecar above the list; keep the
   search and counts at the top. Do not hide actions.
4. Keep the listbox keyboard model. The Fastest card is an additional button
   outside the list, not a fake row.

**Data and behavior**

- Compute one flat row set and the Fastest candidate from the existing
  countries/servers and latency cache. Selecting a row and selecting Fastest
  keep the same messages.
- Current selection comes from the status server/location; if there is no
  selection, show an honest empty summary and the existing connect behavior.
- Counts are the visible allowed set; locked rows are included only when the
  locked toggle is on. Search filters the list but does not change the count
  line or the sidecar selection.
- Preserve refresh, ping-all progress and disabled guards, locked saving and
  the selected-row check.
- Use `bdi` for servers and latency values in RTL.

**Copy**

New families: `locations.list.title`, `locations.list.sort_country`,
`locations.list.sort_speed`, `locations.counts`, `locations.sidecar.current`,
`locations.sidecar.empty`, `locations.sidecar.fastest`, `locations.actions`,
`locations.actions.hint`. Reuse row, locked and latency strings.

**Verification**

- Loading, empty, error, filtered/no match, ping-in-progress, well-known RTT,
  speed order, selected server, saved selection, locked rows.
- 1080×720: sidecar beside list; 900×700: sidecar stacked above list.
- Keyboard: search, list arrows/Home/End/Enter, sidecar buttons, toggle.
- Persian RTL: flag and metrics order; server addresses LTR.
- `node --check .../locations.js`, i18n test, `git diff --check`.

**Commit:** `feat: redesign locations with a selection sidecar`

### Task 3 — Settings: Accordion and account strip

**Files**

- `internal/gui/web/static/js/screens/settings.js`
- `internal/gui/web/static/css/screens/settings.css`
- `internal/gui/web/static/js/account-section.js`
- `internal/gui/web/static/css/account-section.css`
- `internal/gui/web/static/i18n/en.json`
- `internal/gui/web/static/i18n/fa.json`

**Account strip**

1. In compact Settings mode, change the account section into a raised strip:
   active account identity, label/email, and the existing **Add account** and
   **Sign out** actions.
2. Keep the existing account rows (switch, rename, remove, reauthenticate) in a
   collapsed **Manage accounts** disclosure beneath the strip, with the current
   count. Add-account flows and dialogs open it automatically; dialogs keep
   their focus/return behavior.
3. Signed out: strip says **Not signed in** and shows Add; hide Sign out and
   the manage disclosure. Do not remove any account action.

**Accordion**

1. Add three section headers with a real `<button>` and
   `aria-expanded`/`aria-controls`:
   - **Kumiho app** — open by default, version summary on the header.
   - **Background service** — closed, live summary “Kill switch on ·
     Autoconnect off”.
   - **Region** — closed, live summary “Relay not configured · Locked off”.
2. The app body becomes two columns at wide widths (language/theme/autostart
   left; accent/version right) and one column when narrow. Service rows keep
   their canonical order and one-column readability; Region keeps relay URL,
   token, Test relay and the guide action.
3. Add a small **Now** chip to rows whose change applies immediately. Add the
   metadata to the service row definitions rather than inferring it from copy.
   Keep the overridden marker and Reset behavior.
4. Keep the page-level Refresh control in a compact toolbar above the account
   strip. Do not add the mock header refresh.
5. Preserve every setting control, write, reset and hint. Closed sections stay
   in the DOM hidden, so notices and live summaries still update.

**Copy**

New: `settings.account.manage`, `settings.account.manage_count`,
`settings.section.app`, `settings.section.service`, `settings.section.region`,
`settings.summary.service`, `settings.summary.region`, `settings.chip.now`,
`settings.account.signed_out`. Reuse existing setting labels and hints.

**Verification**

- Harness: signed in/out; add account, browser sign-in, waiting and error
  states; service/region open and closed; overridden row and Reset; immediate
  and next-connect rows; language switch.
- Keyboard: header buttons toggle, focus stays on header, closed content not
  tabbable, account dialogs return focus.
- 1080×720 and 900×700: two-column app body → one column; no clipped controls.
- Persian RTL: section chevrons and account strip order; URL/code fields LTR.
- `node --check` both JS files, i18n test, `git diff --check`.

**Commit:** `feat: rebuild settings as an accordion with an account strip`

### Task 4 — Logs: Triage

**Files**

- `internal/gui/web/static/js/screens/logs.js`
- `internal/gui/web/static/css/screens/logs.css`
- `internal/gui/web/static/i18n/en.json`
- `internal/gui/web/static/i18n/fa.json`

**Layout**

1. Add a raised health strip above the console:
   - title **Live log** and a status word **Following** / **Follow off**;
   - error count, warning count and retained-entry count;
   - **Problems only** shortcut;
   - **Export** action.
2. Keep a compact toolbar with the labelled search field, four level chips
   (**All**, **Info+**, **Warn+**, **Errors**), **Follow**, **Refresh**,
   **Clear** and **Open log folder**. Preserve every current action.
3. Make the console full width inside the page. Keep line tinting, timestamps,
   source labels, wrapping and newest-at-bottom.
4. The health strip counts are computed from the retained client buffer, not
   the log file. Label them as retained entries. Search and the current level
   do not change the health counts.
5. **Problems only** applies the Warn+ filter (the same state as the Warn+
   chip) and keeps the chip state visible. It is a shortcut, not a fifth filter.

**Data and behavior**

- Keep `session.level` as the subscription and display threshold; keep the
  existing snapshot/subscribe re-seed on change and the client-side search.
- Add counts in render from the retained `entries`: errors, warnings and total.
  Add a “Last event” value from the newest timestamp when available.
- Follow behavior stays: new entries scroll to the tail while following; a user
  scroll turns it off.
- Keep the export/clipboard notice and the cleared-ring empty state. Export
  still exports the currently visible filtered lines.
- Use `aria-pressed` on level chips; group them with an accessible label.
  Do not make the health counts a live region that announces every line.

**Copy**

New: `logs.health.live`, `logs.health.following`, `logs.health.follow_off`,
`logs.health.errors`, `logs.health.warnings`, `logs.health.entries`,
`logs.health.retained_note`, `logs.health.last_event`,
`logs.health.problems_only`, `logs.filters_aria`, `logs.level.all`. Reuse
existing search/action/level strings where possible; remove newly unused keys.

**Verification**

- States: loading, empty ring, live entry, search match/no match, each level,
  problems only, follow on/off, exported, cleared, snapshot error.
- Health counts match the retained buffer after clear and after a live entry.
- Keyboard: chips toggle, search, follow, console scroll, export/clear.
- Light/Dark/OLED tint contrast; Persian RTL layout while log lines stay LTR.
- `node --check .../logs.js`, i18n test, `git diff --check`.

**Commit:** `feat: add log health triage to the live console`

### Task 5 — Diagnostics: Attention

**Files**

- `internal/gui/doctor.go`
- `internal/gui/doctor_test.go`
- `internal/gui/web/static/js/screens/diagnostics.js`
- `internal/gui/web/static/css/screens/diagnostics.css`
- `internal/gui/web/static/i18n/en.json`
- `internal/gui/web/static/i18n/fa.json`

**Projection**

1. Add this field to `DoctorView`:

   ```go
   FinishedAt string `json:"finished_at,omitempty"`
   ```

2. Set it from `doctor.Report.Time` in `projectDoctor`. Do not add a duration:
   the report has no duration and the UI must not fake one.
3. Update the projector test to assert the timestamp and its omission when
   absent. Protocol and IPC types are untouched.

**Layout**

1. Add a raised summary strip: title **System check**, last-run timestamp and
   check count, four counts (failed, warning, passed, skipped), and actions
   **Re-run**, **Copy details**, **Open log folder**, **Cleanup**.
2. Convert the service area into a compact horizontal strip with the service
   state, engine/platform facts and Start/Stop. Keep the cleanup confirmation
   dialog and the status notice.
3. Replace the single check card with:
   - a **Needs attention** card containing failed and warning checks in report
     order, each with status word, explanation, detail, remediation/fix;
   - a quieter **Not checked now** subsection for skipped checks, with an
     honest reason but no fix language;
   - a **Passed** card with compact rows (title, detail, OK word).
4. Use a two-column results grid above 1024 px; stack below it. Let the page
   content scroll rather than creating two independent inner scroll areas.
   Keep `#diag-rerun`, `#diag-copy`, `#diag-cleanup`,
   `#diag-cleanup-confirm`, `#diag-service-stop`, `#diag-service-start` IDs so
   the visual harness and existing listeners keep working.
5. Running state: `Checking…` placeholder, count placeholders, Re-run inert.
   Empty state: honest no-checks text. Keep the copy payload unchanged.

**Copy**

New: `diagnostics.summary.title`, `diagnostics.summary.meta`,
`diagnostics.count.failed`, `diagnostics.count.warning`,
`diagnostics.count.passed`, `diagnostics.count.skipped`,
`diagnostics.attention.title`, `diagnostics.attention.hint`,
`diagnostics.skipped.title`, `diagnostics.passed.title`, `diagnostics.no_issues`.
Reuse current status words, explanations and fixes.

**Verification**

- `go test ./internal/gui -run 'TestProjectDoctor|TestDoctor'`.
- Harness: first run, re-run/checking, all pass, fail + warn + skip, service
  stopped/started, cleanup confirm/done, copy.
- Timestamp formats in `en` and `fa`; RTL layout; status words remain.
- Keyboard: page scroll, action buttons, service buttons, dialog focus.
- 1080×720 two columns; 900×700 stacked; no clipped fix text.
- `node --check .../diagnostics.js`, i18n test, `git diff --check`.

**Commit:** `feat: group diagnostics by attention and add last-run metadata`

### Task 6 — Blocked region: Guide stack

**Files**

- `internal/gui/web/static/js/screens/blocked-region.js`
- `internal/gui/web/static/css/screens/blocked-region.css`
- `internal/gui/web/static/i18n/en.json`
- `internal/gui/web/static/i18n/fa.json`

**Layout and states**

1. Reorder the route into:
   - **hero** (current Option 1 + prepared-pass handoff),
   - **network check**,
   - **fallback routes** (Option 2, then Option 3),
   - account-bound pass note.
2. Hero, first:
   - eyebrow **Option 1 · Recommended**;
   - signed in with a live pass: **Your pass is ready**, `mm:ss` countdown,
     primary **Connect**, tonal **Prepare again**, text **Dashboard**;
   - signed in without a pass: **Prepare a pass**, primary **Prepare**,
     **Dashboard**;
   - expired pass: **Pass expired**, **Prepare again**, **Dashboard**;
   - signed out: **Sign in first**, primary **Sign in**, **Dashboard**.
   - Keep the existing busy guard and the prepare/connect actions. Keep a
     collapsed **How Prepare works** disclosure inside the hero carrying the
     old three steps, so the guidance is preserved without a separate card.
3. Network card:
   - summary chip (“4 blocked” / “All reachable”) and a 2-column host grid on
     wide layouts, one column when narrow;
   - every host row keeps its status word; the browser-blocked host also says
     **Browser**;
   - a visible caveat when `accounts.firefox.com` or another browser host is
     blocked: the relay fixes the app, not the browser;
   - **Recheck** on the card; the sign-in action now lives only in the hero.
4. Fallbacks card:
   - **Option 2** starts open with its five steps and note;
   - **Option 3** starts collapsed with the chip **Optional**; expanding reveals
     relay URL, token, Test relay, result and note. No relay control is lost.
5. Footer note: the prepared pass is account-bound and lasts ten minutes.
   Keep the countdown timer and the `region__host(s)` classes for capture
   compatibility; add a `data-state="ready"` (or equivalent) marker on the hero
   so captures wait for pass readiness instead of first paint.

**Data and behavior**

- Consume the existing `region_check`, `pass`/`status`, `settings`, relay test
  and auth state. Emit the existing `prepare`, `connect`, `region_check`,
  `settings_set` and `relay_test` commands.
- Do not show a fake pass or a fake host result while checking. Keep the
  existing error/notice lines.
- Use native `<details>`/`<summary>` for Option 3 and How Prepare works; use a
  button with `aria-expanded` for Option 2 if its open default and state need
  to be explicit.
- Keep the route's rail behavior (no active rail item) and Dashboard action.

**Copy**

New: `region.hero.eyebrow`, `region.hero.ready_title`,
`region.hero.no_pass_title`, `region.hero.expired_title`,
`region.hero.signed_out_title`, `region.hero.ready_body`,
`region.hero.no_pass_body`, `region.hero.how`, `region.pass.valid`,
`region.network.summary_blocked`, `region.network.summary_clear`,
`region.network.browser_caveat`, `region.fallback.title`,
`region.fallback.option2_meta`, `region.fallback.option3_meta`,
`region.footer.pass_note`. Reuse host/status/step/relay strings where possible.

**Verification**

- Harness/guide states: signed out, no pass, preparing, ready pass (9:42),
  expired pass, connected, all hosts clear, 4 blocked with browser caveat,
  relay not configured, relay test success/failure, relay token set.
- The prepare action reaches the ready hero; Connect uses the pass; Dashboard
  leaves the route; Recheck keeps host evidence; Option 3 expands and saves.
- 1080×720 and 900×700: hero first, host grid 2→1, no clipped relay form.
- Persian RTL; host names and URLs LTR; countdown digits localize.
- `node --check .../blocked-region.js`, i18n test, `git diff --check`.

**Commit:** `feat: rebuild the blocked-region guide as an action stack`

## Android parity tasks

Android keeps the same information hierarchy, not the same pixels. Phone uses
48 dp targets, existing `Dimens` and `ContentMaxWidth`; TV uses its ten-foot
type/focus rules.

### Task 7 — Android shared card levels and status primitives

**Files**

- `android/app/src/main/java/dev/benyamin/kumiho/ui/components/Cards.kt`
- `android/app/src/main/java/dev/benyamin/kumiho/ui/components/` (only new
  shared primitives actually used by two screens)
- `android/app/src/main/res/values/strings.xml`
- `android/app/src/main/res/values-fa/strings.xml`

**Changes**

1. Extend `KumihoCard` with an optional emphasis/level:
   `Base` (existing `surfaceContainer`, default), `Raised`
   (`surfaceContainerHigh`) and `Low` (`surfaceContainerLow` or the current
   low role). Keep all existing call sites source-compatible.
2. Use raised cards for the page-level deck, health/summary/hero cards; use low
   cards for nested tiles and compact rows. Keep 12 dp radius and a 1 dp
   `outlineVariant` border.
3. Add a small status-word/dot composition only if it removes duplication
   across Dashboard, Logs and Diagnostics. It must render the word, not rely on
   colour.
4. Add only the string resources required by the tasks below; keep the Persian
   catalog in the same order and with the same placeholders.

**Verification**

- `./gradlew :app:compileDebugKotlin` (via `make android-test` context) and
  existing component tests.
- Light/Dark/OLED palette snapshot tests continue to pass.

**Commit:** `feat(android): add raised and low card levels`

### Task 8 — Android Dashboard: deck and four tiles

**Files**

- `ui/dashboard/DashboardScreen.kt`, `PowerHero.kt`, `SummaryCards.kt`,
  `DashboardState.kt`, `DashboardFormat.kt`
- `ui/tv/dashboard/TvDashboardCards.kt` (visual level only)
- Android strings and tests.

**Changes**

1. Make the hero a raised connection deck: state word + location on the left,
   power control on the right, with options and the real facts. Remove the
   centered-only composition; the phone layout is a wide row, not a large
   circle with text below.
2. Remove the separate Location card; keep `DashboardTags.CARD_LOCATION` on the
   hero's location block when a location name exists (so loading shows none,
   disconnected with locations shows Recommended, connected shows the server).
   Keep the existing connect-options action.
3. Replace the three summary cards with four live tiles in a 2×2 grid on
   phones and wider grids on tablets:
   **Download**, **Upload**, **Session**, **Exit IP**. Add tags
   `CARD_DOWNLOAD` and `CARD_UPLOAD`; keep `CARD_SESSION` and `CARD_EXIT`.
   Hide tiles without real data.
4. Keep the collapsible details panel and its VPN-settings action. Move any
   values that left the cards into details; no engine call changes.
5. Update `DashboardScreenTest` and `DashboardScreenshotsTest` for the deck,
   split traffic text, tags and loading/disconnected behavior. TV uses its own
   cards and needs only the raised/low visual alignment.

**Verification**

- Compose tests for connected, disconnected, loading, proxy-only, connecting
  and error; screenshot captures for connected/disconnected Light/Dark.
- RTL: hero row order, power control, IP/server LTR.
- No card reports a fake zero; details remain reachable.

**Commit:** `feat(android): turn the dashboard into a control deck`

### Task 9 — Android Locations: stacked sidecar

**Files**

- `ui/locations/LocationsScreen.kt`, `LocationTree.kt` (UI-only),
  `ui/tv/locations/TvLocationsScreen.kt` (visual only), tests.

**Changes**

1. Keep the existing toolbar/search behavior on phones. Add a count/sort line
   under it (“11 countries · 18 servers”, “By country/By speed”).
2. Build a summary block from the existing `SelectionSummary` plus the pinned
   `FastestRow`:
   - phone: selection, Fastest, then the flat list;
   - wide content (`BoxWithConstraints >= 720.dp`): selection/Fastest in a
     280 dp side column beside the list.
   Remove `FastestRow` from the `LazyColumn`; keep its tag and action.
3. Keep the flat server list, locked footer, ping progress, refresh and
   selection check. Search filters without changing the count line.
4. Keep `SEARCH_TOGGLE` behavior on phone (compact toolbar); do not force an
   always-open field. On wide layout the field may stay visible. Do not remove
   any tag used by existing tests without updating them.
5. TV keeps its existing selection/list composition; apply the raised/low card
   levels and status words only.

**Verification**

- `LocationsScreenTest` for summary, Fastest, list, ping, locked, search,
  loading/empty/error. Add a wide-layout test if the harness supports width
  configuration; otherwise assert the phone stack and preserve tags.
- Phone screenshots refresh; TV smoke remains green.

**Commit:** `feat(android): adapt the locations sidecar for phone and wide layouts`

### Task 10 — Android Settings: collapsed groups with live summaries

**Files**

- `ui/settings/SettingsScreen.kt`, `SettingsState.kt`, `SettingsCatalog.kt`
  (summary metadata only), tests.
- Android strings.

**Changes**

1. Generalize the existing Advanced collapsible header into a reusable
   `SettingsGroupHeader` with title, optional icon, a one-line live summary,
   chevron and `role=Button`. Replace the single `advancedExpanded` state with
   `expandedGroups: Set<SettingsGroup>` and `onToggleGroup(group)`; default to
   `{APP, ANDROID_VPN}`. Keep the `ADVANCED_TOGGLE` value for the Advanced
   header and add `SettingsTags.groupToggle(group)` / `groupSummary(group)` for
   the new headers.
2. Default state: account card visible, **Kumiho app** open, **Android VPN**
   open, **Connection**, **Region** and **Advanced** closed. Keep account rows
   directly visible (D15), with a compact active-account header.
3. Summaries:
   - Connection: “Kill switch on · Autoconnect off”;
   - Region: “Relay not configured · Locked off”;
   - Advanced: existing count/advanced hint;
   - App: app version/update state where already available.
4. Closed groups keep their controls out of the composition or hidden
   consistently with the existing Advanced implementation. Preserve every
   setting row, relay action/test, guide action, reset and write.
5. Update `SettingsScreenTest`: every engine key is still reachable exactly
   once, but tests expand the owning group first. Add a default-state test and
   a summary test. Update screenshots.

**Verification**

- JVM Compose tests: default groups, expansion, every engine key, relay test,
  account actions, language/theme.
- Persian RTL and OLED; 48 dp headers; summaries ellipsize rather than clip.
- Screenshot tests refresh.

**Commit:** `feat(android): collapse settings into summarized groups`

### Task 11 — Android Logs: health strip and Problems shortcut

**Files**

- `ui/logs/LogsViewModel.kt`, `LogsScreen.kt`, tests.
- Android strings.

**Changes**

1. Add `LogsHealth` (errors, warnings, retained entries and latest timestamp)
   to `LogsUiState`, computed in the ViewModel from the raw snapshot + streamed
   entries after suppressions, not from the filtered `entries`.
2. Add a raised health strip above the search/controls: **Live log**, follow
   word, error/warning/entry counts, **Problems only** and **Share**. Keep the
   existing search, level chips, follow, clear and share actions; do not
   duplicate them.
3. **Problems only** calls the existing `onLevelSelected(WARN)`; it is a
   shortcut, not a new filter state. Counts describe the retained buffer.
4. Add tags: `HEALTH`, `HEALTH_ERRORS`, `HEALTH_WARNINGS`, `HEALTH_ENTRIES`,
   `PROBLEMS_ONLY`, `FOLLOW_STATE`.
5. Update `LogsScreenTest` and `LogsViewModelTest` for counts after snapshot,
   live entry and clear; keep existing filter and copy/share tests.
6. TV logs route uses the same health strip with TV spacing; no new route.

**Verification**

- JVM tests for health counts; Compose test for strip, Problems only, follow.
- No extra live-region announcement for every line.
- Phone/TV screenshots refresh.

**Commit:** `feat(android): add log health triage`

### Task 12 — Android Diagnostics: attention grouping

**Files**

- `ui/diagnostics/DiagnosticsScreen.kt`, `DiagnosticsViewModel.kt` (derived
  groups only), tests.
- Android strings.

**Changes**

1. Replace the report header with a raised summary strip: last run
   (`report.time`, already available), check count, failed/warning/passed/
   skipped counts, and **Re-run** / **Copy details**. Keep Reset visible in an
   action row; keep the reset dialog.
2. Turn the service card into a compact strip preserving service facts,
   permissions/shortcuts, and Start/Stop; keep the split card and “This
   device” shortcuts in an Android-specific section after the report groups.
3. Group checks:
   - **Needs attention**: Fail then Warn, each with explanation, detail and
     remediation;
   - **Not checked now**: Skip rows with reasons, no fix language;
   - **Passed**: compact rows with the status word and detail.
   Keep `DiagnosticsTags.check(name)` on each row, `CHECKS`, `SERVICE_CARD`,
   `SPLIT_CARD`, `RERUN`, `COPY_ALL`, `RESET` tags and their actions.
4. Update `DiagnosticsScreenTest` and `DiagnosticsScreenshotsTest` for grouping,
   counts, timestamp and the preserved actions. TV diagnostics applies the same
   section structure in its own list.

**Verification**

- Compose tests: all pass; fail/warn/skip; service bound/unbound; reset dialog;
  copy and rerun callbacks.
- RTL/time formatting; status words; phone/TV screenshots refresh.

**Commit:** `feat(android): group diagnostics by attention`

### Task 13 — Android guide: shared stack and testable content

**Files**

- `ui/guide/BlockedRegionGuide.kt` (split stateful route from stateless content)
- new `ui/guide/BlockedRegionGuideTest.kt` or the matching instrumented test
- Android strings.

**Changes**

1. Extract a stateless `BlockedRegionGuideContent` (or equivalent) that takes
   auth/pass/check/settings/busy/notice and callbacks, so the screen can be
   tested without a live engine. Keep the existing stateful overlay wrapper.
2. Reorder the content to hero, network check, fallbacks, footer:
   - hero merges the old Option 1 and pass card, with signed-out/no-pass/
     expired/ready states, countdown, Connect, Prepare again and Dashboard
     (Dashboard closes the overlay);
   - network card has the summary, all six hosts, browser caveat and Recheck;
   - Option 2 starts expanded, Option 3 starts collapsed with its relay form;
   - pass note (“account-bound, ten minutes”) at the end.
3. Keep the existing prepare/connect/recheck/relay actions and auth guard.
   Keep the timer and `guide_*` tags; add tags for hero, pass/countdown, network
   hosts, browser caveat, fallback toggles, dashboard and footer.
4. Extract strings for all new copy in both catalogs. The shared overlay is
   used by phone and TV; ensure 48 dp controls, scroll, back handling and TV
   focus traversal still work without a phone-only assumption.
5. Update the README screenshot route if its prepared state selector changes.

**Verification**

- Instrumented guide test: no pass, ready pass, expired, signed out, browser
  blocked, Option 3 collapse/expand, Dashboard, Connect, Prepare.
- Phone and TV guide smoke; RTL; countdown formatting.
- No engine call added or removed.

**Commit:** `feat(android): rebuild the blocked-region guide stack`

### Task 14 — Android TV visual alignment

**Files**

- `ui/tv/dashboard/TvDashboardScreen.kt`, `TvDashboardCards.kt`
- `ui/tv/locations/TvLocationsScreen.kt`
- `ui/tv/settings/TvSettingsScreen.kt` (or the phone Settings reuse point)
- `ui/tv/logs/*`, `ui/tv/diagnostics/*`
- TV tests and screenshot tests.

**Changes**

1. Dashboard: keep the wide two-panel ten-foot layout; apply raised deck/card
   levels and the same status words and four live values where the TV data
   model already provides them. Do not copy the phone 2×2 grid.
2. Locations: keep the TV selection/list layout; use flat list rows, Fastest as
   a summary card, and the existing focus ring as the only inner outline.
3. Settings: use the same group headers/summaries, but keep every group
   expanded by default on TV to avoid unnecessary focus round-trips. Keep
   account management reachable.
4. Logs/Diagnostics: use the same health/summary strips and attention grouping
   with TV spacing and focus behavior. Keep TV-specific permissions/shortcuts.
5. Update TV tests that assert focus order or card tags. Do not change TV
   navigation or the channel publisher.

**Verification**

- TV compose tests and `android-tv` connected suite (user/CI).
- D-pad focus traversal, overscan-safe frame, 48 dp+ focus surfaces.
- TV screenshots refresh only for changed screens.

**Commit:** `feat(android-tv): align screens with the new visual hierarchy`

## Capture, screenshots and documentation (Task 15)

### Windows visual harness

**Files**

- `scripts/visual/capture.mjs`
- `scripts/visual/README.md` (only if states/selectors change)

Update every selector that the redesign intentionally changes:

- **Settings:** `settings-region` must click the Region header and wait for
  its body before scrolling/capturing. Replace the obsolete `settings-bottom`
  scroll states with an expanded **Background service** state (or remove them
  if no longer useful). Keep the output state name `settings-region` so
  `scripts/screenshots/capture.sh` keeps its `dark-settings-region.png` path.
- **Guide:** keep the state name `prepared` and the host wait; wait for the
  hero's pass-ready marker (for example `.region__handoff[data-state="ready"]`)
  instead of first paint.
- **Logs:** replace `#logs-level` clicks with the new filter-chip selector and
  keep the `level-debug`/OLED state names where they still make sense.
- **Diagnostics:** keep the `#diag-*` IDs and `.diag__check` selector; add a
  capture for the attention/passed split and one for the service stopped state.
- **Locations/Dashboard:** keep the existing state names and add only a
  sidecar/deck-specific state if a review gap remains.

Run the harness on build-web, review every screen × theme and the new states,
then refresh the committed README desktop images without changing their
filenames.

### Android screenshots

- Re-run the phone screenshot classes for Dashboard, Locations and Settings and
  copy the updated images into `screenshots/android-phone/`.
- Re-run the TV screenshot/test classes for changed TV screens and update
  `screenshots/android-tv/`.
- Keep the existing filenames used by `README.md`, `README.fa.md` and docs.
  Do not commit emulator-only images that are not referenced.
- The Android runs are user/CI actions per D18; do not launch Gradle or the
  emulator from this T3 thread.

### Documentation

- `docs/gui.md`: rewrite the Dashboard, Locations, Settings, Logs, Diagnostics
  and Blocked region sections to the new anatomy and actions. Keep the
  command/account behavior accurate.
- `docs/android.md`: update Dashboard, Locations, Settings, Logs, Diagnostics
  and Blocked region anatomy; note the adaptive locations summary and the
  retained-buffer meaning of log counts.
- `docs/android-tv.md`: update changed TV surfaces only; keep ten-foot rules.
- `docs/android-testing.md`: add/adjust the guide test and the screenshot test
  list if names change.
- Do not rewrite `docs/gui-feature-inventory.md` as current authority; it is a
  historical pre-reset inventory.

**Verification**

- `git diff --check`; catalog tests; no stale selectors referenced by
  `capture.mjs` or `capture.sh` (`grep` each old selector).
- README image links resolve to the refreshed files.
- Docs mention no removed action and no invented state.

**Commit:** `docs: update GUI and Android docs for the redesign` plus a separate
`test: update visual capture states for the redesign` commit for the harness.

## Verification gates

### Windows gate

Run, in order, after each Windows task and once at the end:

```sh
node --check internal/gui/web/static/js/screens/dashboard.js
node --check internal/gui/web/static/js/screens/locations.js
node --check internal/gui/web/static/js/screens/settings.js
node --check internal/gui/web/static/js/screens/logs.js
node --check internal/gui/web/static/js/screens/diagnostics.js
node --check internal/gui/web/static/js/screens/blocked-region.js
node --check internal/gui/web/static/js/account-section.js
go test ./internal/gui/...
make lint
make test
go test -race -count=1 ./...
make build
GOOS=windows GOARCH=amd64 go vet ./...
GOOS=windows GOARCH=amd64 go build ./...
GOOS=android GOARCH=arm64 go build ./...
```

The full repository gate from `AGENTS.md` is the final authority; do not claim
green from a partial run.

### Android gate

Run `make android-test` and the connected phone/TV suites through the project
CI or the user's terminal, per D18. The plan is not done until those results
are recorded; do not launch Gradle or the emulator from a T3 thread.

### Manual visual matrix

- Windows at 1080×720 and 900×700.
- Light, Dark and OLED; default blue and at least one other accent.
- English and Persian RTL.
- Keyboard-only: every action reachable; focus visible; disclosures operable;
  no hidden content tabbable.
- 200% zoom spot check on Dashboard, Settings and Diagnostics; no horizontal
  scroll or clipped controls.
- Android phone portrait/landscape and TV overscan; D-pad focus order.
- Status always understandable with colour removed (words remain).

### Definition of done

1. All six Windows directions match their approved hierarchy and preserve
   every existing action.
2. Android phone and TV express the same hierarchy with the documented
   adaptations; no engine, VPN, update or account behavior changed.
3. `en`/`fa` catalogs are key/placeholder-identical; RTL and all themes pass.
4. The visual harness has no stale selectors and the README screenshots are
   refreshed.
5. Windows full gate, Android app gate and phone/TV connected suites pass.
6. Docs describe the shipped UI, not the old one.

## Risks and rollback

| Risk | Mitigation | Rollback |
| --- | --- | --- |
| The 900 px minimum window makes the locations sidecar and diagnostics grid cramped. | Stack below 1024 px; test at 900×700; keep controls at 40 px. | Revert the page CSS task; the previous single-column rules remain in git. |
| The account strip hides management behind a disclosure. | Keep Add/Sign out visible; auto-open manage for add flows; test keyboard/focus. | Keep the strip but render the account list open; only CSS/JS in the settings commit. |
| Logs health counts are mistaken for whole-file totals. | Label retained entries and keep export as the full visible stream only. | Remove the strip; the level/filter code is unchanged. |
| Diagnostics loses the old inner scroll/keyboard behavior. | Let the page scroll; test keyboard and 200% zoom. | Restore the single list card without changing the projection. |
| Guide hero no longer shows the old Option 1 card. | Keep the steps in a collapsed “How Prepare works” disclosure. | Restore the old card below the hero; no command changes. |
| `finished_at` or Android health fields surprise downstream code. | They are additive, omitted when empty, and covered by tests. | Drop the field/health strip; protocol v1 is untouched. |
| Capture script fires before the guide pass exists. | Wait on the hero’s ready marker; test the state explicitly. | Keep the old handoff wait and state name. |
| Android screenshot refresh is run from T3 and disrupts service. | D18: user/CI only. | Do not start it; leave screenshots for the agreed run. |

## Commit sequence

Use one commit per logical task; every commit must leave its gate green.

1. `style: add shared raised-card and wide-content primitives`
2. `feat: redesign the dashboard as a control deck`
3. `feat: redesign locations with a selection sidecar`
4. `feat: rebuild settings as an accordion with an account strip`
5. `feat: add log health triage to the live console`
6. `feat: group diagnostics by attention and add last-run metadata`
7. `feat: rebuild the blocked-region guide as an action stack`
8. `feat(android): add raised and low card levels`
9. `feat(android): turn the dashboard into a control deck`
10. `feat(android): adapt the locations sidecar for phone and wide layouts`
11. `feat(android): collapse settings into summarized groups`
12. `feat(android): add log health triage`
13. `feat(android): group diagnostics by attention`
14. `feat(android): rebuild the blocked-region guide stack`
15. `feat(android-tv): align screens with the new visual hierarchy`
16. `test: update visual capture states for the redesign`
17. `docs: update GUI and Android docs for the redesign`

Do not push, tag or open a PR unless asked.

## Open questions

None. The only assumptions to confirm before implementation are D8 (no shell
header refresh), D9 (timestamp but no duration), D10 (retained-buffer counts and
Problems-only shortcut), D11/D15 (account management disclosures), D14 (wide
Windows layout and adaptive Android sidecar), D16 (TV groups expanded) and D17
(screenshot/doc refresh).
