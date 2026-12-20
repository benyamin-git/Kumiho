# Kumiho phone redesign — round 2 brief (2026-12-20)

**Status:** exploratory mockups only. No app code changes. Stop for approval.
**User feedback that drives this pass:** round 1 was mostly rejected. The
homepage concept was the only one close; the user explicitly said:

- **Keep the current app's shell, type sizes/fonts, More sheet and bottom bar.**
  Round 1's 3-tab bottom bar (Home/Locations/Settings) and the 48px top bar are
  out. Restore the current app's 64px top bar, 80px bottom bar
  (Home / Locations / More) and the More sheet (Settings / Logs / Diagnostics).
- **Keep the current app's typography and sizes.** Round-1 mockups used
  shrunken 12–14px body text, too much uppercase tracking, and a tiny top bar;
  the user said the current version's text/font size is good. Use the exact
  `Type.kt` scale in `base.css` (`.ty-*`). Do not shrink body copy.
- **Make the quiet field / glass backdrop visible.** Use the real device field
  geometry from `base.css` (fixed in this round), include the field layers on
  every screen, leave breathing room around cards and avoid opaque full-width
  wrappers/cards that cover the field.
- **Use ClyTrade as the visual example the user likes.** Open and study it
  before building (paths below): calm instrument panels, clear hierarchy,
  readable 16px rows, 12px uppercase micro-labels only on eyebrows/card heads,
  compact toolbar rows with 48px controls, segmented pills, quiet fields
  visible behind glass cards, one accent per screen.
- **Per-page guidance is below.** Follow it literally where stated; do not
  reintroduce features the user asked to delete.

## Reference sources — read these before building

### ClyTrade (the look the user cites)
Checkout: `/home/benyamin/dev/clytrade`

Screenshots (open them with `read`):
- `/home/benyamin/dev/clytrade/screenshots/mobile/journal-overview-light.png`
- `/home/benyamin/dev/clytrade/screenshots/mobile/journal-overview-dark.png`
- `/home/benyamin/dev/clytrade/screenshots/mobile/journal-overview-oled.png`
- `/home/benyamin/dev/clytrade/screenshots/desktop/journal-stats-light.png`
- `/home/benyamin/dev/clytrade/screenshots/desktop/journal-stats-dark.png`
- `/home/benyamin/dev/clytrade/screenshots/desktop/journal-stats-oled.png`

Source patterns:
- `src/styles/global.css` (the frozen `.glass-*` rules + `.type-*`)
- `src/app/shell/AppBackdrop.tsx`, `AppShell.tsx`, `TopBar.tsx`
- `src/ui/components/Card.tsx` (optional uppercase 12px card title in a 48px
  header with divider; glass panel / glass-sub cards)
- `src/ui/components/Chip.tsx`, `Button.tsx`, `SelectField.tsx`,
  `SegmentedControl.tsx`, `ToggleField.tsx`, `Field.tsx`, `Sheet.tsx`
- `src/features/settings/components/AppearanceSettings.tsx` (the theme cards,
  accent grid and font cards the user wants kept for Appearance)
- `src/features/settings/pages/ThemesPage.tsx`,
  `pages/PreferencesPage.tsx`, `components/PreferencesSettingsCards.tsx`

What to take from ClyTrade: generous 16px gutters, clear hierarchy, readable
16px primary rows + 14px secondary + 12px hints, restrained use of uppercase
`.type-label` only for eyebrows / small panel headers, 48px controls, grouped
stats inside one panel, segmented bars with solid-primary active segments,
visible quiet-field glow around/under cards, 12px radius cards with hairline
borders and no heavy shadows. Do **not** copy its navigation, product content,
or a second palette.

### Kumiho current app (keep its shell, type and liked screens)
- `/home/benyamin/dev/kumiho/screenshots/android-phone/dashboard-{light,dark,oled}.png`
- `/home/benyamin/dev/kumiho/screenshots/android-phone/locations.png`
- `/home/benyamin/dev/kumiho/screenshots/android-phone/settings.png`
- `android/app/src/main/java/dev/benyamin/kumiho/ui/theme/Type.kt`,
  `Dimens.kt`, `Glass.kt`, `KumihoTheme.kt`
- `.../ui/shell/AppShell.kt`, `TopBar.kt`, `MoreSheet.kt`, `Destination.kt`
- `.../ui/dashboard/LedgerHome.kt`, `DashboardScreen.kt`, `ConnectOptionsSheet.kt`
- `.../ui/locations/LocationsScreen.kt`, `LocationTree.kt`, `CountryFlags.kt`
- `.../ui/logs/LogsScreen.kt`, `LogsHealthStrip.kt`
- `.../ui/diagnostics/DiagnosticsScreen.kt`
- `.../ui/settings/SettingsScreen.kt`, `SettingsGroups.kt`,
  `AppearanceSettings.kt`, `SettingEditors.kt`, `SplitTunnelScreen.kt`
- `.../ui/setup/*`, `.../ui/update/UpdatePrompt.kt`
- Strings: `android/app/src/main/res/values/strings.xml` and
  `values-fa/strings.xml` (use real Kumiho labels where practical; demo data is
  allowed for values/hostnames).

The current app screenshots are 411dp-class phone frames (1080×2400 captured
at ~2.63×). Mockups are 411×891 CSS px; keep all sizes in dp-equivalent px, not
shrunk.

## Hard constraints

1. **Glass materials are frozen.** `base.css` already carries the exact 22
   tokens, sheens, lifts, 9px blur tier, radii and quiet-field pool/vignette/grain.
   Do not edit `base.css`, do not invent fills/shadows/blurs, do not add
   backdrop-filter outside `.glass-panel`, `.glass-chrome`, `.glass-sheet`,
   `.glass-menu`. One blur tier only. Sub-panels, rows, fields, tracks, chips
   and tonal buttons use `.glass-sub` / `.glass-tint` / `.glass-track` /
   `.glass-field` / `.control-border` — never blur them. Solid exceptions stay
   solid: switches, theme preview tiles, accent feature panels
   (`.accent-panel`), log console rows (rung-1 surface), filled primary buttons
   and selected solid fills.
2. **Quiet field visible.** Every `.screen` starts with the field layers:
   ```html
   <div class="field" aria-hidden="true">
     <div class="field-pool"></div><div class="field-vignette"></div><div class="field-noise"></div>
   </div>
   ```
   Use the `base.css` field as-is (now matched to the 891px phone frame). Do not
   paint an opaque page background over it. Let 30%+ of the field show around
   and between surfaces; prefer `.glass-panel` / `.glass-sub` (translucent) over
   opaque blocks. Dark/OLED fields are subtler by recipe, so keep larger open
   gaps there; light shows the blue pool clearly.
3. **Typography = current app, no shrinking.** Use `.ty-*` classes from
   `base.css`; do not add arbitrary font sizes below 12px. Mapping:
   - page title/topbar: `ty-title-lg` 20/26 600; subpage back arrow + title.
   - section/group headings: `ty-title-md` 16/24 600 (current app GroupHeader
     style; icon + title + summary + chevron). Not uppercase.
   - primary row/body: `ty-body-lg` 16/24; secondary values: `ty-body` 14/20;
     hints/captions: `ty-body-sm` 12/16; buttons: `ty-label-lg` 14/20 600.
   - hero state/heading value: `ty-headline` 24/30 700; big numbers
     `ty-display` 32/38 or `ty-numeric` 32/32 tabular; card/sheet titles 16–20.
   - uppercase + `.14em` tracking only via `ty-eyebrow` / `.section-label` for
     tiny eyebrows like `THEMES` or compact panel heads; do not uppercase normal
     headings, rows, buttons or Persian text. Never track/uppercase Persian.
   - JetBrains Mono for Latin/UI, Vazirmatn `.fa` for Persian; weights
     400/500/600/700 only; numerals tabular.
4. **Shell = current app (do not redesign).**
   - Top chrome: 28px status bar + 64px `.topbar` inside `.chrome-stack` >
     `.glass-chrome`; title `ty-title-lg`, aligned to 16px gutter. Main tabs and
     Settings show just the title. More-route subpages (Logs, Diagnostics) show
     back `.icon-btn.topbar-back` + title; optional right icon actions allowed
     for contextual copy/run/more (48px targets) if needed.
   - Bottom bar: 80px `.bottom-chrome` > `.glass-chrome.chrome-lift` >
     `.navbar` with 3 `.nav-item` buttons **Home / Locations / More**. Active
     item gets a 64×32 `.nav-indicator` pill (`secondary-container` fill,
     `on-secondary-container` icon) and `aria-current="page"`. On Logs,
     Diagnostics and Settings, **More stays the active item** (current app
     behaviour); Main tabs highlight their own item. No Settings tab, no
     Home/Locations/Settings three-tab bar.
   - More sheet: current `MoreSheet` look — scrim + glass sheet with handle,
     header "More" (section header labelLarge muted) and rows Settings, Logs,
     Diagnostics (icon + bodyLarge title, 56px rows). Keep it looking like the
     current app; one screen in area A documents it.
   - On Settings subpages (Split tunneling) the top bar shows back + page title
     and bottom bar keeps More active; no double header.
5. **Touch targets and semantics.** ≥48px touch targets (visual controls can be
   smaller with hit area); real `<button>`, `<h1>`, `<nav>`, `aria-label` on
   icon-only buttons, `aria-current`, `aria-pressed`, `aria-expanded`,
   `aria-checked`; decorative SVG `aria-hidden="true"`; statuses pair color with
   icon/word; selected states never color-only (check icon or solid primary +
   check). Focus rings visible (base.css provides outline on focus-visible).
6. **No raw hex in UI CSS/markup** outside flag artwork and theme preview
   miniature geometry (and even previews should use theme tokens, e.g.
   `var(--surface-2)` with theme-specific overrides if needed; no new colors).
   No gradients except the approved quiet field, glass sheens and primary-filled
   controls. No emoji flags — draw simple inline SVG flags 24×18 with 3px
   radius + hairline, or place flags inside `.loc-flag` style wrappers. No
   stock illustrations/mascots, no marketing heroes, one accent per screen, no
   drop shadows beyond glass lift, no physical left/right where logical
   properties are needed (RTL screen mirrors).
7. **Mockup mechanics.** Use plain HTML/CSS, no frameworks, no JS (static
   states only; a menu open state is static markup). Each area writes ONE file
   `parts/<area>.html` (`home`, `locations`, `logs-diagnostics`, `settings`)
   with:
   - `<link rel="stylesheet" href="../base.css">`
   - one scoped `<style>` block; **every CSS class and every SVG symbol/filter
     id prefixed with the area prefix** (`home-`, `loc-`/`guide-`, `log-`/`diag-`,
     `set-`/`split-`/`setup-`/`upd-`/`more-`) so parts cannot collide when
     assembled. Do not redefine base classes; you may add scoped classes.
   - `<body>` containing only `<section class="screen frame-android theme-... accent-blue" data-screen="NN-name">` blocks (plus optional hidden SVG `<defs>` sprite at top of body with prefixed ids).
   - Include one visually hidden Persian probe `<span class="sr-only fa" lang="fa" aria-hidden="true">تنظیمات</span>` in the body so `shot.mjs` loads and checks Vazirmatn even in areas with no visible Persian.
   - Every screen is 411×891; include `.field`, header `.chrome-stack`, `.app`
     with `.page`, bottom `.bottom-chrome` where the screen is a main tab or a
     More route/Settings; overlays after `.app`.
   - Run screenshots for your part from
     `/home/benyamin/dev/kumiho/docs/mockups/phone-redesign`:
     `node shot.mjs parts/<area>.html shots-<area>`
     then **read and inspect every screenshot** (fonts `JetBrains Mono` and
     `Vazirmatn` must report ok), fix clipping/overflow/wrapped tokens, and
     report the screen list plus any deliberate departures in your final note.
     Remove your temporary `shots-<area>/` folder at the end only if the lead
     asks; otherwise leave it for review (lead assembles final `shots/`).
8. **Demo data** (consistent across all areas; new fake values are fine if
   consistent): account Home `user@example.com` method Browser; exit IP
   `203.0.113.7`; DNS `10.8.0.2`; server `edge.example.net:443`; rates 3.4
   MiB/s down / 1.2 MiB/s up; session ↑12.3 MiB / ↓45.6 MiB; uptime 01:08:14;
   app version v1.7.2; update v1.8.0; locations: New York (US)
   `edge.example.net:443` 42 ms, San Francisco (US) `west.example.net:443`
   71 ms, Berlin (DE) `ber.example.net:443` 96 ms, London (GB)
   `lon1.example.net:443` 83 ms, Amsterdam (NL) `ams.example.net:443` 38 ms,
   Tokyo (JP) `tyo.example.net:443` 164 ms; Recommended card: star icon + title
   **Recommended** only (never "Recommended · Recomended City"), detail
   `auto.example.net:443 · connect`, latency `—` or `89 ms`; locked example
   Paris/Vienna if needed. Logs demo entries mix INFO/WARN/ERROR on tags like
   `tunnel`, `exitcheck`, `fastly`, `dns`, `watchdog`, `settings`; long lines
   must wrap cleanly inside rows, never overflow.

---

## Per-area briefs

### Area A — Shell + Home + More sheet + Persian Home (`home-`, screens 01–09)

Screens:
- `01-home-connected-light`, `02-home-connected-dark`, `03-home-connected-oled`
- `04-home-off-light`, `05-home-off-dark`, `06-home-off-oled`
- `07-more-sheet-dark`
- `08-home-fa-light`
- `09-more-sheet-light`

**Home (user liked the round-1 concept, keep it but fix the listed issues):**
- One accent feature panel `.accent-panel` as the connection hero. Header:
  status dot + status word (`Connected` / `Not connected`) with larger current
  type (e.g. hero status `ty-headline`/`ty-title-lg` primary; don't shrink to
  micro). **Remove every "Change location" / location-picker control** from
  Home (both the hero action and any quick-pick list that changes location);
  Locations is one tap away in the bottom bar. Do not include the old Connect
  options sheet.
- Show the **selected server's flag** prominently with city + country in the
  hero (flag 24×18 or slightly larger, rounded/hairline; city title 24/30 700
  or 20/26 600, country 14/20 muted). In off state, show the chosen/last
  location with its flag if a location is chosen (or a clear "No location"
  state honestly); avoid a dead screen.
- Keep live uptime (`01:08:14` tabular) and status in hero. **Do not put the
  connect/disconnect control high in the hero.** Put the single primary power
  action in a **pinned bottom action bar** (`.action-bar`, above the bottom
  nav, thumb-reachable): one full-width 56px `.btn.btn-filled` labelled
  `Disconnect` (connected) or `Connect` (off), optionally with power icon.
  Only one power control; no duplicate hero button, no Change location button,
  no second action beside it (full width).
- Keep the live traffic `glass-panel` (Down / Up big values 32/32 + units,
  sparkline optional or removed if cleaner, session totals row) and the
  compact Connection `glass-sub` (Server row + Exit IP / DNS / IPv6 tiles).
  These were liked in round 1; update spacing/type to v2 scale so text is
  readable and panels don't dominate the whole field. For off state show
  neutral placeholders (`—`) and a quiet status/next-step line rather than a
  dead void; don't turn it into a picker.
- Quiet footer status line (Kill switch armed · Watchdog active) optional.
- Keep enough field visible around the cards and at the bottom edges.
- Connected hero/traffic/details/action must fit 411×891 with the 92px chrome,
  80px bottom nav, 56px action bar and no clipped content.

**More sheet (`07` Dark, `09` Light):** reproduce the current app More sheet
unchanged in spirit: dim/50% scrim over the app (e.g., Home/Locations dimmed
behind), bottom glass sheet with 36×4 handle, "More" section header (labelLarge
muted, 14/600 or section-label? current KumihoSectionHeader uses labelLarge
14/20 600 onSurfaceVariant — keep it that way, no uppercase transformation),
three 56px icon rows: Settings, Logs, Diagnostics with 24px icons. Content-sized
sheet, close via scrim; no redesign. This proves we preserved it.

**Persian Home (`08`, light):** full RTL Home matching the new light Home:
`dir="rtl" lang="fa"` on the screen/app, Vazirmatn `.fa` text, house Persian
copy (خانه، متصل، قطع اتصال، مکان‌ها، بیشتر…), Persian digits in Persian runs,
Latin hostnames/IPs isolated LTR, mirrored layout/order, bottom nav labels in
Persian and order mirrored visually (RTL layout direction reverses flex). Keep
bottom bar + topbar, flag + location, pinned Connect/Disconnect action. No
uppercase/tracking on Persian. For the More sheet screen add hidden sr-only
`.fa` text if needed for Vazirmatn font check? Use Persian labels in the RTL
screen; that's enough for the font check (document.fonts.check for Vazirmatn
needs the face loaded in page; shot.mjs checks each page as a whole? It checks
page's document.fonts, so one .fa element in any screen of the file suffices).

### Area B — Locations + Blocked-region guide (`loc-`, `guide-`, screens 10–15)

Screens:
- `10-locations-light`, `11-locations-dark`, `12-locations-oled`
- `13-locations-speed-locked-dark`
- `14-guide-dark`, `15-guide-light`

**Locations (keep current cards, remove search, fix toolbar + recommended):**
- Shell: topbar title `Locations` (64px, glass chrome), bottom bar with
  **Locations** active, More/Locations/Home? Order is Home, Locations, More.
- **Remove search entirely**: no search icon, no search field, no no-match
  state. Do not include search on any Locations screen.
- Toolbar under topbar: current app had a lone search icon, circular refresh
  icon button, and a rectangular `Ping all` text button that looked unrelated.
  New toolbar: pair **Refresh** and **Ping all** as matching buttons of the
  same family (same height 48px, same 8px radius, same border/tint fill, same
  type `.ty-label-lg` 14/600, both with a 20px icon + text label — e.g.
  `↻ Refresh` and `⌁ Ping all` — two equal columns or aligned trailing pair).
  Keep count line (`2 countries · 5 servers`, bodySmall muted) adjacent, either
  above/below toolbar or between toolbar and list; don't leave an orphaned
  button. While `Ping all` is running (`13`), keep the same button shape with a
  spinner + `Pinging 3 of 5…` and the Refresh button equally styled.
- Keep the current **selection summary** accent panel (`.accent-panel` style
  current app: label `Current selection`, flag + selected server text in
  primary/on-surface; use readable 14/16 typography, avoid weird mid-word
  wraps; keep flags and check/connected signals clear). Do not replace with a
  giant hero.
- **Server cards stay as current app cards** (the user said they look good as
  they are): one `.glass-sub` card per server, 12px radius, 16px horizontal
  padding / 8–12px vertical, 24×18 flag at start (star icon in primary tint for
  Recommended; selected flag gets a small check badge), title `Country · City`
  in `ty-body-lg` 16/24 (wrap at the separator with non-breaking words, never
  break "United States"/"New York" mid-word), detail line `host:port · protocol`
  in `ty-body-sm` 12/16 muted, trailing latency in `ty-label-md` 12/16 muted
  (`42 ms`, `—`, `timeout` with loss/warning tone + word). Selected row keeps
  the `primary-line` border (and check).
- **Fix Recommended duplication:** the Recommended row's title is exactly
  `Recommended` (no `· Recomended City` / misspelled city suffix at all).
  Detail e.g. `auto.example.net:443 · connect`; trailing `—` or `89 ms` (keep
  consistent).
- Locked state (`13`): show measured latencies, `Ping all` progress matching
  button styling, a locked row (lock icon + `Locked` word, readable disabled
  style, not hidden), and keep the current bottom `Show locked` / `Hide locked`
  text action visible in the list (don't hide it). Also show `timeout` row
  paired with warning/loss word. No country-grouped rewrite; keep flat cards
  with 8px gaps so the quiet field shows between them.
- Keep the quiet field visibly around the summary and cards; cards are
  translucent glass-sub.

**Blocked-region guide (`14` Dark, `15` Light):** keep the round-1 rescue-sheet
concept (large countdown hero + state, one filled primary Connect action,
alternatives as accordion rows, compact network check), but rebuild with v2
typography/spacing and the frozen glass sheet. It is an app-scoped overlay:
show it as a glass sheet over a dimmed app screen (scrim + `.sheet.glass-panel.
glass-sheet` with handle, title `Blocked region` + close X) or a full-screen
glass sheet; content scrolls if needed and fits cleanly. Use current type sizes
(no 10px text). One accent panel max (countdown hero), primary button outside
the panel. Mention prepared-pass state demo only.

### Area C — Logs + Diagnostics (`log-`, `diag-`, screens 16–25)

Screens:
- `16-logs-light`, `17-logs-dark`, `18-logs-oled`
- `19-logs-level-menu-dark`
- `20-logs-problems-dark`
- `21-logs-scrolled-dark`
- `22-diagnostics-clear-light`, `23-diagnostics-clear-dark`,
  `24-diagnostics-clear-oled`
- `25-diagnostics-attention-dark`

**Logs — user wants a compact, full-page-scrolling page:**
- Shell: topbar with back arrow + `Logs` (More route, bottom bar visible and
  **More active**). Content is a single vertically scrolling page; **do not
  nest a separately scrolling console box**. The log entries are in normal page
  flow inside a full-width solid rung-1 surface (`surface-1` fill,
  `outline-variant` hairline, 12px radius or a full-bleed section that extends
  to the bottom padding) so the page itself scrolls from controls through all
  lines. The mockup's top view should show controls + many log lines filling
  down to the bottom nav (no huge empty area or cut-in-half line at the fold);
  `21-logs-scrolled-dark` shows the page after scrolling (toolbar scrolled away
  under the fixed topbar, log rows filling the viewport, bottom bar fixed).
- **Compact controls using dropdowns/overflow instead of walls of chips:**
  replace the round-1/current big health card + search field + 5 filter chips +
  Follow/Clear row + hint with one compact toolbar (or two tight rows total
  ~56–96px):
  - a **Level dropdown** (`All levels ▾` / `Warn + Error ▾`) as a 48px glass
    field/trigger showing the current filter; its open state is
    `19-logs-level-menu-dark` (glass-menu dropdown anchored below trigger with
    options All levels, Debug, Info, Warn, Error — selected option solid
    primary + check; menu overlays content with proper z-index).
  - a compact **Search** affordance (48px icon button in toolbar or inline
    compact field; if a field is open, keep it 48px, label accessible). The
    user didn't say to remove log search; keep it available but compact.
  - **Follow** as a compact 48px tonal/solid-primary toggle pill with check
    when following (word carries state; Paused state neutral/outline).
  - **More/overflow** icon (⋮) 48px menu with Share log file and Clear log.
  - Health counts compressed into one quiet line (e.g., `0 errors · 193
    warnings · 315 entries` with semantic color words/dots, plus latest time
    `Latest 12:55:02`; or as a compact secondary line inside toolbar). Do not
    use a tall accent health card again. Problems-only can be an option inside
    the level dropdown (e.g., `Problems (WARN + ERROR)`) rather than a separate
    chip.
  - Tap a line to copy hint: 12px muted one-liner or omit from toolbar and keep
    as subtle footer; don't spend rows on it.
- Log rows: solid console, readable sizes per current app: meta row
  time/level/tag at 12/16 (tag primary; level colored + word, e.g., `WARN` in
  warning, `ERROR` in loss, `INFO` muted/primary; pair icon/dot or word not
  color alone), message 14/20 on-surface, 8–12px vertical padding with
  `outline-soft` dividers. 9–12 entries visible in the viewport for default
  screens; long messages wrap cleanly. `20-logs-problems-dark`: Paused + Warn+
  Error filter active, level dropdown reads `Warn + Error`, rows show only
  matching WARN/ERROR entries; Follow shows Paused; count line reflects the
  buffer. `19-logs-level-menu-dark`: default following logs with menu open
  (selected All levels; 5 options fit; menu doesn't overflow screen width).
- Keep the quiet field visible in margins/toolbar gaps; the log surface itself
  is a solid exception (rung 1), not glass-panel blurred.

**Diagnostics — user said the round-1 diag page looked decent; don't over-fiddle:**
- Keep the verdict-first layout from round 1: accent feature panel hero with
  verdict (`All clear` / `Needs attention`) using `ty-headline` 24/700 + tinted
  icon tile, counts line, timestamp/version meta, and one quiet `Run again`
  action (tonal/text/icon — never a filled primary inside `.accent-panel`).
- Update to v2 type/spacing (readable 14–16px rows) and current shell: topbar
  with back arrow + title `Diagnostics` (plus optional 48px copy/run icon
  actions on the right), bottom bar visible with **More active**. No dedicated
  page title in the body.
- Below hero: passed checks as one grouped `.glass-sub` panel — compact 2-column
  grid of single-line rows (profit check icon + title + chevron) or one-line
  rows, readable 14/20 labels; facts as grouped rows of 5 (Device, VPN service,
  Notifications, Battery, Tunnel DNS) with status chips paired with icon/word;
  shortcuts (Logs, Split tunneling) grouped rows with tinted icon tiles and
  meta; all in `.glass-sub` panels with outline-variant hairline and
  outline-soft dividers. Keep quiet field gaps between groups.
- `25-diagnostics-attention-dark`: show attention items as feed cards (loss/
  warning hairline/icon tile, title + status word chip, explanation, quiet Fix
  action that names the settings destination), then compact passed checks; keep
  the facts/shortcuts pattern below/consistent. No new features, no giant cards.
- No purple/extra accents; warning/loss/profit roles only as status.

### Area D — Settings (inline Appearance + section pattern) + Split tunneling + Setup + Update (`set-`, `split-`, `setup-`, `upd-`, screens 26–35)

Screens:
- `26-settings-top-light`, `27-settings-top-dark`, `28-settings-top-oled`
- `29-settings-appearance-controls-dark`
- `30-settings-sections-light`, `31-settings-sections-dark`
- `32-split-tunnel-dark`
- `33-setup-signin-light`, `34-setup-access-dark`
- `35-update-prompt-dark`

**Settings — keep Account card at top + inline Appearance; new section rhythm:**
- Shell: topbar `Settings` (64px, reached from More sheet), bottom bar visible
  with **More active**. No dedicated Appearance page/screens; Appearance stays
  inline on Settings like the current app (/design + ClyTrade anatomy the user
  wants kept).
- Top of page (screens 26–28): **Account card at the top similar to current
  app** — one `.glass-sub` card, header row with Person icon + `Account`
  (titleMedium, 48–56px) + divider, inside it compact current AccountSection:
  `Accounts` title + hint (`Up to five. Tap a row to make that account
  active.`) + `Add` text action; active account row with flag/avatar, `Home`,
  `user@example.com`, method chip `Browser`, overflow; optional secondary
  account row (Travel, Password) or keep single-account realistic; `Sign out`
  outlined loss word button (not a giant billboard) with the existing hint line
  below. Must stay usable/readable; not collapsible.
- **Appearance section inline** (below Account, same content/anatomy as current
  `AppearanceSettings.kt` + ClyTrade): title `Appearance` (titleMedium 16/24
  600), info line (14px icon + 12/16 muted bodySmall "Themes use Material
  Design 3 color roles, so every screen follows your choice."), eyebrow
  `THEMES` (`.ty-eyebrow` 12/500/0.14em, muted), **one-column theme cards**
  (Light/Dark/OLED selected state: `primary-surface` fill + `primary-line`
  border + check; preview tile solid with real theme tokens: top bar dot/nav
  line, accent hero panel with primary pill, traffic card with two text lines
  + six primary/secondary/tertiary bars, right surface rail; 96px tall in
  current app, 12px padding; label 14/600 + description 12/16 muted; selected
  by theme; non-selected surface rung 2/outline-variant), then accent panel
  (heading `Accent` 14/600, one-line muted description, 3-per-row 6 accent
  cards with 24/14/10 dots + labels + selected check/primary-surface), font
  panel (heading `Font`, two font cards App font / System font with 56px
  specimen on rung-1 tile and selected treatment), glass panel (one 48px row
  `Glass effects` + hint + solid switch on, default on). No apply/save button;
  every control applies immediately. These top screens will show Account card
  + Appearance heading/info/eyebrow + first theme card(s); that's expected —
  page scrolls.
- `29-settings-appearance-controls-dark`: scrolled view showing lower theme
  cards (Dark/OLED passing under glass topbar), accent panel, font panel, glass
  panel; then start of the new sections below. Keep the quiet field visible
  around panels.
- **New sectioning for all other Settings groups** (screens 30 Light, 31
  Dark): no section may be a single card wrapping header + content. Instead:
  - A section header sits directly on the field (like a section heading):
    icon in primary (20px; Person for Account not needed since Account is card;
    Power for Connection, Globe for Region, Shield for Android VPN, Build for
    Advanced, App/sliders for Kumiho app) + title in `ty-title-md` 16/24 600 +
    one-line summary `ty-body-sm` 12/16 muted (e.g., `Kill switch On ·
    Autoconnect Off`, `Relay Configured · Locked Off`, `Always-on On ·
    Lockdown Off`, `Version v1.7.2`) + chevron (down when expanded, right when
    collapsed); min-height 56px, 48px+ tap row, subtle/hairline separation or
    clean field spacing (not wrapped in a card). Section titles: `Kumiho app`,
    `Connection`, `Region`, `Android VPN`, `Advanced` (matches current app
    strings).
  - When expanded, its rows live in a separate grouped `.glass-sub` panel
    below the header (8px gap; outline-variant border; outline-soft dividers;
    rows with title `ty-body-lg` 16/24, hint `ty-body-sm` 12/16 muted, trailing
    value/control; switches solid; 48px targets). When collapsed, only the
    header row shows on the field. This lets Appearance (heading + free content
    + sub panels) share the same rhythm as every other section.
  - Show realistic expanded/collapsed mix: `30-settings-sections-light` scrolled
    to section area with **Connection expanded** (rows: MTU 1500, SOCKS port
    1080, Exit check On, DoH provider automatic, DNS upstream default, Allow
    LAN Off — use actual strings from strings.xml; divider rows), Region
    collapsed (`Relay Not configured · Locked Off`), Android VPN collapsed,
    Advanced collapsed, Kumiho app collapsed/expanded depending on space;
    `31-settings-sections-dark` can show **Kumiho app expanded** (Language
    English, Version v1.7.2 + engine version, Update / Check for updates,
    Notifications Allowed, Battery Unrestricted, Always-on On, Split tunneling
    Exclude · 3 apps with chevron, Allow bypass On + reconnect hint) and/or
    Connection expanded; ensure rows fit/scroll naturally. Keep accent quiet
    here (one accent per screen already in child controls; no extra hero).
- Don't include a separate Account screen or dedicated Appearance screens;
  Settings is one scrolling page.

**Split tunneling (`32-split-tunnel-dark`):** nested page under Settings.
Topbar back arrow + `Split tunneling` (no double header; bottom bar More
active). Use v2 type scale: 3-way mode segmented control (Off / Exclude /
Include) with active solid-primary + check, muted description of current mode,
search field (apps list can be long — keep search here), `APPS` section head +
`3 selected` count, one grouped `.glass-sub` list: Kumiho app pinned first
("Always outside"), app rows with 32px monogram/icon tiles, app name + package
name in 12px muted, solid switches; rows 56–64px, dividers outline-soft. Dark
theme. No giant mode cards; one accent max. Realistic demo apps (e.g., Firefox,
Brave, Signal, Banking).

**Setup flow (`33-setup-signin-light`, `34-setup-access-dark`):** onboarding
screen without shell bottom nav (setup is pre-shell). One clean top progress
element (e.g., "Step 2 of 4" + thin bars), one `ty-headline`/`ty-title-lg`
heading, one prose paragraph `ty-body-lg` 16/24, one accent hint panel (not
filled primary), one consistent `.glass-sub` checklist/rows panel, pinned glass
action bar with one filled primary action + quiet secondary text action. `33`
sign-in step Light (password/email or browser sign-in waiting copy from current
setup strings), `34` access/permissions step Dark (VPN permission / notifications
rows with Granted/Needed chips, Allow tonal action). Keep type sizes current
app; no tiny captions. No separate duplicated progress readout beyond the one
top indicator.

**Update prompt (`35-update-prompt-dark`):** centered glass dialog
(`.scrim` + `.glass-panel.glass-sheet.dialog`, 16px radius) over dimmed Settings
Dark. Current app dialog style but proper button hierarchy: icon tile + title
`Update available` (20/26 600), current → new version chip `v1.8.0` + `from
v1.7.2`, 3 short release-note lines with `ty-body` 14/20, meta `12 MB ·
arm64-v8a` 12/16 muted, actions: filled primary `Download update` (with
download icon) + text `Later`, grouped right or stacked full-width; no two
equal outlined text buttons. Safe target sizes 48px.

---

## Final presentation / approval gate

After all four parts exist, the lead assembles `mockups.html`, renders all 35
screenshots to `shots/`, runs `qa.mjs`, inspects screenshots (all themes, RTL,
menus, overlays), and presents the inventory + file links to the user. **Do not
edit app code, do not write `docs/mockups/decisions.md`, do not commit until the
user approves.** The old rejected round is archived outside the repo
(`/tmp/opencode/phone-redesign-round1`) and is not part of the deliverable.
