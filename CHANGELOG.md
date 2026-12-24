# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [1.9.0] - 2026-12-24

An Android TV parity release on top of v1.8.7. The TV now renders the shared
phone Compose screens inside the ten-foot shell and deletes the duplicate TV
screen tree; the Windows GUI, the Linux TUI, the engine and protocol v1 are
unchanged.

### Changed

- **Android TV renders the phone Compose screens instead of a parallel TV
  screen tree.** Setup, Ledger Home, Locations, Settings (including Account,
  Appearance and the collapsible groups), Split tunneling, Logs, Diagnostics
  and the Blocked-region guide reuse the shared phone screens inside the TV
  shell. The shell keeps the rail, page frame and in-app release browser;
  removed about 7,300 lines of duplicate TV UI.
- **The TV theme supplies ten-foot typography and Material 3 inset focus
  rings.** Compose BOM 2026.11.01 provides the 2 dp primary focus ring, with a
  contrasting inner stroke on primary-filled controls.
- **TV-only adaptations stay narrow.** The phone-only **Glass effects** switch
  is hidden on TV, the Appearance summary omits glass, Diagnostics keeps the
  TV **Android facts** card and the Blocked-region guide opens full-screen in a
  focus-trapped dialog. The update prompt uses the shared version-chip dialog.
- **CI adds an `android-debug-apk` job** that uploads the device debug APK for
  real-TV testing.

### Fixed

- **Remote focus survives settings writes and dialogs.** Toggling a setting,
  applying a dialog or closing the guide keeps a visible focus target, and
  D-pad Up/Down leaves single-line TV text fields instead of trapping focus.
- **Primary-filled TV controls show a visible focus ring** by drawing the
  inner ring in the control's on-primary colour.

## [1.8.7] - 2026-12-23

A phone log-follow bug-fix release on top of v1.8.6. Android TV, the Windows
GUI, the Linux TUI, the engine and protocol v1 are unchanged.

### Fixed

- **Android phone Logs Follow actually follows and pauses.** Dragging the
  console pauses Follow from the list's drag interaction source, and tapping
  Follow while paused jumps back to the newest entry instead of only changing
  the pill label.

## [1.8.6] - 2026-12-22

A phone polish release on top of v1.8.5. Android TV, the Windows GUI, the
Linux TUI, the engine and protocol v1 are unchanged.

### Changed

- **Android phone Diagnostics uses the Settings button style.** Run again and
  fix actions are tonal glass-tint buttons, Dismiss and Cancel are quiet
  on-surface buttons, and Reset and its confirmation use the soft loss-tint
  danger button instead of plain blue or red text links.
- **Android phone Logs keeps its controls fixed and scrolls inside the log
  card.** The rung-1 console fills the remaining screen height and clips its
  own scrolling list, so the page itself no longer scrolls.

### Fixed

- **Android phone Settings keeps the account email on one line.** The account
  row label auto-sizes between 14sp and 10sp with an ellipsis fallback instead
  of wrapping the domain onto a second line.

## [1.8.5] - 2026-12-21

A phone Settings button polish release on top of v1.8.4. Android TV, the
Windows GUI, the Linux TUI, the engine and protocol v1 are unchanged.

### Changed

- **Android phone Settings uses the approved Frosted button style.** Tonal
  actions are borderless glass-tint buttons, dismiss and cancel actions are
  quiet on-surface buttons, and destructive actions use a soft loss-tint wash
  with loss text instead of a solid fill. The style applies to Settings and
  Account actions and dialogs.
- **Account and Appearance headers show live one-line summaries.** Account
  shows the active email (or Loading / Signed in / Not signed in), and
  Appearance shows theme · accent · Glass on/off; both are localized.

## [1.8.4] - 2026-12-21

A phone Settings polish release on top of v1.8.3. Android TV, the Windows GUI,
the Linux TUI, the engine and protocol v1 are unchanged.

### Changed

- **Android phone Settings starts with every section collapsed.** Account,
  Appearance, Kumiho app, Connection, Region, Android VPN and Advanced now
  share the same collapsible header, including the theme settings.
- **Phone Settings rows are separate cards and actions are Material buttons.**
  Expanding a section shows each setting in its own glass-sub card like the
  theme cards; action buttons use filled, tonal or danger Material styling
  instead of blue text links, and Sign out is a solid danger button.

## [1.8.3] - 2026-12-21

A phone Home layout release on top of v1.8.2. Android TV, the Windows GUI,
the Linux TUI, the engine and protocol v1 are unchanged.

### Changed

- **Android phone Home spreads its spare height around and between the
  hero, traffic and connection panels.** The scroll content fills the viewport
  and distributes any extra space evenly, keeping at least the 12dp section gap
  and scrolling normally on shorter screens.

### Removed

- **Android phone Home no longer shows “Live traffic appears once connected.”**
  The traffic panel keeps the same height whether connected or not, and the
  rates and session total stay em-dash placeholders while offline.

## [1.8.2] - 2026-12-21

A phone polish release on top of v1.8.1. Android TV, the Windows GUI, the
Linux TUI, the engine and protocol v1 are unchanged.

### Fixed

- **Android phone dropdown menus float clear of their trigger and their rows
  fill the menu.** The shared glass menu now opens one 8dp anchor gap below
  the trigger instead of touching the toolbar, Logs overflow actions center
  their labels in their 48dp rows, and the selected level filter highlight
  reaches the dropdown's top and bottom edges.
- **Android phone Home fits the screen again.** Tightened vertical page, card,
  connection-panel and fact-tile spacing recovers 64dp so the stacked Exit IP,
  DNS and IPv6 cards clear the pinned Connect/Disconnect button.

## [1.8.1] - 2026-12-20

A phone polish release on top of v1.8.0. Android TV, the Windows GUI, the
Linux TUI, the engine and protocol v1 are unchanged.

### Changed

- **Android phone Locations keeps long server hosts on one line.** Server
  detail text auto-sizes between 12sp and 10sp, with an ellipsis fallback, so
  a long hostname and port no longer wrap onto a second line.
- **Android phone Logs uses a compact toolbar, short level labels and denser
  glass toasts.** The level dropdown reads All, Debug, Info, Warn (warnings
  and errors) and Error; the level filter and Follow pill group on the left
  while Search and the overflow menu stay on the right, and long localized
  labels ellipsize instead of pushing controls off-screen. Dropdown menus and
  toasts use a layered glass-menu fill so content no longer ghosts through,
  and Copy/Clear success feedback dismisses after four seconds.
- **Android phone Home stacks its connection facts vertically.** Exit IP, DNS
  and IPv6 use full-width rows instead of three squeezed columns.
- **Android phone Diagnostics is report-only.** Attention cards use plain text
  settings actions (Open Android VPN settings, Open notification settings,
  Open battery settings) instead of Fix pills; the redundant service/device
  panel, Shortcuts section and system shortcut buttons are removed while
  passed and skipped checks stay in grouped panels and Reset local state
  remains.
- **Diagnostics and Settings messages share the toast material and
  lifecycle.** Success feedback (Copy, Reset, Clear) auto-dismisses after four
  seconds; failure banners stay until dismissed or retried.

### Fixed

- **Dismissing or timing out a failed Diagnostics or Logs load no longer
  loses its Retry surface.** The error is kept when there is no report or log
  buffer to fall back on, so the screen shows the error state and Retry
  instead of an empty console or an endless spinner.
- **Repeated identical feedback restarts its toast timer**, so copying twice
  in a row keeps the confirmation visible for the full four seconds.

## [1.8.0] - 2026-12-20

An Android phone redesign release based on the approved round-2 mockups. The
existing shell (64dp glass top bar, Home/Locations/More bottom bar, More sheet,
current type scale and inline Appearance) stays; Android TV, the Windows GUI,
the Linux TUI, the engine and protocol v1 are unchanged.

### Changed

- **The Android phone Home screen centers on one accent connection hero and a
  single pinned Connect/Disconnect action.** The hero shows the phase, live
  uptime and the selected server's flag, city and country; traffic and
  connection-facts panels keep honest placeholders while disconnected. Change
  location and the connection options sheet are removed.
- **Phone Locations removes search and pairs Refresh with Ping all.** The
  selection summary keeps the flag and place, Recommended no longer repeats a
  city, server cards switch to speed order with the fastest first, and locked
  or timed-out rows stay explicit.
- **Phone Logs scrolls as one page behind a compact toolbar.** The level
  dropdown, search toggle, Follow pill and overflow menu replace the wall of
  chips; search keeps focus and the toolbar in place, and health counts wrap by
  count. Log rows stay solid rung 1 and wrap long messages in place.
- **Phone Diagnostics leads with the verdict and groups the checks.** The
  accent hero shows the short version and localized timestamp metadata,
  attention cards offer direct fixes, passed and skipped checks sit in compact
  grouped panels, and the service/device panel reports missing facts honestly.
- **Phone Settings, Split tunneling, Setup, the Blocked-region guide and the
  Update prompt follow the round-2 layouts.** Settings keeps the account card
  first and inline Appearance, groups the other sections behind field-level
  headers and separate panels; Split tunneling uses a segmented mode control
  and grouped app list; Setup uses the glass chrome, segmented progress and a
  measured action bar; the guide becomes a state-honest glass sheet; the phone
  update dialog gets the version chip and filled action.

### Fixed

- **The Blocked-region phone sheet never claims a pass is prepared when none
  exists**, shows the Prepare steps with a neutral option heading, and mirrors
  its collapsed chevron in RTL.
- **Diagnostics metadata and counts no longer truncate or misstate state.** The
  hero shows `Today, HH:mm · vX.Y.Z`, `1 needs attention` uses the singular,
  and missing Android facts render as Not reported.
- **Home and Logs edge states stay honest.** Connecting no longer labels the
  pending target Saved location, live traffic waits for its first sample, the
  Cancel action uses a cancel glyph, and Follow no longer scrolls the Logs
  toolbar/search away while editing.

## [1.7.2] - 2026-12-19

### Removed

- **The Android phone and TV Locations screen no longer pins a duplicate
  Fastest card.** Server cards already switch to speed order after Ping all,
  so the fastest server sits at the top of the list; the selection summary
  remains above the list. The engine's `fastest` selection support is
  unchanged.

## [1.7.1] - 2026-12-19

### Changed

- **The Android phone glass quiet-field pool follows the active accent.** The
  static quiet field's centered pool now uses the selected accent's theme
  primary (Light uses the light primary, Dark and OLED use the dark primary)
  at the fixed per-theme alphas (Light `.32`/`.15`, Dark `.141`/`.05`, OLED
  `.09`/`.032`), updating immediately when the accent setting changes. The
  default blue reproduces the previous values exactly, so the default
  appearance is unchanged; the glass fills, sheen, hairlines and every other
  token stay neutral and unchanged (ClyTrade v0.13.7 accent-pool rule).

## [1.7.0] - 2026-12-19

### Changed

- **The Android phone glass is redone to ClyTrade v0.13.3.** The quiet
  field is now the centered cool pool (`62dvh` at 50% 46%), circular vignette
  and ClyTrade's exact SVG `feTurbulence` grain tile rasterized from a filter
  region aligned with `stitchTiles` into a verified wrap-seamless 640 px
  `drawable-nodpi` PNG and tiled at 160 dp with 4%/3% opacity; the 22
  glass/backdrop tokens per theme are copied from ClyTrade (Light panel
  36%/sub 24%/sheet 74%/chrome & menu 64%, Dark and OLED 14/10% panels with
  68% menu/chrome and black OLED chrome) along with the exact CSS box-shadow
  lifts: one panel/sheet/menu lift, a sub/field/track lift, and the two-layer
  chrome stack lift with its negative spread, rendered as exterior-only
  Gaussian shadows that clear the surface outline from each shadow layer so
  translucent fills never receive shadow bleed, rather than Material
  elevation. The top bar, bottom bar and rail
  float as one glass-chrome stack with the panel sheen and one stack lift,
  the top bar over content offset by the chrome height; sheets, dialogs and
  menus use the denser glass-sheet/menu fills and the whole-screen Haze
  source. Sheets and dialogs share ClyTrade's 50% modal scrim (dialog window
  dim via `Window.setDimAmount`, sheet `scrimColor`, and the 50% black scrim baked
  into the sheet's blurred backdrop before its fill); the sheet drag handle
  is a 36 × 4 dp `outline-variant` pill with a localized `sheet_drag_handle`
  content description. Every overlay window re-provides the
  captured localized context, configuration and layout direction, so Persian
  strings and RTL stay intact in sheets, dialogs, menus and the browser
  dialog. Lit top edges and control edge/shade lines sit one full border width
  inside the outer hairline; selected chips are solid primary with no glass
  tint; unselected chips and the Logs Follow/Clear buttons use the
  `control-outline` role so glass-off borders keep the theme outline.
  Text fields put their label above the outlined box inside the same
  `BasicTextField` decoration — 8 dp gap, house section label (uppercase
  tracked Latin, plain Persian `labelMedium`, always `onSurfaceVariant`) — so
  the label merges into the editable node's semantics; English section and
  field labels derive their family from the active type scale so they follow
  the App/System font choice; every Settings editor text field carries a
  semantics-only accessible name from its localized setting label; invalid
  fields expose localized `field_error_invalid` error semantics, and only the
  input box keeps the glass field. Sub panels, control tints, inputs,
  segmented tracks and tonal buttons cover every screen; switches, theme
  previews, accent panels, the logs console and the WebView stay solid. The Persian screenshot
  matrix now runs inside the glass root and includes glass-on dialog and More
  sheet captures, with glass-off sheet and editor captures also recorded.
  Deliberate departures: Settings enum rows keep the modal glass radio editor
  rather than a combobox listbox; floating chrome samples scrolling content
  where the list viewport spans beneath it (Settings, Diagnostics, Dashboard
  top), while screens with pinned search/toolbars or pinned action bars
  (Locations, Logs, Split tunneling, Dashboard bottom bar, setup action bar)
  sample the quiet field behind chrome; a device without backdrop blur keeps
  the field, fills, sheen and lift and drops only the blur pass.

## [1.6.1] - 2026-12-14

### Changed

- The phone app's quiet field carries a static 3% grain, so the wide pool
  gradient no longer shows as visible 8-bit bands.
- Phone chrome is the field itself, frosted: the top bar, bottom bar, rail and
  setup action bar lose their fill, sheen, lift and top edge. A single 1px soft
  outline marks where the chrome ends, so the top bar no longer reads as a
  lighter slab against the page.

## [1.6.0] - 2026-12-13

A design release: the Android phone app moves to an app-wide glass material and
a rebuilt appearance block, the house neutrals become pure greys, and the
Windows GUI and Android phone and TV apps gain an App/System font setting. The
engine, IPC and protocol v1 are unchanged.

### Added

- **The Android phone app is glass end to end.** One static, theme-matched
  quiet field (one soft pool and a vignette, grayscale, no accent and no art)
  sits behind the whole app, and one Haze-backed material at a single 9 dp blur
  tier backs the top bar, bottom bar, navigation rail and page cards. Grouped
  settings panels, server rows, guide cards and diagnostics checks use the
  tint-only sub tier and chips the control tint. A sheet opens in its own
  dialog window, so the glass root registers the whole screen as a second Haze
  source and the sheet blurs the real page across that window at the same 9 dp
  tier with the thin sheet fill; without backdrop blur it falls back to the
  opaque sheet rung. Dialogs stay on the solid dialog rung, and the Home
  accent deck stays solid. A device without backdrop blur keeps the field,
  fill, sheen and hairline and drops only the blur pass. TV and the Windows
  GUI stay opaque.
- **Phone Settings gains a rebuilt Appearance block.** Below the account card,
  an info line and the `THEMES` eyebrow lead into one live card per theme drawn
  with that theme's real tokens, a six-accent grid with the real primary,
  secondary and tertiary triads, App/System font specimen cards and the **Glass
  effects** switch (default on, resolved before first paint). Every choice
  applies at once; the old segmented theme, accent and font rows are gone.
- **The GUI and Android apps gain an App/System font setting.** The Windows GUI
  **Settings → Kumiho app** group and the Android phone/TV **Settings** show a
  **Font** row: **App font** keeps JetBrains Mono with Vazirmatn, **System font**
  uses the platform UI font. Only the family changes — sizes, weights and the
  closed 12/14/16/20/24/32 scale stay the same. The GUI stores `font` in
  `gui.toml` and applies it with the same window rebuild as Theme.
- **Haze 2.2.0** supplies the phone glass blur; its Apache-2.0 notice is in
  `NOTICE`.

### Changed

- **The house neutrals are pure greys.** Light is `#fcfcfc`, Dark `#141414` and
  OLED `#000000`, with the `#ffffff/#f5f5f5/#eeeeee/#e7e7e7/#e2e2e2` ladder and
  its dark/OLED steps shared by the Windows GUI, Android and the GUI logs tint.
- **The phone Home summary surfaces use the same glass.** The rates and session
  total sit in one panel above the session facts, both on the glass tier.

## [1.5.1] - 2026-12-05

A phone and Android TV polish release for the v1.5.0 design system. It fixes
the layout, wrapping and emphasis issues found in a full visual review at normal
and large font scales, and removes the remaining quota and rotation UI. The
engine, IPC and protocol v1 are unchanged.

### Changed

- **The Android phone and TV apps no longer show proxy quota or account
  rotation.** The dashboard quota fact, the Settings rotation controls and
  their en/fa strings are gone; the engine's quota data and snapshot fields are
  unchanged.
- **Connect is the primary dashboard action on the phone.** Connect/Disconnect
  is the filled button and Change location is the quiet outline; at 1.2x font
  scale and above the two stack instead of squeezing their labels.
- **Android TV setup calls step 3 Access** and draws numbered step badges with
  connectors, matching the phone trail.

### Fixed

- **The phone dashboard fits the viewport.** The duplicate location row is
  gone, so the connected screen fits a 360x800 phone; the header splits uptime,
  country and city; fact rows stack at 1.2x; session totals wrap; notice
  details start capitalized; and the bottom actions keep their full labels.
- **Phone Locations stops wrapping and duplicating.** The duplicate
  "Locations" heading and static sort label are gone; the selection summary
  gets three lines and isolates only technical tokens; country and city wrap as
  whole names; the selected check sits on the flag corner; and the Fastest row
  splits its title from its address.
- **Phone Logs and Diagnostics stay readable at large font scales.** Follow is
  a tonal button beside Clear, the level filters wrap as whole chips, every
  console row copies with a visible hint, fact and action rows stack at 1.2x,
  and check cards use the lower surface rung.
- **Phone Settings and Setup lose their squeezed rows.** Group summaries get
  two lines, the update block stacks, sign-in keeps the browser method primary,
  step badges allow two lines, and setup content clears the pinned footer.
- **Android TV screens lose their clipping and duplication.** Connect options
  use proportional columns, the duplicate closest-server subtitle is gone,
  diagnostics facts are label/value rows, logs use a short clock with one
  severity and a copy hint, and locations wrap only between country and city.
- **Persian keeps its right-to-left flow.** Only Latin hostnames and protocol
  lists are bidi-isolated, counts use non-breaking spaces, and the new strings
  are translated.

## [1.5.0] - 2026-12-04

A design-system release across the Windows GUI and the Android phone and TV
apps, including a new typeface. The engine, IPC and protocol v1 are unchanged.

### Changed

- **JetBrains Mono is now the Latin and UI typeface on every surface.** The
  Windows GUI and the phone and TV apps ship the variable JetBrains Mono face
  (SIL OFL) and keep Vazirmatn for Persian, on the closed 12/14/16/20/24/32
  scale with tabular figures, uppercase micro-labels and no synthetic tracking
  or uppercasing in Persian.
- **The three themes share one set of neutral rungs and outline roles.** Light,
  Dark and OLED use fixed surface-container rungs and borderless tables. The
  new `outline-variant`, `outline-soft`, `primary-surface` and `primary-line`
  roles drive card hairlines, row dividers and accent panels, with contrast
  guardrails in the Go and Android theme tests.
- **One accent feature panel per screen.** The Windows dashboard deck,
  locations selection, diagnostics summary, account strip, logs health strip
  and guide hero, and the Android dashboard, locations selection, diagnostics
  summary, logs health strip and guide hero, now share the same tinted panel
  with a primary hairline. Actions inside stay tonal or text.
- **Controls follow one shape and selected-state grammar.** Buttons are 8 dp,
  chips are 6 dp with an `outline-variant` hairline, cards use rung-2 fills,
  and a selected segmented choice or filter chip is rung 2 with a primary line
  and primary text. The TV rail and buttons use the same selected state.
- **The Windows GUI adopts the house system.** The account strip, logs health
  strip, guide hero and diagnostics summary are accent panels; sign-out is a
  quiet loss outline until its confirmation; the selected options, dividers
  and tables use the new roles; and the stray monospace stacks now resolve to
  JetBrains Mono.
- **The Android phone app adopts the house system.** Dashboard, guide,
  diagnostics and logs gain their accent panels; locations keep the selected
  summary above rung-2 server cards; the segmented Language and Theme controls
  use the house selected state; every Material button call site uses the 8 dp
  shape; and the guide keeps Connect, Prepare again and Dashboard on separate
  lines.
- **The Android TV app adopts the house system and drops the redundant shell
  top bar.** Pages no longer repeat their title or clip the Home screen. Logs
  are reflowed around the accent health strip with a filter row and
  search/Clear/Share line, Setup is a stable two-pane layout, Locations focuses
  the Fastest card on entry, and the rail and buttons use the house selected
  state.
- **Docs and capture coverage match the new system.** The Android and Android
  TV guides, the design notes and the font notices are updated, and the
  instrumented capture suites now cover the guide, TV Logs, Diagnostics and
  Setup, plus an OLED first-run sign-in.

## [1.4.1] - 2026-12-02

A documentation and screenshot refresh on the v1.4.0 release. The engine,
IPC and protocol v1 are unchanged.

### Changed

- **The committed Android captures match the v1.4.0 layouts.** The phone
  Locations and Settings, TV Home, and Persian phone Settings and TV Home
  screenshots were regenerated. The English Settings capture shows a loaded
  sample account, and the Persian Settings capture reports the current version.

## [1.4.0] - 2026-12-01

A visual redesign of the Windows GUI and Android TV, with the Android phone
home now on the Ledger layout. The engine, IPC and protocol v1 are unchanged.

### Changed

- **The Windows GUI now uses a clearer six-screen hierarchy.** The dashboard
  has a raised control deck and live traffic/session tiles; Locations moves
  the selection and Fastest summary into a side column; Settings is a
  two-column accordion with live service and region summaries and **Now**
  markers; Logs adds a health strip and four minimum-level filters; Diagnostics
  separates failed and warning checks from passed and skipped checks; and the
  **Blocked region** guide leads with the **Option 1** hero before the network
  check and fallback routes.
- **The Android phone home is now a Ledger.** The status header pairs a state
  dot and word with a compact 56 dp power square; live down/up rates sit
  between hairlines; one fact panel lists location, server, exit IP, DNS, IPv6
  and quota; and Change location and Connect/Disconnect stay pinned at the
  bottom. Disconnected, loading, connecting, proxy-only, error and permission
  states keep honest empty states and notices, and missing values stay an em
  dash. The Details block is gone; VPN settings stays in the options sheet.
  Light, Dark and OLED themes and Persian RTL keep the same hierarchy.
- **Android phones and Android TV keep the v1.4.0 card hierarchy outside the
  home screen.** Locations adds a count/sort line and a wide-screen sidecar;
  Settings collapses into six groups with live summaries; Logs gains the health
  strip and Problems shortcut; and Diagnostics groups checks by attention. TV
  keeps its ten-foot focus and layout rules.
- **The Blocked region guide is consistent across platforms.** The prepared
  pass, Connect, Prepare again and Dashboard actions now appear together at the
  top, with the relay fallback marked optional and the browser caveat attached
  to the affected host.

## [1.3.0] - 2026-11-27

Reconnect recovery on Windows, Linux and Android, plus a cancellable Android
connect.

### Added

- **Android and Android TV can cancel a connect in progress.** The phone
  dashboard shows an explicit **Cancel** action while connecting, and the TV
  power button cancels with an on-screen hint. A user cancel no longer
  surfaces the engine's expected cancellation as a connection error.

### Fixed

- **Control-plane requests do not depend on the tunnel resolver during a
  reconnect.** Firefox Accounts, Guardian, Remote Settings and relay requests
  resolve through the edge IP cache and the bootstrap DoH providers first,
  falling back to the system resolver only when those have no answer. This
  fixes reconnect failures where the system resolver answered `server
  misbehaving` after the tunnel went down. TLS SNI still comes from the URL
  host.
- **A wedged edge is recycled instead of leaving streams hanging.** Ten
  consecutive destination timeouts on user traffic with no success in between
  close the upstream session so the watchdog redials. DNS provider timeouts
  do not count, and a successful stream or a new session resets the run.
- **Windows engine sockets stay on the physical network.** Public
  destinations dialed by the engine are pinned to the physical default
  interface with `IP_UNICAST_IF`/`IPV6_UNICAST_IF`, so a control-plane or edge
  dial made while the tunnel owns the default routes cannot re-enter the dead
  Wintun. Loopback, LAN, Tailscale and other private destinations keep the
  route the OS chose.

## [1.2.0] - 2026-11-17

Reliability and hardening across the daemon, desktop clients, installers and
the Android app.

### Changed

- **Android kill-switch guidance is accurate.** The doctor now warns that
  Android has no independent kill switch, and
  [docs/android.md](docs/android.md) explains that **Always-on VPN** with
  **Block connections without VPN** is what keeps traffic blocked when a
  tunnel stops unexpectedly. The Windows and Linux kill switches are
  unchanged.
- **Release builds are pinned and checked.** The Android AAR builds
  `gomobile` and `gobind` from the revision pinned in `go.mod`, so a stale
  global toolchain cannot change a release. The release workflow verifies
  every staged archive against its checksum and confirms the embedded version
  before it creates the draft.
- **Android setup picks the JDK for the host architecture.** The setup script
  no longer assumes an x86_64 build host.

### Fixed

- **Android sign-out and shutdown finish cleanly.** Tunnel teardown runs off
  the main thread instead of freezing the UI, WebView cookies are cleared
  before sign-out completes, and a bridge failure during connect is reported
  as a normal error instead of crashing the process.
- **Account changes are published only after they persist.** A failed account
  write restores the previous snapshot instead of leaving a half-applied
  switch; removing an account best-effort revokes its Firefox Accounts refresh
  token; and a sign-out during a Guardian pass refresh or a prepared-pass write
  cannot restore the previous session.
- **Connections cannot overlap or wedge.** Overlapping connect attempts are
  fenced by generation, CONNECT streams that die before the response are woken
  and reset, network apply/cleanup and tunnel teardown are serialized in the
  right order, and the Linux cleanup verifies that the nftables table, fwmark
  rules and routing tables are gone instead of reporting a clean stop.
- **The daemon stays responsive.** Long commands run off the connection loop,
  writes are bounded, status broadcasts coalesce, the IPC client no longer
  sends on a closed event channel, and the log sanitizer reads under the ring
  lock.
- **Locations reloads are no longer dropped.** A forced reload that arrives
  while the initial or a previous locations fetch is still running now runs
  when that fetch finishes, instead of leaving the list stale behind an
  action notice.
- **The Windows GUI account refresh outlives its caller.** A background
  refresh no longer inherits the short-lived context of the action that
  started it, so the account page still receives its snapshot.

### Security

- **Remote text cannot inject terminal control sequences.** The TUI and CLI
  strip escapes from remote-provided text before rendering or logging it.
- **The Windows GUI bridge authenticates its callers.** Actions are accepted
  only from the app's tokenized page and foreign navigation is cancelled. The
  dev harness binds loopback by default and requires a per-run token for a
  non-loopback bind, with same-origin checks on actions and `/dev` requests.
- **Hostile peers and server lists are bounded.** The HTTP/2 client rejects
  invalid peer SETTINGS, and the filter-expression parser caps nesting at 64.
- **Privileged installers and scripts fail safely.** The documented install
  pins an immutable release tag and requires HTTPS for every download;
  `--purge` refuses to run without `uninstall`; uninstall cleans up before it
  removes its tools; elevated helpers resolve only from trusted absolute
  paths; teardown paths stay scoped to the checkout; and the one-command
  installer resolves the newest release by version and falls back only on a
  404.

## [1.1.1] - 2026-11-16

### Changed

- **Blocked-region fallbacks happen before another VPN.** FxA requests now
  retry Mozilla's reachable sibling host (`oauth.accounts.firefox.com`) on
  HTTP 451, and Guardian requests retry the doubled `/api/v1/fpn/` path before
  a personal relay. The Blocked region guide leads with **Try Prepare now**;
  another VPN and the user's relay are fallbacks, and the relay token is
  labeled optional.

### Fixed

- **A relay URL alone counts as configured.** `region_check` no longer
  requires the optional Worker token, matching `relay test` and the engine.

## [1.1.0] - 2026-11-15

### Added

- **Inline image CAPTCHA for password sign-in.** When Mozilla's edge asks for
  a CAPTCHA, the Windows GUI and the Android phone/TV app show the image inline
  and submit the answer through the new `login_captcha` command. A wrong answer
  returns a new image; "Use the browser instead" switches the same attempt to
  the browser flow. The TUI and CLI keep the browser fallback.
- **Resend the sign-in code.** The Android phone/TV code screen now offers
  **Send a new code** when Firefox Accounts emails a code, using the additive
  `login_2fa {resend:true}` command and the `code_sent` reply field. A code
  email that is rate-limited or lost no longer strands the sign-in.

### Fixed

- **Password sign-in no longer dead-ends at the OAuth token exchange.**
  Fastly hard-blocks the legacy `/oauth/token` route with an empty 406 that no
  CAPTCHA can clear. After the password and any code/TOTP step, Kumiho now
  asks the auth server for an authorization code at `/oauth/authorization`
  (Hawk + PKCE) and redeems it at the OAuth server's form endpoint, trying the
  api and oauth hosts. The legacy exchange is only a fallback, and a remaining
  hard block continues the same account in the browser flow.
- **The inline CAPTCHA covers the whole sign-in.** A challenge on the emailed
  code, authenticator code, unblock code, session-status check or token
  exchange now pauses for the image instead of returning
  `could not solve the anti-bot challenge`. A verified code is remembered, so
  retrying a failed token exchange does not consume or re-ask for it.

## [1.0.0] - 2026-11-13

### Added

- **Android self-update.** The phone/TV app checks GitHub at launch (at most
  once every 24 hours) and on demand in Settings, then offers a consented
  download of the ABI-matched APK. It verifies the release SHA-256 and the
  APK package/version before handing it to Android's installer; accounts and
  settings are kept. **Later** remembers the version, and debug builds keep
  the release-page fallback.

### Changed

- **Settings headers sit inside their section cards.** The Android phone
  Settings groups draw the primary-tinted icon and title at the top of the
  card, above a hairline, instead of floating above it, matching the Windows
  GUI. The account group is now a card too.

### Removed

- **Quota info removed from every client.** The phone and TV dashboards, the
  Windows GUI dashboard, the Android home-screen widget, the CLI
  `status`/`accounts` output and the TUI dashboard and account screens no
  longer show quota. The quota-poll setting is gone from the GUI, TUI and
  Android settings. Engine quota fields and protocol v1 stay unchanged for
  compatibility.

## [0.13.0] - 2026-11-12

### Changed

- **Account management lives in Settings.** The Windows GUI and the Android
  phone/TV app drop the separate Account destination; the account list
  (label/email, method, active marker, re-authentication warning), Add account,
  Use, Rename, Re-authenticate, Remove and the session-wide Sign out now sit at
  the top of Settings. Signing out keeps its confirmation dialog, and a
  signed-out session can still add an account through browser or password
  sign-in.
- **Quota UI removed.** Firefox no longer caps the VPN at 50 GB, so the
  entitlement card (email, UID, subscription, quota, bandwidth, token expiry),
  the per-row quota and the quota-rotation card are gone from the GUI and
  Android account surfaces. The engine and protocol still expose those fields
  to the CLI and TUI.
- **Locations simplified.** The Windows GUI, Android phone/TV, TUI and CLI
  drop favorite stars, the Favorites and Recent sections, Clear recents, the
  `--favorites`/`--recent` flags and the `*`/`~` markers. Locations keeps
  search, Refresh, Ping all, Fastest, the locked-row controls and real flags.
  The engine and protocol still expose favorites and recents for older
  clients.
- **Compact Locations search.** The Windows GUI and Android phone/TV replace
  the always-visible search box with a magnifying-glass action that expands
  and focuses the field. The TUI keeps its keyboard-only `/` filter.
- **Sectioned Settings headers.** The Windows GUI gives each of its four
  Settings groups a distinct header band, a hairline and a primary-tinted
  outline icon, and more space between the cards. Android phone and TV group
  headers gain matching primary-tinted icons.
- **Larger country flags.** Locations flags grow to 40×30 on the Windows GUI
  and Android phone and 48×36 on Android TV, with 24×18 flags in the summary
  and phone picker rows, so the leading flag fills more of each location card.
  The Android WebP assets are regenerated at their true 4:3 canvas, removing
  the transparent top and bottom bands that left a gap inside each flag
  border.

## [0.12.1] - 2026-11-12

### Fixed

- **Persian terminology is consistent across the GUI and Android.** Dashboard
  rates and totals use آپلود/دانلود, the session card says اتصال, and the theme
  and accent rows use تم/رنگ اصلی. The Persian sign-out copy now refers to a
  browser sign-in (ورود) instead of a session (نشست).
- **Persian popups stay localized.** Android account overflow menus and the
  connection options and More sheets re-provide the localized context, so their
  labels remain Persian when opened.
- **Android settings redraw after a language switch.** The theme and language
  segmented rows remount when the layout direction changes, so switching
  between Persian and English no longer leaves stale corners on the theme
  selector.

## [0.12.0] - 2026-11-11

The first published build of the language and RTL release.

Language and RTL: the Windows GUI and the Android phone/TV app now ship in
English and Persian, with a first-run choice and a full right-to-left layout.
The TUI, CLI and logs stay English.

### Added

- **Persian and English in the Windows GUI and Android.** The engine gains the
  `language` setting (`system`, `en` or `fa`, default `system`), shared through
  `settings_set` and `SettingsView`. Choose **System**, **English** or
  **فارسی** on the GUI/Android welcome step or in **Settings → Kumiho app →
  Language**; the change applies immediately without reconnecting or resetting
  setup. **System** resolves to Persian only when the OS UI language is
  Persian, and to English everywhere else.
- **Full RTL layout.** The GUI rail, navigation order, lists, dialogs,
  progress and directional icons mirror in Persian; the Android phone and TV
  shells mirror the bottom bar, rail, tabs, focus movement and dialogs. Flags,
  logos and the power glyph stay unmirrored. Persian bullets anchor to the
  inline start instead of the physical left.
- **Persian typography and values.** Vazirmatn 33.003 (four static weights) is
  bundled for Persian only — WOFF2 in the GUI and TTF on Android; English
  keeps the system font. Persian digits and Jalali dates are used in
  user-facing values, while IPs, ports, versions, hostnames, emails, logs and
  diagnostic facts stay Latin and bidi-isolated.
- **Localized system surfaces.** Android notification channels, the Quick
  Settings tile, both home-screen widgets and the Google TV channel follow the
  app language. The Windows tray menu, tooltip and first-close hint follow the
  GUI language.
- **`README.fa.md` and Persian screenshots.** A full RTL Persian README links
  back to the English source of truth and documents the Persian UI. The
  translation glossary and style guide live in `docs/translations/fa.md`.
- **Versioned release assets.** Primary downloads now carry the exact release
  tag (for example `Kumiho-v0.12.0-Windows-amd64.zip`). Stable aliases remain
  for `/releases/latest` and the README. `SHA256SUMS-v0.12.0` and
  `SHA256SUMS` have identical contents and cover both filename sets.

### Changed

- The GUI caches the last effective language in `gui.toml` for the first paint
  and reconciles it with the engine state. Android mirrors the choice in
  DataStore so the first composition and system surfaces start in the right
  language.
- Known errors show a Persian summary and action; unknown errors show the
  generic Persian summary and keep the raw English detail in a left-to-right
  details block.
- Language labels and actions are localized in Logs and Diagnostics; log
  lines, check titles and technical facts remain English.

### Fixed

- Mixed Persian/Latin connection and location lines no longer reorder or leave
  a separator at the wrong end.
- Persian byte sizes no longer show a trailing `.0`, and TV setup keeps the
  language picker visible above the consent copy.
- The TV rail now focuses the selected tab when a screen opens, instead of
  always focusing Home.
- **Android no longer closes while setup starts.** The localized root replaced
  the host context, so the setup flow's VPN and notification permission
  launchers lost their activity result owner and the app stopped right after
  `Starting the local engine…`. The root now restores the owner, and localized
  screens start activities on the host activity.

## [0.11.1] - 2026-11-10

### Fixed

- **Android blocked-region recovery is easier to reach.** A connect failure
  caused by HTTP 451 or an expired prepared pass now offers **Open guide**
  instead of a retry that cannot succeed. The guide respects the status bar
  and display cutout, and the relay token row keeps **Set**/**Replace** and
  **Clear** on the same line as the label.

## [0.11.0] - 2026-11-09

Blocked-region first run: sign in, prepare once, connect, and let Kumiho renew
its own control-plane access through the tunnel it just opened. Every client
gets the same reusable **Blocked region** guide.

### Added

- **A first run that survives HTTP 451.** The engine now classifies the five
  Mozilla control-plane hosts plus `accounts.firefox.com` without credentials
  (`region_check`). The guide leads with the recommended path — turn on another
  VPN, sign in, run **Prepare**, turn the other VPN off, connect — and keeps
  the Cloudflare relay as the fallback for password sign-in. Browser sign-in
  still needs another VPN or another device; the relay does not proxy the
  browser page.
- **`kumiho prepare`** fetches the server list, the account profile and a
  Guardian pass in one handoff and persists only the pass
  (`pass.json` beside `tokens.json`, mode 0600, account-bound). `--json`
  prints the same result without the token. `kumiho guide` prints the guide
  text. Prepare refuses while connected and tells the user to disconnect
  first.
- **A reusable Blocked region guide in all five clients.** The TUI opens it
  with Enter on the region notice or Settings → Region; the Windows GUI has a
  `#/blocked-region` screen opened by the onboarding consent preflight,
  Settings → Region and the dashboard notice; Android phone and TV share an
  in-app guide from setup, Settings → Region and the dashboard notice. The
  guide shows the six host results, the prepared-pass countdown that survives
  a restart, the other-VPN steps first, and the relay URL/token/Test controls
  second.
- **Tunnel-first control plane after connect.** While a live session exists,
  every control-plane request dials through Kumiho's own SOCKS5 listener, then
  falls back to the relay only after HTTP 451. Disconnected requests still go
  direct (then the relay), so a redial can fetch a fresh pass.
- **Cached passes cover reconnects and restarts.** Connect and redial reuse a
  prepared pass while more than 60 seconds remain instead of fetching a new
  one. Every successfully fetched pass is persisted, so an app restart inside
  the pass lifetime can connect again.
- **Doctor names the blocked hosts.** `kumiho doctor` probes the six hosts and
  reports HTTP 451 as a warning with the guide as remediation instead of
  failing with an opaque edge error.

### Changed

- A failed connect after a prepared pass now reports `bootstrap_required` with
  the guide's name; a user who never prepared keeps `region_blocked`.
- The setup wizard's step count is unchanged. The guide is a separate screen
  reached from the consent preflight, not a fifth step.

## [0.10.3] - 2026-11-09

### Fixed

- **A challenged password sign-in continues in the browser.** Mozilla's edge
  can reject the native password API with an anti-bot challenge, which used to
  stop sign-in on an error. Kumiho now abandons the password attempt and starts
  the existing browser flow for the same account; normal credential rejections
  still stay on the password form. If the browser cannot start, the real
  reason (an active tunnel, the five-account limit or an invalid email) is
  shown instead of the generic challenge message.

## [0.10.2] - 2026-11-06

### Fixed

- **Token refresh survives Mozilla's new edge block.** The legacy
  auth-server `/v1/oauth/token` route now answers with an empty `406` hard
  block (no challenge page) on both Firefox Accounts hosts, so an expired
  access token could not be renewed and the tunnel stayed down. Refresh now
  posts the OAuth server's standard form grant to
  `https://api.accounts.firefox.com/v1/token`, falls back to the oauth host
  only when that host is challenged, and the browser sign-in code exchange
  uses the same answering host.

## [0.10.1] - 2026-11-05

### Fixed

- **The home-screen widgets are true black on OLED.** Their fill used the
  raised surface-container step (`#101012`); OLED now uses the ladder's
  true-black step, while Light and Dark keep the existing card fill.

## [0.10.0] - 2026-11-05

Android polish: home-screen widgets, no IPv6 DNS stalls, a calmer keepalive
default and a second edge root anchor.

### Added

- **Android home-screen widgets.** A 1x1 connect toggle and a 2x1 status card
  share the Quick Settings tile's process-local state. The status card shows
  the state word plus `Country · N% left` when the engine reports a quota. Taps
  toggle the service or open the app; a missing VPN consent opens Android's
  dialog, and both widgets follow the stored Light/Dark/OLED palette and accent.
  Phone only.
- **GlobalSign Root R46 is anchored for edge dials.** The edge trust pool now
  carries Root E46 and Root R46, so Android TV images with an old CA store can
  complete the Fastly certificate chain. Both PEMs are pinned by fingerprint
  tests.

### Changed

- **The in-tunnel resolver answers `AAAA` queries empty.** It returns NOERROR
  with no records and does not resolve or cache the query, and `ANY` replies
  are stripped of `AAAA`. IPv6 stays blackholed; apps fall back to IPv4
  immediately instead of waiting for a failed IPv6 attempt.
- **`keepalive_profile` defaults to `slow` on every platform.** The 25 s ping
  timeout is now the built-in default; `standard` (10 s) remains available for
  reliable links and still applies on the next connect.

## [0.9.3] - 2026-11-03

A maintenance release: the TCP forwarding test no longer flakes in CI, and the
Android toolchain setup survives a truncated SDK download. No app behavior
changed.

### Fixed

- **The TCP forwarding test is deterministic.** The test queued its SYN before
  the netstack had enabled promiscuous mode and spoofing; the packet could be
  read and dropped inside that window, and CI then failed with
  `the TCP flow never reached the proxy dialer`. The SYN is now fed once the
  stack is ready, and a timeout logs the fed packet and everything the
  netstack wrote.
- **Android toolchain setup retries a corrupt download.** A truncated SDK
  package (`Error on ZipFile unknown archive`) failed the whole `android-tv`
  job before any test ran. Setup now drops the cached archive and retries the
  install up to three times.

## [0.9.2] - 2026-11-02

### Changed

- **New Kumiho artwork on every icon surface**: the Windows executable and tray
  icon, the Android launcher (adaptive, monochrome and TV) and the TV
  banner/channel logo now use the fox illustration.
- **Download links are platform badges**: the README table and the generated
  release notes, which now start with the download table, show one badge per
  file.

## [0.9.1] - 2026-11-01

Android Locations consistency: every server is now its own house card, the
selected row keeps a rounded highlight, and the TV list stops drawing nested
outlines.

### Changed

- **Android Locations rows are cards.** Each server is a surface-container card
  with a 1 dp hairline outline, a 12 dp radius and 8 dp between rows. The
  selected row keeps the primary tint and gains a matching outline plus the
  check mark; the Fastest row uses the same card, and its disabled state keeps
  the flag slot so the text does not jump.
- **Locations toolbar and headings match the rest of the app.** Refresh sits
  on the left and Ping all is an outlined button on the right; section headings
  use the Settings group-header scale and spacing.
- **Android TV Locations uses the same card language.** One rounded card per
  server with the primary tint and outline on the selected row, Material star
  and check icons, rounded summary and notice backgrounds, and no nested
  outline inside the card. The star remains a separate D-pad focus target.

## [0.9.0] - 2026-10-31

Region and location truth across every client: blocked-region handling with an
optional control-plane relay, the real server list behind Firefox's filters,
real-edge latency, Fastest, favorites and recents.

### Added

- **Control-plane relay for HTTP 451.** Kumiho reports a regional block
  honestly and retries a control-plane request exactly once through a
  user-operated HTTPS relay. A Cloudflare Worker template, `kumiho relay test`,
  a write-only token and a **Test relay** action ship on the CLI, TUI, Windows
  GUI, Android phone and Android TV. The relay never carries VPN traffic or the
  browser sign-in page.
- **Settings → Region on every client** with `allow_locked`, `relay_url`, the
  write-only `relay_token` (stored as `relay.token` beside `tokens.json`), and
  Test relay.
- **Server-list truth.** The engine evaluates the Firefox version and the
  JEXL subset Mozilla uses (`versionCompare`, `env.country`), honors
  `filter_expression`, fails open on an unknown expression, and hides `locked`
  records until **Show locked locations** / `allow_locked` reveals them with a
  badge.
- **Real-edge Ping all.** Each candidate is measured through a temporary edge
  session (4 concurrent, 10 s each), cached for 30 minutes, and the run ends on
  a `ping_done` event instead of a timer. Hidden locked servers are never
  probed.
- **Fastest, Favorites and Recent** pinned above the flat list in the TUI, GUI,
  Android phone and Android TV. Favorites survive server rotation through a
  `{country, city, server}` ref, recents cap at five and Clear recents sits in
  the Recent header.
- **CLI parity:** `kumiho locations --favorites`, `--recent`, the new
  `kumiho settings get/set/reset` commands, `kumiho connect --fastest`, and
  `kumiho relay test`.

### Changed

- **Ping all is slower and truthful.** The old direct TCP probes and fixed
  completion windows are gone. Clients follow `ping_done`; a run can take
  longer because every candidate opens a real edge path.
- **`kumiho locations --json` now prints the complete `LocationsResult`**
  object (`countries`, `favorites`, `recents`, `latency`, `allow_locked`)
  instead of only the raw countries array. Scripts that read the top-level
  array must read `.countries`.
- **Locations order** keeps Fastest, Favorites and Recent pinned; only the full
  list switches to speed order, and a refresh restores country order while
  reloading fresh cached RTTs.
- **Settings rows** now include the Region group, and the TUI, GUI, Android
  phone and Android TV catalogs gained the same four controls.

### Fixed

- **Browser sign-in completes in Chrome, Brave and Firefox.** Mozilla's page
  loaded and accepted the account, but the final redirect never reached the
  app. Firefox Desktop's client (`5882386c6d801776`) delivers its registered
  `urn:` redirect only through Firefox's in-process WebChannel; Chromium blocks
  that navigation silently, and FxA's content server also rejects the URN as a
  `redirect_uri` parameter (**Bad Request: Invalid Query Parameters**). Browser
  sign-in now uses the public Firefox for Android OAuth client
  (`a2270f727f45f648`) with its registered HTTPS success page. After sign-in
  the browser lands on `accounts.firefox.com/oauth/success/...`, where the
  complete URL can be copied; the Android WebView intercepts the same URL.
  Tokens record their issuing OAuth client, so browser and password accounts
  refresh correctly. Password sign-in is unchanged.

## [0.8.3] - 2026-10-31

### Fixed

- **Signing in works again when Fastly blocks the Mozilla VPN client name.**
  Fastly's Firefox Accounts edge now answers the `MozillaVPN` User-Agent with
  an empty HTTP 406 on `/v1/oauth/token` and `/v1/token`, which no solved
  challenge can clear — the account email arrived but the app reported "could
  not solve the anti-bot challenge". FxA requests now send desktop Firefox's
  User-Agent (the identity Firefox's built-in VPN uses); Guardian and Remote
  Settings keep the Mozilla VPN one, which Guardian still requires.

## [0.8.2] - 2026-10-30

### Fixed

- **The Android bottom bar no longer wraps a label on narrow phones.** The five
  destinations shared the bar's width, so on a narrower phone — or with larger
  system text — "Locations" broke its last letter onto a second line. The bar
  now measures its widest label and moves **Settings**, then **Account**, into
  the **More** sheet as the width runs out; More stays marked while one of
  those pages is open, and the navigation rail still shows all five.

### Changed

- The Android default version is now `0.8.2` (versionCode 802); release builds
  still take the tag version.

## [0.8.1] - 2026-10-30

### Fixed

- **The Android keyboard no longer blanks the page.** The shell and the setup
  flow padded their bars by the keyboard inset while Locations, Account and
  setup also padded for it, so opening the keyboard collapsed the content to
  the background. Bars now ignore the keyboard inset and each screen pads once,
  keeping Locations search, the Account email/password form and setup sign-in
  in view above the keyboard.

### Changed

- The Android default version is now `0.8.1` (versionCode 801); release builds
  still take the tag version.

## [0.8.0] - 2026-10-30

Locations across every client, settings polish, reliable update checks and
stable release downloads.

### Added

- **Flat locations lists** on Android phone, Android TV, the Windows GUI and
  the TUI. Servers are one list ordered Recommended, country, city and
  hostname; country and city header rows, carets and expand/collapse controls
  are gone. Search, Ping all and deferred speed ordering work the same way on
  every client.
- **Real 4:3 country flags** in Android location lists and pickers and in the
  Windows GUI. Recommended uses a star and an unknown country code a globe;
  the TUI keeps country-flag emoji.
- **One-command Linux install** through `scripts/install-release.sh`. It
  resolves the newest published release (prereleases included), verifies the
  asset against `SHA256SUMS` and runs the bundled `install.sh`;
  `--version vX.Y.Z` pins a release and `uninstall`/`--purge` are forwarded.
- **Stable release downloads**: version-free asset names, generated release
  notes with a download table, and full releases from v0.8.0 so
  `/releases/latest/download/...` resolves.
- Android phone and TV screenshots in the README.

### Changed

- **Settings use card surfaces** on Android phone, Android TV and the Windows
  GUI, matching Account and Home. TUI settings keep their section headings.
- **Battery optimisation has semantic colours**: green Unrestricted, amber
  Optimized, red Restricted and grey Unknown, with the text label kept. An
  overridden settings value is neutral rather than yellow.
- **The Android account list returns to the top** when password sign-in or
  adding an account opens the form, so the email field is visible immediately.
- **Update checks read the GitHub release list**, skip drafts and include
  prereleases. This fixes check-for-update on Android phone/TV and the
  Windows GUI.
- **README is end-user focused**: download table, screenshots, install steps
  and the latest release notes are near the top; development material moved
  to `docs/development.md`.
- The Android default version is now `0.8.0` (versionCode 800); release builds
  still take the tag version.

### Fixed

- **Check for updates returned HTTP 404** because every v0.x release is a
  prerelease and `/releases/latest` had no full release to return.
- **Diagnostics cards** have the standard gap below the VPN service card.
- **Android location rows** use the server that will actually be connected
  rather than a stale tree node.

### Known issue

- **Browser sign-in still fails** when adding an account: Mozilla returns
  **Bad Request: Invalid Query Parameters** and the app cannot receive the
  redirect. Password sign-in works. The fix is planned for the next release.

## [0.7.2] - 2026-10-30

Android TV setup and connected-test fixes.

### Fixed

- **TV setup layout**: the side column used `fillMaxSize` in a `Row`, so it took
  the whole width and left the consent and sign-in content at zero width. Both
  halves now share the row, and the step pane resets to the top when the step
  changes so the focus request does not hide the heading.
- **TV connected suite**: request initial focus on the UI thread, expand the
  dashboard picker before selecting a city, use a non-active phase when testing
  connect from the options page, and scroll the setup controls into view before
  clicking.

### Changed

- CI uploads connected-test reports on failure and retries a transient gomobile
  module fetch.
- The Android default version is now `0.7.2` (versionCode 702); release builds
  still take the tag version.

## [0.7.1] - 2026-10-30

Password sign-in recovery when Mozilla's edge hard-blocks the primary Firefox
Accounts host, plus hardened terminal sign-in input.

### Added

- `KUMIHO_CONTROL_ENDPOINT` relocates the Windows control pipe so a
  development daemon can run beside the installed service.

### Fixed

- **Sibling FxA host for a hard block**: Fastly can answer
  `POST api.accounts.firefox.com/v1/account/login` with an empty `406` that no
  solved challenge can clear. The shared engine now probes
  `oauth.accounts.firefox.com/v1` (the same auth server) before spending a
  solve, gives each challenged host one solve, and retries once after a
  dropped connection on the sibling. The daemon, CLI, TUI, Windows GUI and
  Android app all inherit the fix.
- **Control characters in sign-in input**: Windows terminals deliver IME
  composition and unmapped keys as zero runes. The TUI now drops control
  characters from the email, password and 2FA fields, trims the email before
  submitting, and the engine rejects control characters or inner whitespace
  with **enter a valid email address** instead of forwarding a body FxA
  rejects with errno 107.

### Changed

- The Android default version is now `0.7.1` (versionCode 701); release builds
  still take the tag version.

## [0.7.0] - 2026-10-28

Android TV and Google TV support. The Android app now ships one APK for phones
and televisions and switches to a ten-foot Compose for TV shell when it detects
a television.

### Added

- **Android TV shell** with a left rail, focus surfaces, overscan-safe layout
  and remote-only navigation for Home, Locations, Account and Settings; Logs
  and Diagnostics are under More.
- **Full TV parity** for the four-step setup and in-app Firefox Accounts
  WebView, the dashboard and connect options, the location tree, the
  five-account surface, all 21 Settings rows and their dialogs, split
  tunneling, Logs and Diagnostics.
- **TV launcher presence**: `LEANBACK_LAUNCHER`, a 320×180 banner, a 160×160
  TV icon and a best-effort Google TV preview channel with **Open Kumiho** and
  **Connect** cards (`kumiho://tv/open`, `kumiho://tv/connect`).
- **TV tests and CI**: a Google TV AVD, `make android-tv-emulator-test`, TV
  connected coverage, screenshot capture and a separate `android-tv` CI job.

### Changed

- The Android default version is now `0.7.0` (versionCode 700). Debug builds
  remain `dev.benyamin.kumiho.debug`.

### Notes

- The channel is app-owned and launcher-controlled; some launchers hide it
  until the app has been opened once.
- Physical Sony X90L acceptance of the TV shell and the watchdog redial step
  is still pending.

## 0.6.1 - shipped inside v0.7.0

No separate v0.6.1 tag exists; these changes are part of the published v0.7.0
release.

Direct Firefox Accounts OAuth replaces the v0.6.0 browser sign-in. Browser
accounts now carry ordinary FxA access and refresh tokens, refresh like a
password login, and complete in an in-app Android WebView or through a pasted
redirect URL on desktop. Old opaque browser accounts are removed.

### Added

- **Direct FxA OAuth** with PKCE S256, `state`, `access_type=offline`, the
  existing Firefox client and the `profile https://identity.mozilla.com/apps/vpn`
  scope. The profile endpoint supplies the UID/email, and browser tokens use
  the same refresh path as password sign-in.
- **Android full-screen WebView** titled **Mozilla account** that intercepts
  the `urn:ietf:wg:oauth:2.0:oob:oauth-redirect-webchannel` redirect. The
  waiting card offers **Open again**, **Paste redirect URL instead**
  (**Redirect URL** → **Continue**), **Use password** and **Cancel**. If the
  WebView cannot be created, the URL opens in a Custom Tab with the paste
  field visible; a page-load failure shows the in-app error overlay.
- **Desktop redirect-URL paste** in the CLI, TUI and Windows GUI. Mozilla's
  “can't open this address” page is expected; the complete address-bar URL is
  pasted back, so there is no loopback listener and the browser may run on
  another machine.
- **Best-effort sign-out revocation** of every stored FxA refresh token, with
  local sign-out always completing, plus Android WebView cookie clearing.

### Changed

- Browser accounts use `MethodBrowser` with `Account.FxA` tokens and a durable
  top-level `reauth_required` flag; a permanent refresh rejection keeps the
  account listed for a fresh browser sign-in.
- Re-authentication requires the stored email; a different account is rejected
  and its new tokens are discarded. Adding a matching email replaces tokens and
  preserves the label.
- Browser flows expire after ten minutes. `LoginCompletePayload` gains
  `redirect_url`; `code` remains for protocol shape but the browser flow
  rejects it.
- Sign-out confirmation discloses the Mozilla revocation attempt and that
  local sign-out still completes offline.

### Removed

- The v0.6.0 Mozilla VPN browser login/verify exchange, opaque browser token,
  `internal/webauth`, Android Custom Tabs as the primary browser path, the
  `mozilla-vpn://login/success` manifest filter and deep-link parser, and the
  browser-token activation recovery path.
- Legacy opaque browser accounts are deleted on engine start with the notice
  **“Old browser sign-in removed. Add your Firefox account again.”** Password
  accounts and local settings are untouched.

### Security

- PKCE and `state` are mandatory; the full redirect URL is validated and never
  logged or persisted, and tokens stay in the 0600 (Android no-backup) account
  file. The Android WebView keeps only `accounts.firefox.com` in the main
  frame, opens other HTTPS links externally and blocks non-HTTPS navigation.
- Browser sign-in and account rotation remain a documented ToS gray area; see
  PLAN.md §13.

## [0.6.0] - 2026-10-24

Browser sign-in, up to five accounts, rotation and quota polling across the
daemon, CLI, TUI, Windows GUI and Android.

### Added

- **Browser sign-in** on Linux, Windows and Android: Mozilla's Firefox Accounts
  page handles captcha, TOTP and unblock codes, then returns through a one-shot
  loopback PKCE callback. `kumiho login --browser [--no-open]` supports headless
  shells; the CLI, TUI, GUI and Android app poll the daemon-owned flow.
- **Password fallback** with email 2FA, TOTP and unblock codes, including on a
  headless terminal. Passwords are never stored.
- **Up to five accounts** with labels, an active marker, method, quota and a
  durable browser re-authentication warning. The CLI (`kumiho accounts`), TUI
  Account screen, Windows GUI and Android app can add, use, rename, remove and
  re-authenticate accounts; the `accounts_update` IPC command exposes labels to
  clients.
- **Account rotation** (`account_rotation`, opt-in, off by default): before
  connect, an active account below `rotation_threshold` (default 10%,
  range 1–50) is replaced by the best eligible account, preferring higher
  remaining quota and then the least recently used one. Expired or
  sign-in-required accounts are skipped with a notice; connect fails only when
  every account is unusable. Rotation never runs mid-session.
- **Quota polling** while connected at `quota_poll_minutes` (default 15), with
  exponential backoff to a 30-minute cap and no tunnel teardown on failure.
- **`accounts.json` v2** stores the account set, labels, active id and last
  method atomically (0600 on Unix, the protected data directory on Windows).
  Legacy `tokens.json` is migrated and kept as a synchronized rollback copy
  until logout.
- Android browser sign-in uses AndroidX Custom Tabs and a loopback-only
  cleartext exception; the account list, re-authentication and rotation card
  mirror the desktop clients, and the two rotation settings appear in
  Settings → Connection.

### Changed

- Signing in while another account is active now adds or switches that account
  on completion instead of refusing with "already signed in".
- `quota_poll_minutes` now polls quota while connected instead of only being
  read at connect.
- Global logout clears every account and both token files; removing a single
  account preserves the other sessions.
- Android Settings grows to 21 catalog rows (19 engine rows plus the two
  Android-owned read-only Always-on/lockdown rows).

### Security

- Browser sign-in uses PKCE, keeps the verifier in daemon memory, accepts one
  callback on a random `127.0.0.1` port and times out after five minutes. The
  callback URL carries no state or bearer token, and Kumiho never automates
  captcha or stores a password.
- Account rotation and browser sign-in remain a documented ToS gray area; see
  `PLAN.md` §13.

## [0.5.2] - 2026-10-23

Android: keep LAN connections alive across a VPN transition and rework
Locations to one level.

### Added

- **Keep connections outside the tunnel** on Android: an opt-in setting in
  Settings → Kumiho app that marks the VPN bypassable, so LAN and other
  route-excluded connections — for example an open SSH session to a local
  host — stay open when Kumiho connects or disconnects. It is off by default,
  applies on the next connect, and Android lockdown still overrides it.

### Changed

- Android builds default to version `0.5.2` (`versionCode` 502).
- Android Locations is now one expandable level: countries open directly to
  their servers, the city name moves into each server row, the
  `X visible · Y total` helper and the separate `Test speed` action are gone,
  and a single **Ping all** still measures the whole list.
- Android country rows show their best latency and server count, and the list
  re-sorts live by measured speed while **Ping all** runs: measured countries
  first, ascending, with **Recommended** pinned and unmeasured or timed-out
  entries keeping their original order.

### Fixed

- Android no longer destroys every live TCP socket of VPN-routed apps on a
  connect or disconnect when **Keep connections outside the tunnel** is on.
  Connections carried through the tunnel still drop on a transition because
  their exit IP changes; only LAN and other route-excluded connections
  survive.

### Notes

- Android-only: no engine, IPC, daemon, mobile-facade or desktop change; the
  DataStore key is absent (Off) on existing installs.
- The Android list now shows one expansion level and sorts by measured speed;
  the desktop trees keep country → city → server. Latency is session-local and
  never persisted.

## [0.5.1] - 2026-10-22

Locations polish across every client.

### Added

- Country-flag emoji on the Android Locations list, the Android connect-sheet
  country picker and current-selection summary, the Windows GUI locations tree
  and dashboard location select, and the TUI locations tree. Recommended,
  cities and servers stay unprefixed.
- **Ping all** on Android, the Windows GUI and the TUI: one action probes every
  usable, non-quarantined server in the loaded list, deduped by `host:port` and
  ignoring the filter and expansion. Test speed still probes only the visible
  rows, and the run window scales with the target count.
- **Expand all / Collapse all** on Android and the Windows GUI, plus `x` in the
  TUI: one toggle over both country and city expansion, disabled while a filter
  is active.

### Changed

- Android builds default to version `0.5.1` (`versionCode` 501).
- README, the user and build guides, and the committed GUI/TUI screenshots
  document and show the new locations controls.

### Notes

- No engine, IPC, daemon or mobile-facade change: Ping all reuses the existing
  `ping` command and `ping_result` stream, and protocol v1 is unchanged.

## [0.5.0] - 2026-10-22

The Android client. The desktop daemon, CLI, TUI, GUI and control protocol are
unchanged from v0.4.1; the engine and all clients share one version from this
release.

### Added

- A native Android app (sideload only, Android 8.0/API 26+, `arm64-v8a` and
  `armeabi-v7a`) with the Go engine embedded in-process through a gomobile
  AAR: a four-step setup (consent, native Firefox Accounts sign-in with 2FA
  and email-link flows, VPN/notification permissions, Always-on guidance), a
  dashboard with connect options and live status, the country/city locations
  tree with filter and 24-way speed test, and all 19 settings rows (17 engine
  settings plus the read-only Always-on/lockdown rows) with per-setting
  overrides and reset.
- An Android `VpnService` that owns the tunnel: full-tunnel routing with
  `allow_lan`/CIDR exclusions (API 33+ `excludeRoute`, API 26–32 complement
  routes, DNS host carve-out, 256-prefix cap), IPv6 captured and blackholed,
  watchdog recovery that keeps the interface, and a foreground service.
- Split tunneling with Off/Exclude/Include modes, a launchable/system app
  picker with search, Kumiho always outside its own tunnel, and the next-connect
  apply rule.
- Android account, logs (2000-line console with level/search/Follow/Clear and
  FileProvider sharing), diagnostics (Android facts plus the Go doctor,
  split-mode card and reset local state) and a local crash log replayed into
  the engine log.
- A rich status notification (state · location, uptime, up/down totals,
  Disconnect/Open and no Connect), a separate alerts channel, and a Quick
  Settings tile that connects the saved selection or disconnects (never
  proxy-only) with API 29+ subtitles.
- Proxy-only mode that starts the loopback SOCKS5 (and optional HTTP) proxy
  without a VPN interface or VPN consent, with the device-wide loopback
  warning, and read-only Always-on/lockdown rows that link to Android's VPN
  settings (the engine's desktop `kill_switch`/`autoconnect` are never used).
- `make android-setup`, `make android-aar`, `make android-aar-emulator` and
  `scripts/android-setup.sh`/`android-env.sh`/`android-build-aar.sh`;
  Gradle wrapper 9.6.0, JDK 17, SDK 36 + 37.2, NDK 28.2 and a pinned
  gomobile, with release ABI splits and 16 KB page alignment checks.

### Changed

- One shared version across the Go engine and the Android app
  (`0.5.0`, `versionCode` 500).

### Fixed

- Android answers the tunnel's DNS inside the userspace packet stack instead
  of binding the unprivileged port 53; the `VpnService` advertises the routed
  `10.8.0.1` resolver and the engine resolves it through the tunnel's strict
  DoH chain.

### Documentation

- [docs/android.md](docs/android.md) — the Android user guide.
- [docs/android-testing.md](docs/android-testing.md) — build, test, signing
  and the physical acceptance checklist.
- README, AGENTS, NOTICE and the changelog cover the new target.

### Release status

The Android app's unit, lint, assemble and emulator suites pass. Physical
first-connect/DNS/browsing/exit-IP acceptance passed on a Galaxy S25 FE; the
remaining checklist items are user-accepted exceptions, so this is a partial
acceptance rather than a full pass. The signed `v0.5.0` release was published
on 2026-10-22 with three Android APKs and `SHA256SUMS`; the signing key and
GitHub Actions secrets remain user-owned. See
[docs/android-testing.md](docs/android-testing.md).

## [0.4.1] - 2026-10-21

Test-only patch: the Windows test job now matches the platform's file-mode
behavior. The shipped runtime is unchanged from v0.4.0.

### Fixed

- The server-list cache tests no longer assert Unix `0600` permission bits on
  Windows, where `os.Stat` reports `0666`; payload and atomic-overwrite checks
  still run on every platform.

## [0.4.0] - 2026-10-20

Backend parity with the FoxyVPN releases after the one we ported: strict DoH
with endpoint failover, anti-censorship controls, a working upstream proxy and
a local HTTP proxy, and the settings for all of it across the TUI and GUI.

### Added

- In-tunnel DNS failover: a query tries the configured provider (or a custom
  `dns_upstream`), then Cloudflare `1.1.1.1`, then Quad9 `9.9.9.9`, with a
  failing endpoint suppressed for 30 minutes and no plaintext DNS fallback —
  when the whole chain fails the query answers SERVFAIL.
- A server-list cache in the state directory: a successful fetch is written
  atomically (`serverlist.json`, mode 0600) and served when a later fetch
  fails, including the first fetch after a daemon restart. A corrupt cache is
  discarded with a warning and never blocks a connect that could otherwise
  proceed.
- A Fastly anti-bot challenge solver for the Firefox Accounts and Guardian
  control planes: with `solve_challenges=on` (the default) a challenge page is
  answered and its cookies are installed in a shared jar, including the
  related origins, so the request can be retried. A captcha or an exhausted
  budget produces a clear error instead of a silent hang; `solve_challenges=off`
  turns solving off.
- TLS ClientHello fragmentation for the edge and control-plane handshakes:
  `tls_split=off` (default), `first-byte` writes the first byte of the record
  separately, and `sni` splits around the first hostname byte. ClientHello
  contents are unchanged; the record is split across two TCP writes, and the
  split applies per connection, so a new value takes effect on the next dial.
- A functional `upstream_proxy`: the edge dial can go through a SOCKS5,
  SOCKS5h or HTTP proxy with optional credentials (`socks5://`, `socks5h://`
  or `http://`), hands the edge hostname to the proxy unresolved so there is
  no local DNS lookup, and composes with `edge_address` pinning. Only the edge
  dial uses the hop; control-plane, DoH and bootstrap traffic stay direct.
- A local HTTP proxy alongside SOCKS5: when `http_proxy=on`, a loopback
  listener on `http_proxy_port` (default `8080`) accepts `CONNECT` and
  absolute-form plain HTTP through the same tunnel, with the same local-target
  refusals as SOCKS. It starts and stops with the SOCKS listener.
- DNS over SOCKS5 `UDP ASSOCIATE`: DNS-only datagrams are relayed through the
  same in-tunnel DoH chain, so proxy-only mode can answer DNS without the TUN
  listener. Non-DNS and foreign datagrams are dropped.
- `keepalive_profile=standard|slow` for slow links: the standard profile times
  out an unanswered keepalive after 10 s, the slow profile after 25 s.
- The five new runtime settings (`tls_split`, `http_proxy`, `http_proxy_port`,
  `solve_challenges`, `keepalive_profile`) in `config.toml`, `state.json`
  overrides and the control protocol, in the TUI settings screen (now
  scrollable) and in the Windows GUI.

### Changed

- DNS inside the tunnel is strict DoH: the plaintext TCP/UDP 53 fallback is
  gone, and `doh_provider=off` without a custom `dns_upstream` disables
  in-tunnel DNS (every query answers SERVFAIL) instead of falling back to
  plaintext. The outside-the-tunnel bootstrap path keeps its TCP:53 fallback.
- Documentation now matches the service: the Fastly edge accepts TCP 80 and
  443 only (CONNECT to 53, 853 and 444 is refused), DNS is described as DoH
  only, and the Windows acceptance checklist covers restoring DoH and
  reconnecting afterwards.

### Fixed

- Guardian entitlement challenges are retried up to five times, with the
  solver when it is enabled, before failing — matching the FxA challenge loop.
- Signing out now wipes the account and usage view (quota, exit IP and
  country, pass, totals and rates), and an in-flight pass renewal or redial
  can no longer resurrect that state after teardown.
- `upstream_proxy` is now actually used by the edge dialer instead of being
  validated and stored but ignored.

## [0.3.0] - 2026-10-17

The Windows 11 desktop app: a WebView2 GUI, its installer integration and the
release/CI packaging for it.

### Added

- Windows 11 desktop app `kumiho-gui.exe`: a native shell that renders the UI
  with the Microsoft Edge WebView2 Runtime, owns the tray icon and window, and
  talks to the same daemon over the same local control protocol — the daemon
  still does all the tunnel work and the app runs per logged-in user.
- Six screens: Dashboard (connect with per-connect options, live status),
  Locations (filter and speed test), Settings (theme, accent, start
  at login, and the daemon's settings with per-setting overrides), Account,
  Logs (level filter, follow, search, export) and Diagnostics (`kumiho doctor`
  checks, service start/stop and cleanup, the last two via UAC).
- Five-step first-run wizard: consent, Firefox Accounts sign-in, health check,
  autoconnect and finish.
- Tray and lifecycle: connect/disconnect and location menus, close hides to
  the tray, quit from the tray, start at login hidden, single-instance focus,
  and a remembered window size and position.
- `kumiho gui` launcher for the app (Windows; on other platforms it points at
  the TUI).
- Installer: `install.ps1` (and a new double-click `install.cmd`) install the
  GUI beside the CLI, add a Start Menu shortcut and a per-user login entry, and
  grant the installing user access to the daemon's control pipe so the app
  works without a re-login; `-Uninstall` removes the shortcut, login entry and
  pipe access.
- Release/CI: `v*` zips now ship `kumiho-gui.exe` beside `kumiho.exe` and
  `wintun.dll` (the WebView2 loader is embedded, so no new runtime file is
  needed), `SHA256SUMS` covers it, and the Windows CI job version-smokes the
  GUI.
- Docs: `docs/gui.md` user guide and a v0.3.0 GUI section in
  `docs/windows-testing.md`.

### Changed

- The Windows GUI is rebuilt on web technologies: hand-written HTML/CSS/JS
  embedded in the binary, with the palette (Light/Dark/OLED, six accents,
  default blue) computed in Go and the system UI font (Segoe UI Variable on
  Windows 11) used throughout. It replaces the earlier native-toolkit GUI,
  which never shipped.
- A dev-only web harness serves the real UI assets on `0.0.0.0:7407` against a
  mock daemon for local work (override the port with `KUMIHO_GUI_WEB_PORT`);
  neither the harness nor the probe tool ships in a release.

### Fixed

- Toggling `kill_switch` on a live tunnel no longer reports success when the
  network policy re-apply fails: the change returns an error and the persisted
  override is rolled back, so the UI never shows a kill switch that is not
  actually enforced.

## [0.2.0] - 2026-10-14

Windows 11 client, multiplatform core and hygiene fixes. Verified on real
Windows 11 amd64 hardware (install, Windows service, doctor, `kumiho version`
and the TUI full tunnel); see
[docs/windows-testing.md](docs/windows-testing.md) for the checklist.

### Added

- Windows 11 amd64 support: one `kumiho.exe` serves the service, CLI and TUI.
- Full tunnel on Windows: Wintun adapter `foxy0` (10.8.0.2/32, MTU 8500),
  bypass routes for Tailscale/exclude-CIDR/LAN traffic, default routes with
  the tunnel winning the metric race, exit check and an IPv6 blackhole.
- Windows service `kumiho`: installs via `install.ps1` as LocalSystem with
  automatic start, crash recovery (restart after 5 s, 30 s, 60 s),
  autoconnect (default on, remembers the last state), and clean
  `-Uninstall [-Purge]`.
- Named-pipe control transport `\\.\pipe\kumiho\control` over `go-winio`
  (byte-mode, newline JSON v1) with an ACL for LocalSystem, Administrators
  and the local `kumiho` group; `shutdown` is administrators-only.
- Windows DNS parity: adapter-scoped resolver at `10.8.0.2`, DoH through the
  tunnel with TCP:53 fallback, custom `doh_provider`/`dns_upstream`, no
  system-wide settings touched.
- Windows kill switch: dynamic WFP filters with loopback/service/tunnel/DHCP/
  DNS/LAN/exclude-CIDR permits, cleanup on start and stop, and the crash
  caveat documented and mitigated by service recovery.
- Windows link watching (IP Helper notifications with polling fallback) and
  default-route probing (`GetIpForwardTable2`).
- Windows doctor/cleanup checks: service, `wintun.dll`, Base Filtering
  Engine, control pipe, `foxy0` adapter, adapter DNS, physical default route,
  elevation; `kumiho cleanup` also removes a crashed run's adapter and
  default routes.
- Release workflow: `v*` tags build linux/amd64, linux/arm64 and
  windows/amd64 zips (binary, `wintun.dll`, `install.sh`/`install.ps1`,
  systemd units, licenses) with `SHA256SUMS` and a GitHub release.
- `third_party/wintun/`: signed Wintun 0.14.1 amd64 DLL, Prebuilt Binaries
  license and checksums, committed for hermetic builds.
- Docs: `AGENTS.md`, `CHANGELOG.md`, `docs/windows-testing.md`, Windows
  content throughout README/docs, and the wintun license note in `NOTICE`.

### Changed

- Multiplatform core (ships in this version): the engine moved to
  `internal/engine` behind the `internal/platform.Provider` seam, with a real
  Windows provider, a per-platform IPC transport seam and OS-aware
  config/state/tokens paths.
- CI: actions on current majors (checkout v6, setup-go v7); new
  `windows-latest` job (vet, tests, build, version smoke, `install.ps1` parse
  check); the build job cross-compiles Windows and Android.

### Fixed

- `internal/dns`: data race between server Start and Stop.
- `kumiho doctor` on Windows no longer lists the nine Linux-only checks as
  `SKIP`; they are dropped from the report off Linux.
- Release binaries now stamp `Commit` and `Date` as well as `Version`, so
  `kumiho version` no longer prints `commit unknown, built unknown`.
- Android/unsupported providers: fall back to the temp directory when
  `os.UserConfigDir` fails; platform `doc.go` files stay untagged so
  `go build ./...` sees them.
- TUI: fall back when the per-user config directory is unavailable.
- Stale comments and wording in the engine and IPC packages.

## [0.1.0] - 2026-10-08

Initial release: a working Linux client (Ubuntu 24.04 amd64/arm64).

### Added

- Daemon + TUI/CLI over a Unix socket, with Firefox Accounts login (2FA
  aware), Guardian entitlement and proxy pass, and the Mozilla server list
  with ping.
- HTTP/2 CONNECT tunnel to Mozilla's Fastly edge with a local SOCKS5 server;
  TCP + DNS only (non-DNS UDP is dropped on purpose).
- Full-tunnel networking: TUN device + tun2socks, policy routing that leaves
  existing SSH/Tailscale sessions alone, optional nftables kill switch,
  per-link DNS through systemd-resolved, and IPv6 blackholing.
- Watchdog with edge rotation and failover, pass renewal, runtime settings,
  log viewer, account screen, and `kumiho doctor`/`kumiho cleanup`.
- systemd install (`install.sh`) with a polkit rule, `kumiho` group access
  and autoconnect on boot.

[Unreleased]: https://github.com/benyamin-git/kumiho/compare/v1.9.0...HEAD
[1.9.0]: https://github.com/benyamin-git/kumiho/releases/tag/v1.9.0
[1.8.7]: https://github.com/benyamin-git/kumiho/releases/tag/v1.8.7
[1.8.6]: https://github.com/benyamin-git/kumiho/releases/tag/v1.8.6
[1.8.5]: https://github.com/benyamin-git/kumiho/releases/tag/v1.8.5
[1.8.4]: https://github.com/benyamin-git/kumiho/releases/tag/v1.8.4
[1.8.3]: https://github.com/benyamin-git/kumiho/releases/tag/v1.8.3
[1.8.2]: https://github.com/benyamin-git/kumiho/releases/tag/v1.8.2
[1.8.1]: https://github.com/benyamin-git/kumiho/releases/tag/v1.8.1
[1.8.0]: https://github.com/benyamin-git/kumiho/releases/tag/v1.8.0
[1.7.2]: https://github.com/benyamin-git/kumiho/releases/tag/v1.7.2
[1.7.1]: https://github.com/benyamin-git/kumiho/releases/tag/v1.7.1
[1.7.0]: https://github.com/benyamin-git/kumiho/releases/tag/v1.7.0
[1.6.1]: https://github.com/benyamin-git/kumiho/releases/tag/v1.6.1
[1.6.0]: https://github.com/benyamin-git/kumiho/releases/tag/v1.6.0
[1.5.1]: https://github.com/benyamin-git/kumiho/releases/tag/v1.5.1
[1.5.0]: https://github.com/benyamin-git/kumiho/releases/tag/v1.5.0
[1.4.1]: https://github.com/benyamin-git/kumiho/releases/tag/v1.4.1
[1.4.0]: https://github.com/benyamin-git/kumiho/releases/tag/v1.4.0
[1.3.0]: https://github.com/benyamin-git/kumiho/releases/tag/v1.3.0
[1.2.0]: https://github.com/benyamin-git/kumiho/releases/tag/v1.2.0
[1.1.1]: https://github.com/benyamin-git/kumiho/releases/tag/v1.1.1
[1.1.0]: https://github.com/benyamin-git/kumiho/releases/tag/v1.1.0
[1.0.0]: https://github.com/benyamin-git/kumiho/releases/tag/v1.0.0
[0.13.0]: https://github.com/benyamin-git/kumiho/releases/tag/v0.13.0
[0.12.1]: https://github.com/benyamin-git/kumiho/releases/tag/v0.12.1
[0.12.0]: https://github.com/benyamin-git/kumiho/releases/tag/v0.12.0
[0.11.1]: https://github.com/benyamin-git/kumiho/releases/tag/v0.11.1
[0.11.0]: https://github.com/benyamin-git/kumiho/releases/tag/v0.11.0
[0.10.3]: https://github.com/benyamin-git/kumiho/releases/tag/v0.10.3
[0.10.2]: https://github.com/benyamin-git/kumiho/releases/tag/v0.10.2
[0.10.1]: https://github.com/benyamin-git/kumiho/releases/tag/v0.10.1
[0.10.0]: https://github.com/benyamin-git/kumiho/releases/tag/v0.10.0
[0.9.3]: https://github.com/benyamin-git/kumiho/releases/tag/v0.9.3
[0.9.2]: https://github.com/benyamin-git/kumiho/releases/tag/v0.9.2
[0.9.1]: https://github.com/benyamin-git/kumiho/releases/tag/v0.9.1
[0.9.0]: https://github.com/benyamin-git/kumiho/releases/tag/v0.9.0
[0.8.3]: https://github.com/benyamin-git/kumiho/releases/tag/v0.8.3
[0.8.2]: https://github.com/benyamin-git/kumiho/releases/tag/v0.8.2
[0.8.1]: https://github.com/benyamin-git/kumiho/releases/tag/v0.8.1
[0.8.0]: https://github.com/benyamin-git/kumiho/releases/tag/v0.8.0
[0.7.2]: https://github.com/benyamin-git/kumiho/releases/tag/v0.7.2
[0.7.1]: https://github.com/benyamin-git/kumiho/releases/tag/v0.7.1
[0.7.0]: https://github.com/benyamin-git/kumiho/releases/tag/v0.7.0
[0.6.0]: https://github.com/benyamin-git/kumiho/releases/tag/v0.6.0
[0.5.2]: https://github.com/benyamin-git/kumiho/releases/tag/v0.5.2
[0.5.1]: https://github.com/benyamin-git/kumiho/releases/tag/v0.5.1
[0.5.0]: https://github.com/benyamin-git/kumiho/releases/tag/v0.5.0
[0.4.1]: https://github.com/benyamin-git/kumiho/releases/tag/v0.4.1
[0.4.0]: https://github.com/benyamin-git/kumiho/releases/tag/v0.4.0
[0.3.0]: https://github.com/benyamin-git/kumiho/releases/tag/v0.3.0
[0.2.0]: https://github.com/benyamin-git/kumiho/releases/tag/v0.2.0
[0.1.0]: https://github.com/benyamin-git/kumiho/releases/tag/v0.1.0
