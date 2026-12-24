# Using Kumiho on Android

Kumiho's Android app is a native client for the same Firefox-account VPN
entitlement as the desktop daemon. The Go engine is embedded in the app
process through a gomobile library; there is no daemon, no IPC socket and no
separate service to install. A `VpnService` owns the tunnel and its
foreground notification, and the UI is Jetpack Compose over that service.

This guide describes the app as implemented for **v1.9.0**
(`versionCode` 10900); the README carries the latest published release and
download links. Read the honesty note below before relying on it.

> **Status.** The app and its unit/instrumented test suites are implemented and
> green. Physical first-connect/DNS browsing/exit-IP acceptance passed on a
> Galaxy S25 FE for v0.5.2; the remaining checklist items were explicitly
> accepted by the user as exceptions, so this is a **partial acceptance**, not a
> full pass. Physical acceptance for v0.6.0 through v1.1.0 is still pending.
> Each full GitHub release carries the three production-signed Android APKs
> with `SHA256SUMS`. The signing key and GitHub Actions secret values remain
> user-owned. Local builds are test builds, not published releases. The direct
> Firefox Accounts OAuth browser flow described below replaced the v0.6.0 flow
> and is in the published Android builds.

## Requirements

- **Android 8.0 (API 26) or newer**, on `arm64-v8a` or `armeabi-v7a`
  (`arm64-v8a` is the normal choice on a modern phone). The app is not built
  for `x86`/`x86_64` devices; the x86_64 AAR exists only for the emulator.
- A **Firefox Account with the built-in VPN entitlement** — the same account
  and entitlement the desktop clients and FoxyVPN use.
- A working internet connection for sign-in and for the tunnel. The control
  plane reaches Firefox Accounts, Guardian and Mozilla's server list
  directly.
- **Sideloading**: Kumiho is distributed as an APK, not through Google Play
  or F-Droid. Android asks you to allow installs from your file manager or
  `adb` the first time.
- **16 KB page-size devices** are supported by the pinned NDK and the AAR
  build, which checks the arm64 shared object's `p_align`; the release
  verifier also checks `zipalign -P 16` on every APK. A physical 16 KB device
  run remains an unticked acceptance item.

The app ships in English and Persian, uses logical start/end layout, and needs
no Google Play services. The language is selected in setup or Settings; see
[Language and RTL](#language-and-rtl).

## Installing and updating

### From a local build (current path)

For a local test build, build the app from a checkout:

    bash scripts/android-setup.sh
    make android-debug
    adb install -r android/app/build/outputs/apk/debug/app-debug.apk

The debug build installs side by side with a release build: its package is
`dev.benyamin.kumiho.debug` (version name suffixed `-debug`), while a release
build is `dev.benyamin.kumiho`. The full toolchain, emulator and release
instructions are in [android-testing.md](android-testing.md).

### From a release

The [releases page](https://github.com/benyamin-git/kumiho/releases) carries
three APKs and `SHA256SUMS`:

| Asset | ABI | Use |
|---|---|---|
| `Kumiho-v1.9.0-Android-arm64-v8a.apk` | arm64-v8a | Most phones |
| `Kumiho-v1.9.0-Android-armeabi-v7a.apk` | armeabi-v7a | Older 32-bit phones |
| `Kumiho-v1.9.0-Android-universal.apk` | both | One file if unsure |

The versioned names are the primary v1.9.0 assets. The release also keeps the
stable aliases `Kumiho-Android-arm64-v8a.apk`,
`Kumiho-Android-armeabi-v7a.apk` and `Kumiho-Android-universal.apk` for
`/releases/latest` compatibility. Both sets are produced by
`.github/workflows/release.yml` from the per-version builds made by
`scripts/android-release.sh`, and `SHA256SUMS-v1.9.0` (identical to
`SHA256SUMS`) lists both. Download from the project's GitHub Releases and
check the APK against the checksum file published with it. Never install an
APK from an untrusted mirror.

### Updating

The phone and TV app can update itself, but never silently:

- On launch it checks GitHub's release list at most once every 24 hours. When
  a newer release exists, a dialog offers **Update** or **Later**. **Later**
  remembers that version and does not ask again for it; Settings → Software
  updates still offers **Update now** and **Release page**.
- **Update now** downloads the ABI-matched APK and the release `SHA256SUMS`
  over HTTPS, verifies the SHA-256, and reads the APK's package name, version
  name and `versionCode` before offering it to Android. The app downloads only
  after you agree.
- Android then shows its own installer confirmation. On first use, grant
  Kumiho **Install unknown apps**; the app opens that settings page for you.
  Android enforces the same signing key, and app data (sign-in, settings,
  split selection) is kept.
- If the release has no APK asset, or this is a debug build, the Settings
  check offers the release page instead. Debug builds use a different package
  name and cannot replace a release install.

The manual path is Settings → Software updates → **Check for updates**. It
bypasses the 24-hour launch interval and never downloads by itself.

To update manually, install the newer APK over the old one with the same
signing key; app data (sign-in, settings, split selection) is kept. Android
refuses an update signed with a different key — uninstalling first erases the
app's private state. A debug build cannot replace a release build (different
package), and vice versa.

## Android TV and Google TV

One APK serves phones and televisions. On a TV, Kumiho uses the same engine,
`VpnService`, accounts, settings and split tunneling with a ten-foot Compose
for TV shell: a left rail, the TV type scale and Material 3 inset focus rings
for remote-only navigation. The setup flow, Ledger Home, Locations, Settings
(including the collapsible Account and Appearance sections), Split tunneling,
Logs, Diagnostics and the Blocked-region guide render the same phone Compose
screens inside that shell. The phone glass field and **Glass effects** switch
are hidden on TV, browser sign-in uses the same in-app WebView with the paste
and password fallbacks, and Diagnostics also keeps the TV **Android facts**
card.

The TV launcher shows the Kumiho banner from `android:banner`, and Google TV
can show a **Kumiho** channel with **Open Kumiho** and **Connect** cards. The
channel is best-effort: open the app once after installing, then let the
launcher refresh. See [docs/android-tv.md](android-tv.md) for install,
remote-navigation, channel, performance and physical-TV checklists.

## First run: the four-step setup

The setup flow runs before the shell and has four numbered steps. The bottom
action is fixed, and the consent tick on step 1 shares that surface with the
disabled **Continue** so it is always visible.

1. **Consent.** Choose **System**, **English** or **فارسی** in the inline
   language control at the top of the step. Switching keeps the step and the
   consent tick. Read what Kumiho routes (the traffic of apps that use the
   tunnel goes to a Kumiho proxy server), what stays on the phone (tokens,
   settings, server list and logs in private storage; no telemetry) and the
   local-proxy warning. Tick *I understand what Kumiho routes…* to enable
   **Continue**. Continue runs a silent six-host region preflight; a blocked
   network opens the **Blocked region** guide before or immediately after the
   sign-in step. The guide is not a numbered step, so the wizard still has
   four. The tick is not persisted; quitting before finishing starts the
   wizard here again.
2. **Sign in.** Choose **Continue in browser** (the default) or **Use
   password**. Browser sign-in opens a full-screen in-app **Mozilla account**
   page; complete captcha, password, TOTP or unblock there. Mozilla then
   redirects to its HTTPS Firefox Accounts success page
   (`accounts.firefox.com/oauth/success/...?...`), which the app intercepts
   before it leaves the WebView, closes the page and finishes automatically.
   The waiting card behind it offers **Open again**, **Paste redirect URL
   instead** (**Redirect URL** → **Continue**), **Use password** and
   **Cancel**. If the WebView cannot be created, the same URL opens in a
   Custom Tab and the paste field is already visible; the complete URL from the
   success page is then the value to paste.
   The flow expires after ten minutes. The password choice stays native:
   email, password, then a verification code if Firefox Accounts asks for one.
   If Mozilla asks for an image captcha instead, the challenge image appears
   inline with an answer field and **Verify**; a wrong answer shows a new
   image, and **Use the browser instead** switches the same attempt to the
   browser flow. For an email-link 2FA, the app waits and re-checks every three seconds while
   the step is open; **Re-check** polls immediately. Errors appear inline and
   the form stays usable.
3. **Permissions.** **Allow VPN** opens Android's VPN consent dialog;
   **Allow notifications** requests `POST_NOTIFICATIONS` on Android 13+ and
   otherwise shows the current state. Both are optional here: denying either
   still lets you finish, and Kumiho asks again when you connect. The cards
   show the real OS state, not the result code of the dialog.
4. **Always-on.** Kumiho explains Android's Always-on VPN and lockdown, shows
   their real state and links to **Open Android VPN settings**. It never
   changes either flag. **Finish and connect** is offered only when you are
   signed in and the VPN permission is granted; otherwise **Finish without
   connecting** saves the setup and opens the dashboard.

Finish saves first: if writing the setup state fails, the app stays on step 4
with an inline error and does not connect.

## The shell

A phone has a bottom bar with **Home**, **Locations** and **More**; a
navigation rail takes over from 600 dp wide and shows **Settings** as its own
tab. On the phone, **Settings** always lives in the **More** sheet — at every
width, not only when space runs out — and **More** stays marked while Settings
is open. **More** is a sheet with **Settings**, then **Logs** and
**Diagnostics**, which open as pages with a back arrow. Settings opens with
the account card, then an **Appearance** block above the setting groups: one
live card per Light, Dark and OLED theme, the six-accent grid, the App/System
font cards and the **Glass effects** switch. The first run follows the
system's light/dark preference, and OLED is opt-in. Account management is not
a destination: it is the first group of Settings.

## Language and RTL

The app ships in English and Persian. The choice is stored as the engine
`language` setting (`system`, `en` or `fa`, default `system`) and mirrored in
DataStore so the first composition can render the right language before the
engine answers. The local mirror wins at startup; the engine setting wins when
it arrives.

- **Setup.** The consent step starts with the inline **System / English /
  فارسی** control. Switching keeps the current step, the consent tick and any
  sign-in progress, and updates the whole app immediately.
- **Settings.** The first row of the **Kumiho app** group is **Language**; the
  **Appearance** block below the account card owns theme, accent, font and
  glass. The control is app-level, not one of the engine catalog rows.
- **System** resolves to Persian only when the Android UI language is Persian
  (`Locale.getDefault().language == "fa"`); every other language resolves to
  English. The row shows the resolved language while **System** is selected.
- **Immediate switching.** The activity is recreated with a localized context;
  no tunnel reconnect, setup reset or app restart is required. Notification
  channels, the Quick Settings tile, both home-screen widgets and the Google
  TV channel are rebuilt or updated with the localized context.
- **Full RTL.** Persian sets `LayoutDirection.Rtl` at the Compose root. The
  bottom bar order, navigation rail, tabs, dialogs, lists, progress and
  directional icons mirror; flags, the Kumiho logo and the power glyph stay
  unmirrored. TV focus and D-pad directions follow the same rule.
- **Typography.** Latin and UI text use the bundled JetBrains Mono variable
  TTF by default and the Android UI font when the Appearance font choice is
  **System** (section and field labels included); Persian uses the bundled
  Vazirmatn 33.003 TTF family (regular, medium, semibold and bold) with more
  line height. No font is downloaded.
- **Mixed text.** Persian digits and Jalali dates are used for user-facing
  values. IP addresses, ports, versions, hostnames, emails, log lines,
  diagnostic facts and engine messages stay Latin, isolated with
  `BidiText.isolateLtr` (LRI/PDI) where they share a line.
- **Errors.** The summary and action are Persian. Known error codes map to a
  Persian message; unknown codes use the generic Persian error. The raw
  English detail stays in a left-to-right details block.
- **Logs and diagnostics.** The labels and actions are localized; the log
  lines, check titles and technical values remain English so they stay
  searchable and copyable.

## Dashboard

The power control is the primary action: tap to connect or disconnect. The
state word beside it is the service's own state:

- *Off*, *Connected*, *Proxy only*, *Connecting*, *Reconnecting*, *Waiting for
  network*, *Sign in required*, *Connection error*, *Service unavailable*,
  *VPN permission needed*, and *Starting…* while the app waits for the bound
  service. A proxy-only session also carries a **No VPN tunnel** badge.

The whole phone app sits on one static quiet field: one centered accent pool
(`circle 62dvh at 50% 46%`; the active accent's
theme primary — Light uses the light primary, Dark/OLED the dark primary — at
the fixed per-theme alphas Light `.32` → `.15`, Dark `.141` → `.05`, OLED
`.09` → `.032`; default blue reproduces the original values Light
`rgba(53,99,156,.32)` → `.15`, Dark `rgba(125,174,236,.141)` → `.05`, OLED
`rgba(125,174,236,.09)` → `.032`), a circular vignette
(Light `rgba(28,28,28,.16)`, Dark/OLED black `.45` from 55%) and ClyTrade's
exact SVG `feTurbulence` grain (`baseFrequency=0.9`, one octave, stitched,
desaturated) rasterized from a 160-unit filter region aligned with the
`stitchTiles` border into a verified wrap-seamless 640 px `drawable-nodpi`
tile and tiled at 160 dp at 4% Light / 3% Dark/OLED. The grain is mean-neutral
and subtle; the pool follows the active accent's theme primary at those fixed
alphas (blue is the default) and updates with the accent setting. One
Haze-backed glass material at a single 9 dp blur
(`9dp saturate 115%`) covers the floating
chrome stack, page panels, sheets, dialogs and menus; sub panels, control
tints, fields and segmented tracks are fill, 160deg sheen and hairline only.
The lit top edge and control top/bottom edge sit one full 1 dp border inside
the outer hairline (`inset 0 1px 0` at `stroke + stroke/2`), never under the
border. Lifts are the exact CSS box-shadows (`0 14px 36px rgba(0,0,0,.07)`
Light / `.22` Dark and OLED for panel/sheet/menu; `0 2px 10px rgba(0,0,0,.12)`
for sub/field/track; the two-layer chrome stack lift with its negative spread,
e.g. Light `0 8px 20px -6px rgba(0,0,0,.16), 0 2px 6px rgba(0,0,0,.04)`),
rendered as exterior-only Gaussian shadows converted from CSS blur to the
Android `BlurMaskFilter` mask radius rather than Material elevation shadows:
each shadow shape is offset, blurred and has the surface's own outline cleared
from its alpha layer, so no shadow pixel paints under translucent sub, field
or track fills; negative spread insets the shape and positive spread expands
it; tint and tile tiers cast none.
The top bar and bottom bar/rail use the ClyTrade `glass-chrome` fill (Light
`.64` white, Dark `.68` `#141414`, OLED `.68` black), the top bar floats over
scrolling content whose scroll areas are offset by the chrome height, and the
stack casts one lift; the last bar has no border while glass is on. ClyTrade
v0.13.7's per-theme panel, sheet, menu, sub, tint, tile, sheen, hover, lift
and grain tokens are copied in `ui/theme/Glass.kt`; control borders use
`control-outline` (`outline-variant` glass-on, theme `outline` glass-off).
Sheets and dialogs use ClyTrade's 50% modal scrim (`bg-scrim/50`) — the
sheet passes it as `scrimColor` and the dialog sets the window dim via
`DialogWindowProvider.window.setDimAmount` — and their Haze plate samples the whole-screen source with that 50% black
scrim baked in before the sheet fill (`glass-sheet`). Menus use the denser
`glass-menu` fill layered twice without a scrim, and page cards sample the
field. In-shell toasts use the same layered menu fill, sheen, border and lift
without backdrop blur. Overlay
windows re-provide the captured localized context, configuration and layout
direction inside the dialog/sheet/popup, so Persian strings and RTL survive
those windows; the sheet's drag handle is a 36 × 4 dp `outline-variant` pill
(`h-1 w-9 rounded-full`) with the localized `sheet_drag_handle` content
description. Text fields place their label above the outlined box, with an
8 dp gap, as the house section label (uppercase tracked Latin whose family
follows the active App/System font choice, plain `labelMedium` Persian,
always `onSurfaceVariant`) inside the same `BasicTextField` decoration so
the label merges into the editable field's semantics; Settings editor text
fields carry a semantics-only accessible name from the localized setting
label; invalid fields expose the localized `field_error_invalid` error
semantics, and only the input/outline box carries `glass-field`. Selected
chips are solid primary
with no glass tint; unselected chips and the Logs Follow/Clear buttons use
`control-outline` so glass-off borders stay at theme `outline`. The Home accent deck, switches, theme preview cards, log console
and WebView stay solid. The **Appearance** block in Settings carries the
theme, accent, font and **Glass effects** switch; glass defaults on, and
turning it off hides the field and returns every surface to its opaque rung
with the theme-outline control borders. On devices where backdrop blur is
unavailable the field, fills, sheen and lift stay and only the blur pass is
dropped ("glass without blur"). Deliberate departures from ClyTrade: Settings
enum rows keep the modal glass radio editor rather than a glass-field
combobox listbox; the floating chrome samples scrolling content where the
list viewport spans beneath it (Settings, Diagnostics, Dashboard top), while
screens with pinned search/toolbars or pinned action bars (Locations, Logs,
Split tunneling, Dashboard bottom bar, setup action bar) sample the quiet
field behind chrome; and the Persian screenshot matrix now runs inside
`GlassRoot` with glass-on dialog and More-sheet captures alongside the
glass-off overlay captures.
The phone Home screen is one scrolling column above a single pinned action.
The column fills the viewport and spreads spare height evenly around and
between the panels, keeping at least 12dp between them; it scrolls normally
when the content is taller. Its accent hero shows the connection phase, live
uptime while connected, and the selected server's flag, city and country
(Recommended is the fallback). The traffic panel shows the live down/up rates
and session total while connected, and em-dash placeholders while disconnected
or before the first rate sample; it keeps the same height in both states with
no offline hint line. The connection-facts panel lists server, exit IP with
country, DNS, IPv6 and quota when live; unreported values use the em dash.
**Blackholed** marks the IPv6 family when it is blocked. A single full-width
**Connect**/**Disconnect** action stays pinned above the bottom navigation;
while connecting it reads **Cancel** with a cancel glyph. There is no
**Change location** control and no phone connection-options sheet.

The dashboard does not show Android's Always-on, lockdown and autoconnect
rows, the Android VPN settings shortcut, or token and subscription expiry.
Always-on and autoconnect remain read-only in Settings, and the Android VPN
settings shortcut stays in Settings. The autoconnect value still follows
Android's Always-on VPN. A reconnect or transient phase never labels its
pending target as **Saved location**.

A connection command is one-way: the UI follows the service and never invents
a connection. A failed connect is reported with the engine's own words and a
Retry or Dismiss action; a transient status-refresh failure never replaces a
live tunnel with an error. Lockdown disconnect still asks for confirmation.

### Locations

**Locations** stacks the selection summary above one flat server-only list on
the phone; from 720 dp wide it puts the summary in a 280 dp side column.
There is no search field or search action on Android phone. There are no
country or city header rows, carets or expand/collapse controls. The full list
puts the engine's recommended entry first, then countries A–Z, cities A–Z and
hostnames A–Z. Every server is its own card: a surface-container or glass-sub
fill, a 1 dp hairline outline, a 12 dp radius and 8 dp between rows. The
selected card keeps the primary tint and gains a matching outline plus a
check. Every row carries a real 4:3 country flag (a red star for Recommended
and a globe for an unknown code), the full `Country · City` on the first line
and `hostname:port · protocols` on the second; the latency or selection check
trails the row. A locked row carries a text **Locked** badge. A quarantined or
targetless server is never listed. Refresh keeps the previous list on failure
and offers one Retry.

The toolbar pairs matched **Refresh** and **Ping all** controls. A footer
action reads **Show locked locations** or **Hide locked locations** and writes
`allow_locked`. Ping all opens a temporary real-edge session per visible
server, deduped by address, skipping quarantined, targetless and hidden-locked
entries; its button reads **Pinging N…** and stays disabled until the engine's
`ping_done` event arrives (there is no timer). A measured round trip shows
milliseconds, an unanswered probe shows **timeout**, and an untested host shows
**—**; nothing pings on load, refreshing or resuming. Results are cached by the
engine for 30 minutes, so a fresh visit can show labels without a new run.

Only a completed run with at least one result switches the **full list** to
speed order: finite RTTs ascending, failures and untested servers last, and
Recommended always first. The order lasts for the current visit and Refresh
restores country order. A timeout counts as a result; a transport failure or a
run with no results leaves the current order alone.

The current-selection summary keeps the flag and shows
`Country · City · host:port · protocols`, including when its server is no
longer in the loaded list. There is no connected-location hint; the summary is
the only current-selection display. Selecting a row saves it for the **next**
connection — the current session keeps its server and exit IP — so the screen
says to disconnect on Home and connect again.

## Home-screen widgets

The phone app places two widgets; Android TV launchers do not host home-screen
widgets. Add them from the launcher's widget picker under **Kumiho**:

| Widget | Size | Shows | Taps |
|---|---|---|---|
| **Kumiho toggle** | 1×1 | A solid grid while the service has a session (including connecting) and an outlined, slashed grid while it is off; the icon carries the state and its content description is the state word | Toggles: connect the saved selection, or disconnect an active session |
| **Kumiho status** | 2×1 | The state word on line 1, and the country on line 2 when the tunnel reports one; the country is hidden while off and while a connect is in flight | The icon toggles; the text area opens the app |

Both widgets share the tile's snapshot, so they never invent a state the
service did not report. A tap that needs VPN consent opens Android's system
dialog; a denied tap does nothing. A signed-out or unavailable widget opens the
app instead of attempting a connect, and a tap while a connect is in flight is
ignored.

There is no periodic refresh: the widgets repaint when the service reports a
change, and when the stored Light/Dark/OLED palette or accent resolves. They
paint only after the palette is ready, so they never flash a guessed theme.
After Android kills the app process, the launcher keeps the last painted frame
until the app runs and the service reports again; open the app once to restore
it. The state words and consent behavior match the Quick Settings tile
exactly.

## Settings

Settings has seven sections: **Account**, **Appearance**, **Kumiho app**,
**Connection**, **Region**, **Android VPN** and **Advanced**. Every section
starts collapsed, with Account first; tapping a header expands or collapses
it. Each header is a 48 dp hit target with a primary-tinted icon — person,
palette, sliders, power, globe, shield and build — the title, a one-line live
summary, and a mirrored chevron. When expanded,
every setting row is its own glass-sub card with the theme cards' 12 dp radius
and spacing instead of one grouped panel with dividers. The catalog is the
desktop engine's settings, one row per key, plus two Android-owned read-only
rows and the Region **Test relay** action; there are **24 catalog rows** (22
engine rows, of which 21 write a setting, and the 2 Android-owned
Always-on/lockdown rows). A closed group keeps its rows out of the composition;
opening it restores every row exactly once. The summaries read the current
state: Account shows the active email (or Loading/Signed in/Not signed in),
Appearance shows theme · accent · glass state, Connection shows kill
switch/autoconnect, Region shows relay configured/not and locked on/off,
Android VPN shows Always-on and lockdown, and Advanced keeps the overrides
hint. The Region group also links to the
**Blocked region** guide; that link is a screen action, not a catalog row. The
Kumiho app group also has the Split tunneling shortcut and the app-owned Keep
connections outside the tunnel setting. Action buttons across the page
(Open guide, token Set/Clear, Test relay, update actions, state-page links,
dialog confirm/cancel and Account actions) use the approved **Frosted** style:
filled primary, borderless glass-tint tonal, quiet on-surface text for
dismiss/cancel, and a soft loss-tint wash for danger (Sign out is never a
transparent outline).

### Account

The first group and the only account surface on the phone and on TV: status
and notices, the account list with **Add**, the row overflow actions, the
signed-out browser/password sign-in pane and **Sign out** with its
confirmation. It shows no entitlement, quota or token facts. See
[Account](#account) below.

### Appearance

The collapsible section below Account, closed by default, with no save step.
Each choice persists and repaints the app immediately. The TV shares the same
section and hides only the phone-only **Glass effects** row.

- **Themes** — one live card per Light, Dark and OLED theme. The miniature is
  drawn with that theme's real tokens and the active accent and stays solid;
  the selected card uses the accent feature-panel fill, its line and a check.
- **Accent** — six cards in a three-per-row grid, each showing the primary,
  secondary and tertiary circles for the active theme. Blue is the default.
- **Font** — App font (the house families) or System font (the Android UI
  font), each led by a real specimen line; applies immediately on phone and TV.
- **Glass effects** — on by default (ClyTrade v0.13.7 accent-following quiet
  field and app-wide glass); off hides the field and returns every surface to
  its opaque rung with opaque chrome hairlines and theme-outline control
  borders.

### Kumiho app

- **Language** — System, English or فارسی. The app-level language is stored
  immediately and to the engine; **System** resolves to Persian only for a
  Persian Android UI language.
- **Version** — the app version and the embedded engine version.
- **Software updates** — the current app version, a manual **Check for
  updates**, **Update now** when a release can install, and the release-page
  fallback. The launch check and consent flow are described above.
- **Notifications** and **Battery optimization** — the real OS state, with
  **Open notification settings** and **Open battery settings**. Both re-read
  on resume, and a system page that cannot be opened shows an inline error.
- **Always-on VPN** — the OS state and **Open Android VPN settings**.
- **Split tunneling** — the next section's entry point, with its Off /
  Excluding N apps / Including N apps summary. It stays reachable even when
  engine settings fail to load.
- **Keep connections outside the tunnel** — off by default. When on, Android
  treats the VPN as bypassable, so LAN and other route-excluded connections
  (for example an SSH session to a local host) stay open when Kumiho connects
  or disconnects. Normal traffic still uses the tunnel. Android lockdown
  overrides it, and it applies on the next connect.

### Connection (9 engine rows)

| Row | Values | Default | Applies |
|---|---|---|---|
| `mtu` | 576–65535 | 8500 | next connect |
| `socks_port` | 1–65535 | 1080 | next connect |
| `exit_check` | on/off | on | next connect |
| `doh_provider` | automatic, cloudflare, google, quad9, off | automatic | next connect |
| `dns_upstream` | resolver IP | empty (provider default) | next connect |
| `allow_lan` | on/off | on | next connect |
| `account_rotation` | on/off | off | next connect |
| `rotation_threshold` | 1–50 | 10 | next connect; disabled while rotation is off |

`allow_lan` bypasses the tunnel for `10.0.0.0/8`, `172.16.0.0/12`,
`192.168.0.0/16`, `169.254.0.0/16` and `224.0.0.0/4`. The tunnel DNS address
`10.8.0.1` always stays inside the tunnel, even when one of those ranges or a
user exclusion would otherwise cover it.

### Region (3 settings + 2 actions)

| Row | Values | Default | Applies |
|---|---|---|---|
| Blocked region | action: opens the reusable guide | — | on tap |
| `allow_locked` | on/off | off | immediately; next Locations read |
| `relay_url` | HTTPS origin, empty = none | empty | immediately |
| `relay_token` | optional write-only secret | not set | immediately |
| `relay_test` | action, not a setting | — | on tap |

**Blocked region** is the same screen the first run opens. It leads with a
raised hero that merges the old Option 1 steps and the prepared-pass state
(account-bound pass, live countdown, **Connect**, **Prepare again**,
**Dashboard**), followed by the **Network check** card with all six hosts and
the browser caveat, then Option 2 (another VPN, open) and Option 3 (the relay,
collapsed until opened, with inline URL, optional token and **Test relay**
controls). The pass note sits in the footer. **Prepare** fetches the server
list, the profile and a Guardian pass; the pass is stored in `pass.json` beside
`tokens.json` in the app-private no-backup state (0600, account-bound), and
the hero counts it down. The pass lasts about ten minutes and survives an app
restart inside that window. After connect, Kumiho renews through its own
tunnel, so the other VPN is needed again only after ten minutes off.

`allow_locked` reveals servers the server-list version filter marks locked;
the same footer action also lives at the bottom of Locations. `relay_url` must
be an HTTPS origin with no path, query, fragment or userinfo. The relay is
used only after HTTP 451 and never proxies the browser sign-in page; its help
text says so.

The token row never shows the value. **Set** opens a masked editor; once a
token exists the row offers **Replace** and **Clear**, and **Clear** deletes it
immediately. The token is optional; a relay URL alone counts as configured.
The engine stores `relay.token` beside `tokens.json` in the
app-private no-backup state with mode 0600, and the UI only receives
`relay_token_set`. **Test** runs one control-plane probe and shows
**Testing…**, **Relay OK — N ms**, **Relay rejected the token** or
**Relay unreachable: <detail>** inline; it never writes a setting. The edge
data path is unaffected — an edge 451 still requires a supported region.

### Android VPN (2 read-only rows)

| Row | What it shows | Why it is read-only |
|---|---|---|
| `kill_switch` | Android's lockdown: Lockdown / Always-on only / Off | Android owns the kill switch; the engine does not enforce one here |
| `autoconnect` | On (Always-on) / Off | Android starts the VPN through Always-on; the engine's desktop `autoconnect` is not used |

Both rows reflect the **service's** view of the OS flags, never the engine's
snapshot, and both open Android's VPN settings. There is deliberately no fake
in-app kill-switch or autoconnect switch; the engine's `kill_switch` and
`autoconnect` values are never written from the app.

On Android 8.0–9 the two flags are not exposed to apps, so these rows read
**Off** even if the system setting is on. Android 10 (API 29) and newer report
the real state.

### Advanced (10 engine rows, collapsed by default)

| Row | Values | Default | Applies |
|---|---|---|---|
| `edge_address` | host or IP | empty (resolve normally) | next connect |
| `upstream_proxy` | `socks5://`, `socks5h://`, `http://` URL | empty (direct) | next connect |
| `exclude_cidrs` | comma-separated IPv4 CIDRs | empty | next connect |
| `tls_split` | off, first-byte, sni | off | next connect |
| `http_proxy` | on/off | off | next connect |
| `http_proxy_port` | 1–65535 | 8080 | next connect |
| `solve_challenges` | on/off | on | immediately |
| `keepalive_profile` | standard, slow | slow | next connect |
| `log_level` | debug, info, warn, error | info | immediately |
| `redact_targets` | on/off | on | immediately |

Every row opens a modal editor: a radio list for enums, an outlined field for
text and numbers, and a multi-line field for `exclude_cidrs`. Client
validation mirrors the engine ranges (MTU, SOCKS/HTTP ports), enum
membership and IPv4-only CIDRs, so a rejected value stays in the editor with
the reason instead of reaching the engine. A row changed away from
`config.toml` shows an **Overridden** chip and a **Reset** action; engine
errors render under the row. Only one change is in flight at a time — every
row is disabled and the active row reads **Applying…** until a fresh settings
snapshot arrives. A successful set triggers a reload; a failed set keeps the
old values and shows the engine's words; a failed reload after a successful
set is a dismissible notice with Retry.

## Split tunneling

**Settings → Split tunneling** chooses which apps use the tunnel:

- **Off** (default) — every app uses the tunnel.
- **Exclude apps** — the selected apps bypass the tunnel; everything else
  uses it.
- **Include apps** — only the selected apps use the tunnel; everything else
  bypasses it.

There is no Apply button: the mode and the whole package selection are saved
immediately and **apply on the next connect**. While a full tunnel is up, the
screen shows *The tunnel is up. Reconnect to apply this selection.* (proxy-only
and idle sessions do not show it). The selection is a Kumiho app preference,
not an engine setting, so it is stored even when the engine is unavailable.

**Kumiho always stays outside its own tunnel** in every mode. Off and Exclude
show a locked **Always outside** row; Include omits Kumiho from the list. An
empty Include selection would tunnel every app, so it shows a warning and
falls back to the same "Kumiho outside, everything else through the tunnel"
behaviour rather than pretending nothing is tunneled. Apps you uninstall are
removed from the saved selection; a failed package query keeps the stored
value.

The picker lists launchable apps by default, with a **System apps** switch for
system and non-launchable packages and a case-insensitive search over labels
and package names (system apps and packages are shown only when you ask for
them). Selecting is disabled in Off mode with an explanation.

### Route exclusions

`allow_lan` and `exclude_cidrs` (Advanced) are validated twice — in the app
and again by the Go route computation at connect:

- IPv4 only. IPv6 is **captured and blackholed**, never excluded and never
  tunneled. A bare address becomes `/32`; host bits are masked
  (`10.1.2.3/8` becomes `10.0.0.0/8`); malformed values and leading-zero
  octets are rejected.
- `0.0.0.0/0` and combinations that cover the whole IPv4 internet (such as
  `0.0.0.0/1` plus `128.0.0.0/1`) are rejected, because excluding them would
  blackhole the device.
- The computed lists are capped at 256 prefixes, which bounds the
  `VpnService.Builder` work.
- The tunnel DNS host `10.8.0.1` is subtracted from the exclusions.
  It stays routed to the in-tunnel resolver even when `allow_lan` or a user
  CIDR covers its range, so DNS cannot be blackholed by a legitimate
  exclusion.

On **Android 13 (API 33) and newer**, the interface is built with `0.0.0.0/0`
and each exclusion is passed to `Builder.excludeRoute(IpPrefix)`. On
**Android 8.0–12L (API 26–32)** the app instead adds the computed complement
routes, because `excludeRoute` does not exist there; the complement is
computed by the engine, not by Kotlin, and the UI still shows the same
exclusions. Both paths always add `::/0` so IPv6 is captured and dropped.
The API 26–32 complement path is covered by unit tests and an emulator/phone
acceptance step, not yet by a physical device.

Per-app rules and route exclusions are established when the interface is
created; changing either while connected takes effect on the next connect. The
OS may apply its own policy under lockdown; see the next section.

### Keeping connections open across a transition

Android closes every live TCP socket belonging to a VPN-routed app when the
VPN's UID ranges change, unless the VPN is marked bypassable. `allow_lan`
and `exclude_cidrs` change routing only; they do not stop that per-UID
socket teardown. That is why an SSH session to a LAN host could drop when
Kumiho connected or disconnected even though its packets never entered the
tunnel.

**Keep connections outside the tunnel** (Kumiho app, off by default) asks
Android to treat the VPN as bypassable. With it on, a LAN or other
route-excluded connection keeps the same local and remote addresses across a
connect or disconnect and can stay open. Normal traffic still uses the
tunnel; the trade-off is that an app can deliberately bind a socket or
process to another network and leave the VPN. Android lockdown overrides the
setting and still forces bypass off, and the row stays visible and editable
in that state.

The value is saved immediately and applies on the **next** connect. On a
cold start that connects before the saved choice has loaded, that first
interface uses Off (the safe default); the reconnect line appears when the
choice loads, and reconnecting applies it. While a full tunnel is up, changing
it shows *The tunnel is up. Reconnect to apply this setting.*; Kumiho never
reconnects on its own. A proxy-only session builds no interface, so the
setting has no effect there and shows no warning.

Connections carried **through** the tunnel still drop on a connect or
disconnect because their exit IP changes; TCP cannot migrate the stream.
Only LAN and other route-excluded connections survive. The setting is
independent of split tunneling and `allow_lan`.

## Always-on VPN and lockdown

Both are **Android settings**, not Kumiho settings. Kumiho reads the state,
shows it, and links to **Open Android VPN settings**; it never turns either on
or off, and there is no engine-side kill switch or autoconnect on Android.

- **Always-on VPN** lets Android start Kumiho's VPN whenever no VPN is
  connected and after a reboot. Kumiho starts its foreground service, then:
  if you are signed in it connects; if you are signed out it posts a sign-in
  notification instead of fighting lockdown; from a fresh boot it may
  auto-connect a previous fatal state once. A restart while a session is
  already active does nothing. Because Android owns the trigger, the app can
  only reflect the result — an OEM that delays or refuses the start is a real
  limitation, not something the app can override.
- **Lockdown** is the real kill switch. While Kumiho is not connected, Android
  blocks all traffic, and Kumiho never works around it. Disconnecting is still
  allowed, but the app first warns: Android may restart the tunnel on its own,
  and until it connects again apps on the phone have no network access. The
  dialog offers **Disconnect** and **Open VPN settings**; **Keep connected**
  cancels.
- Under lockdown, a disabled session, a failed connect or a sign-out leaves
  the phone without network access. That is the OS doing what lockdown says,
  not a Kumiho error.
- **If the engine tears the tunnel down unexpectedly** (a fatal quota or token
  state, or a crash), Kumiho installs no independent fallback rule of its own.
  With lockdown off, traffic returns to the physical network while the service
  is still running; the dashboard shows the fatal state and can retry. Enable
  Always-on VPN **and** lockdown if traffic must stay blocked until the tunnel
  returns. `kumiho doctor` reports lockdown off as a warning for this reason.
- The dashboard and notification reflect OS restarts; a service restart does
  not create a second tunnel. Revoking the VPN permission (`onRevoke`) ends
  the session with the engine's `revoke`, removes the foreground notification
  and stops the service.
- Split tunneling and lockdown are independent OS inputs. Kumiho applies the
  per-app rules when it establishes the interface and shows the mode it
  actually sent; Android may still ignore per-app filters or restart the
  service under lockdown. This combination is on the physical checklist.
- Lockdown forces the VPN to be non-bypassable. **Keep connections outside
  the tunnel** stays stored and editable, but Android still closes
  connections when the VPN changes while lockdown is on.

## Proxy-only and local proxies

**Proxy only** in the connect options starts the local SOCKS5 (and, if
enabled, HTTP) proxy **without** creating a VPN interface. It needs a signed-in
account but **no VPN permission**, because it never calls `establish()`. The
service stays in the foreground with its notification, the dashboard shows
**Proxy only** with the **No VPN tunnel** badge, and the IPv6 card still says
IPv6 is blackholed — but there is no tunnel to blackhole IPv6 in: apps that
do not use the proxy are simply outside it.

The local listeners are loopback-only:

- **SOCKS5** on `127.0.0.1:<socks_port>` — default `1080`, configurable in
  Connection. It accepts TCP and a DNS-only `UDP ASSOCIATE` relay.
- **HTTP/CONNECT** on `127.0.0.1:<http_proxy_port>` when `http_proxy` is on —
  default `8080`, configurable in Advanced.

They have **no authentication** and are **device-wide**: any app on this phone
can use them while the tunnel is up. Other devices on your network cannot
reach them. Point a client at them explicitly, for example:

    curl -x http://127.0.0.1:8080 https://example.com

Proxy-only has no per-app split and no Always-on interface: those controls
concern the VPN interface, which does not exist in this mode. Non-DNS UDP
(QUIC/HTTP3, VoIP, games) is still blocked on purpose; DNS over the SOCKS5
proxy uses the same in-tunnel DoH chain through `UDP ASSOCIATE`. The local
proxies start and stop with the session.

## Account

The **Account** group sits first in Settings, on phones and on TV; there is no
separate Account page. It shows up to five accounts. Each row carries the
label/email, method, active marker and a re-authentication warning. Run
actions from the row overflow menu: **Use**, **Re-authenticate** (browser),
**Rename** and **Remove**. **Add** offers browser sign-in (the default) or the
password pane. When the browser opens, the waiting card offers **Open again**,
an expandable **Paste redirect URL instead** section with a **Redirect URL**
field and **Continue**, **Use password**, and **Cancel**; completing the flow
updates the list automatically. The in-app WebView intercepts the redirect
itself. If it cannot be created, the app opens the same URL in a Custom Tab
and the paste field is already visible. Removing one
account leaves the others signed in; removing the active one selects the most
recently used remaining account. Removing the last account clears the local
session and disconnects without calling **Sign out**: it does not ask Firefox
Accounts to revoke the tokens and does not clear the WebView cookies. Use
**Sign out** when you want that revocation. The section re-reads the account
state whenever Settings resumes and after every action, with a 35-second
timeout; a failure keeps the last known rows and shows a notice instead.

On the first start after upgrading from v0.6.0, accounts created by the old
opaque browser sign-in are removed and the Account group shows **“Old browser
sign-in removed. Add your Firefox account again.”** Password accounts and
settings are untouched.

The group carries no entitlement or quota card; the remaining engine fields
stay available to the CLI and TUI. `account_rotation` and `rotation_threshold`
are engine settings and live in Settings → Connection.
Rotation is off by default, runs before the next connect and never
mid-session; the threshold is 1–50% (default 10) and is disabled while
rotation is off.

**Sign out** asks for confirmation, clears every account and the token files,
asks Firefox Accounts to revoke the stored refresh tokens (best effort, with a
short timeout) and disconnects the tunnel. An offline or failed revocation
never blocks the local sign-out, and the app also clears the in-app WebView's
Firefox Accounts cookies. Sign-out does not delete your Firefox Account; the
group stays in place in its signed-out state, where the browser/password
sign-in pane lets you sign back in at any time. Removing one account leaves
the others signed in.

## Logs

**More → Logs** shows the engine's log: a snapshot when the screen opens plus
live lines while it is visible, capped at the newest **2000 entries**. The
toolbar and health line stay fixed above a rung-1 console card whose list
scrolls on its own; the compact toolbar groups the level dropdown (**All**,
Debug, Info, **Warn** (warnings and errors), Error) and the
**Following**/**Paused** pill on the left, then the Search toggle and the
overflow menu with **Share log file** and **Clear log** on the right. Search
expands and focuses the field. A compact
health line shows the retained-buffer errors, warnings, entries and latest
time (counts remain after suppressions and before level/search filters).
Dragging the list pauses Follow, and tapping Follow while paused jumps back to
the newest entry and resumes following. Following scrolls to the tail for new
lines while search is closed, so opening or editing search keeps the toolbar
and field in place. Every line wraps its message and can be copied.

**Share** writes `kumiho-logs-<timestamp>.log` to the app's
`cacheDir/exports/` and opens the Android share sheet with a `FileProvider`
URI. Nothing is uploaded: the file leaves the phone only through the app you
pick. Clear empties the engine's ring; the console also hides the lines that
were present at the moment you cleared, so it does not repaint them from its
own mirror. The health line describes what remains, not the suppressed lines.
Copy, clear and reset success feedback uses the dense glass-menu toast
material shared with Diagnostics and Settings and dismisses itself after four
seconds. Failure banners (failed load, clear, share/export, reset or a failed
settings launch) stay until dismissed or retried; in Logs and Diagnostics,
dismissing a failed-load banner leaves the error and its **Retry** surface in
place.

## Diagnostics

**More → Diagnostics** collects Android facts and runs the Go `doctor` report
once per visit (no polling), caching the result until you press **Run again**:

- a verdict-first accent hero showing **All clear** or **Needs attention**,
  the passed/attention support line, the short release version with localized
  timestamp (`Today, HH:mm · vX.Y.Z`), a Copy details action and **Run again**;
- attention cards for Fail, Warn and Unknown checks with status, detail,
  remediation and a plain text action that opens the matching system settings
  (**Open Android VPN settings**, **Open notification settings** or **Open
  battery settings**) where applicable;
- passed and skipped checks in compact expandable two-column grouped panels;
- **Reset local state…** as its own action row, which clears the cached server
  list, the log ring and the failure counters. It **never** signs you out and
  never touches your Firefox Account tokens.

Connection facts such as exit IP, DNS and IPv6 stay on Home, and notification
and battery state lives in Settings; the phone Diagnostics screen keeps only
the report and its actions (Android TV keeps its Android facts card).
Desktop-only checks are filtered out. Diagnostics does not change Private DNS,
the VPN flags or any system setting; its settings actions are the only writes,
and they open the system page for you.

## Privacy and security

- **No telemetry, analytics or crash reporting.** The app sends nothing to the
  Kumiho developers. The only network calls are the engine's Firefox
  Accounts/Guardian/server-list/DoH traffic, the automatic GitHub release
  check (at most once every 24 hours), and the manual update check. An APK is
  downloaded only after you accept an update.
- **Account state and tokens** are written to the app's no-backup storage
  (`noBackupFilesDir/accounts.json`, plus `tokens.json` as the synchronized
  rollback copy), and Android backup and device transfer are disabled for the
  app (`allowBackup=false`, `fullBackupContent=false`, extraction rules
  excluding every domain). Browser accounts store ordinary Firefox Accounts
  OAuth access and refresh tokens (the refresh token is best-effort revoked on
  sign-out). Passwords and verification codes are held only for the request
  that uses them and are not stored. The browser flow never gives the app your
  Mozilla password; the in-app WebView keeps its own Firefox Accounts cookies
  until sign-out clears them.
- **Loopback cleartext** is allowed only for `127.0.0.1` and `localhost` via
  `res/xml/network_security_config.xml`; browser sign-in itself uses HTTPS on
  `accounts.firefox.com` and has no local callback. Global cleartext traffic
  stays off; no remote HTTP endpoint is permitted.
- **Settings, the server list and logs** are private app files. A log leaves
  the phone only when you choose **Share**.
- **Crashes** are written to `filesDir/crash.log` (capped at 64 KiB, no tokens
  read) and replayed once into the engine log on the next engine start; the
  file is deleted only after a successful append. There is no crash upload.
- **The FileProvider** exposes only `cacheDir/exports/` and
  `cacheDir/updates/`, is not exported, and grants read access per URI. It
  cannot serve arbitrary app files.
- **`REQUEST_INSTALL_PACKAGES`** lets Kumiho hand a verified APK to Android's
  installer. Android still requires the per-app **Install unknown apps**
  grant and shows the final install confirmation; Kumiho never installs
  silently.
- **`QUERY_ALL_PACKAGES`** is required to list every installed app for the
  split-tunnel picker, including packages with no intent filters. It is
  acceptable for this sideload-only app; it is not a Play/F-Droid build. The
  package list stays on the device.
- **Android Private DNS** is diagnosed, not changed. The doctor's **DNS
  servers** check warns when Private DNS is set to a hostname and fails when
  the VPN link lacks `10.8.0.1`; Copy details also includes the mode and the
  link's DNS servers. Kumiho does not silently switch resolvers or fall back
  to plaintext DNS. See the troubleshooting section.
- **Browser sign-in is available** for interactive TOTP and unblock pages.
  The native password flow shows Mozilla's image captcha inline and submits
  the answer; an unreadable image can switch to the browser flow.

## Troubleshooting

### No DNS while connected

The tunnel advertises `10.8.0.1` as its DNS server and the engine answers it
inside the tunnel's userspace stack with strict DoH. If lookups fail while the
tunnel is up:

1. Open **More → Diagnostics** and check **DNS servers**: it fails when the
   VPN link is missing `10.8.0.1` and warns when Private DNS is set to a
   hostname. Copy details includes the collected DNS facts.
2. Check the split selection and `exclude_cidrs`. The app protects
   `10.8.0.1/32` from `allow_lan` and user exclusions, so a correctly built
   interface should still reach the resolver; a failure here is exactly the
   stop condition in the physical acceptance checklist, not something to paper
   over by switching to Private DNS or another resolver.
3. Collect **Share**d logs (and `adb logcat` if you are at a computer) before
   changing anything.

`adb logcat | grep -i kumiho` shows the app and engine's process logs;
`adb shell dumpsys connectivity` shows the VPN network and its DNS servers for
a connected session.

### Private DNS

Android's Private DNS can be Off, Opportunistic or a hostname. Kumiho does not
change it; the doctor's **DNS servers** check warns when Private DNS is set to
a hostname, and Copy details includes the collected mode. With a hostname
configured, the system may prefer that encrypted resolver for some lookups,
which can make a DNS problem look like a tunnel problem. Test with Private DNS
set to Automatic or Off while connected if you are diagnosing a failure — and
put it back afterwards. Do not treat a Private DNS change as a fix for the
tunnel DNS path.

### Battery optimization and OEMs

The foreground service is the primary defence, but Android and some vendors
still delay or kill background work. **Settings → Battery optimization**
shows the real state and opens the system page; setting Kumiho to
**Unrestricted** (or the vendor's equivalent) helps. Some OEM skins also delay
or refuse Always-on VPN starts after a reboot, or restart the service late.
Kumiho reflects what actually happened and never claims enforcement the OS did
not provide. If Always-on does not start after a reboot, check the vendor's
auto-start/background list before filing a Kumiho bug.

### Notification is missing

The status notification lives in the **Connection status** channel
(low-importance, silent, ongoing) and only appears while the service is in the
foreground. If notifications are off, the tunnel still runs but Android cannot
show the status or its **Disconnect** action. Use **Settings →
Notifications → Open notification settings** and allow the channel. Sign-in
prompts and one-off connection failures use the separate, default-importance
**Sign-in and connection alerts** channel. The status notification has
**Disconnect** and **Open**, and deliberately no **Connect**.

### Quick Settings tile is missing or does nothing

Add **Kumiho** from the Quick Settings edit screen. The tile's label is always
`Kumiho`; its subtitle (Connected · location, Connecting…, Proxy only, Sign in
required, VPN permission needed, and so on) needs **Android 10 (API 29) or
newer** — on Android 8.0–9 only the tile's active/inactive state and label are
shown.

A tile tap **connects the saved selection** (the engine's persisted server,
or REC if none is saved) or disconnects an active session. It never starts
proxy-only; the redesigned phone has no proxy-only toggle, though it can still
inspect or disconnect a session the engine reports as proxy-only. The first
tap that needs VPN consent opens Android's dialog; when the grant is really
returned, the connect completes on the tile's next listening pass or on a
re-tap. A second tap while a connect is in flight is ignored, and a signed-out
or unavailable tile opens the app instead of attempting a doomed connect. The
tile can disconnect an existing proxy-only session (it shows *Proxy only*).

### Home-screen widget is missing or stale

Add **Kumiho toggle** or **Kumiho status** from the launcher's widget picker.
Both are phone widgets; Android TV launchers do not host home-screen widgets.
The widgets repaint on service changes rather than on a timer. After Android
kills the app process they can show the last painted frame until the service
reports again — open the app once. If a widget stays blank, check that the
palette loads (open the app; a palette error is shown there), then remove and
re-add the widget.

### VPN permission was revoked

Revoking Kumiho's VPN access in Android settings ends the session: the service
tells the engine to revoke, refreshes the status, removes the foreground
notification and stops. The dashboard then shows **VPN permission needed**;
the next connect asks again. Nothing is silently re-established.

### The engine will not start

If every screen says *The local engine is unavailable* or *Kumiho cannot
start*, close Kumiho from the recents screen and open it again. This is a
process-level failure (the embedded engine could not start), not a network
problem; Diagnostics cannot run without the engine, and the app never fakes a
report.

### A location change did not apply

The app allows one session at a time. A location selected while connected is
saved for the next connection and the current session keeps its server and
exit IP; disconnect on Home, then connect again. The same is true for split
tunneling and route exclusions.

### The sign-in fails with a captcha

Firefox Accounts sometimes presents an interactive captcha. The native
password flow solves the Fastly proof-of-work/PAT/clientmetrics challenges
itself and shows an image captcha inline when Mozilla insists on a human: type
the characters, then tap **Verify**. A wrong answer returns a new image in the
same attempt. If the image cannot be shown or read, tap **Use the browser
instead**; Kumiho continues the same sign-in in the full-screen **Mozilla
account** page, which can complete the challenge, and the app intercepts the
HTTPS success redirect when it finishes. If the in-app page cannot be created,
Kumiho opens the URL in a Custom Tab and reveals the **Redirect URL** field;
copy the complete URL from the Firefox Accounts success page and paste it
there. The browser-first **Continue in browser** button remains available.

### Uninstalling and removing state

`adb uninstall dev.benyamin.kumiho` (or Settings → Apps → Kumiho → Uninstall)
removes the app and all of its private state — tokens, relay token, settings,
logs, cached server list and split selection. A debug build
is
`dev.benyamin.kumiho.debug` and is removed separately. If you used Always-on
or lockdown, turn them off in Android's VPN settings first: an uninstalled VPN
app leaves the system setting pointing at nothing and, under lockdown, can
leave you without network access. Uninstalling does not touch the desktop
daemon or your Firefox Account.

## Limitations

- **IPv6 is captured and blackholed**, not tunneled. The in-tunnel resolver
  answers `AAAA` queries empty (NOERROR with no records) and strips `AAAA`
  from `ANY` replies, so an app that tries IPv6 first falls back to IPv4
  without waiting for a timeout. There is no IPv6 leak, but there is also no
  IPv6 connectivity.
- **English and Persian UI only.** The TUI, CLI and English docs stay in
  English; no other language ships in v1.9.0.
- **No launcher long-press shortcuts**; the home-screen widgets and Quick
  Settings tile are the fast paths.
- **No silent or store-delivered updates.** Kumiho checks GitHub at launch and
  can download and hand an APK to Android, but Android always asks for the
  final install confirmation. Debug builds and releases without an APK asset
  fall back to the release page.
- **Sideload only** — no Play/F-Droid distribution, so no store update
  channel.
- **The Quick Settings tile's first consent needs one extra step** (the
  dialog cannot be awaited from a tile), and **API 26–28 tiles have no
  subtitle**.
- **OEM Always-on and battery managers** can delay or refuse starts; Kumiho
  cannot override them.
- **Proxy-only has no VPN interface**, so per-app split and Always-on
  interface behaviour do not apply in that mode; the local proxies are
  loopback-only, unauthenticated and device-wide.
- **Non-DNS UDP is blocked** inside the tunnel (QUIC/HTTP3 falls back to TCP;
  VoIP and games may not work). DNS over the SOCKS5 proxy is the exception.
- **Physical acceptance is a partial pass with user-accepted exceptions.**
  The signed Android releases are published, but physical acceptance for
  v0.6.0 through v1.1.0 is still pending and the untested checklist items
  remain exceptions; see [android-testing.md](android-testing.md).

## Desktop parity

The app is a client for the same engine. This is the intended parity map; the
"Status" column says how it is delivered on Android, not that a physical
sign-off has happened.

| Desktop / CLI ability | Android equivalent |
|---|---|
| Setup wizard | Four-step setup: consent, sign-in, permissions, Always-on |
| FxA browser sign-in (captcha, TOTP, unblock) and password fallback | Full-screen in-app **Mozilla account** WebView with redirect interception, plus paste and native Compose password/2FA with an inline image captcha and a same-attempt browser fallback over the same engine |
| Multiple accounts and labels | Settings → Account list/add/rename/remove/re-auth; rotation stays in Settings → Connection |
| Logout | Settings → Account confirmation, `logout`, clears every account; the signed-out group offers browser and password sign-in |
| Connect/disconnect, saved/REC selection | Ledger hero and single pinned power action; Locations selects the next server |
| Per-connect location, proxy-only, kill-switch choice | Locations selection, Settings → Connection/Region and Android VPN/OS lockdown controls |
| Status rows | Ledger hero, rates panel and connection-facts panel: flag/location, server, exit IP, DNS, IPv6 and quota |
| Locations flat server list, refresh and Ping all | Selection summary, flat card rows with real flags, matched Refresh/Ping all, real-edge ping with `ping_done` completion, deferred speed order, locked footer |
| Control-plane relay, HTTP 451 handling and `allow_locked` | Region settings (URL, write-only token, Test relay) and the Locations locked footer |
| Desktop runtime settings, overrides/reset | Settings groups with 22 engine rows (21 writes and the Test relay action) and the 2 Android-owned rows, override chips and Reset |
| Theme/accent/update check | App settings, a launch/manual GitHub check and a consented in-app update when an APK asset exists |
| Account sign-in and sign-out | Settings → Account group (phone and TV) |
| Logs: 2000 lines, filter/follow/search/clear/export | Fixed-height Logs console, compact toolbar, share sheet and a log file |
| Diagnostics: doctor, copy, cleanup | Diagnostics with verdict hero, attention cards and settings actions, grouped checks, Copy details and Reset local state (TV also shows the Android facts card) |
| Tray/lifecycle/window | Foreground service, notification, Quick Settings tile, Always-on |
| Kill switch/autoconnect | Read-only Always-on/lockdown rows and Android VPN settings |
| Split tunneling | Off / Exclude / Include with a per-app picker |
| IPv6 | Captured and blackholed; DNS answers `AAAA` empty |
| Local SOCKS/HTTP proxies | Engine settings rows with a device-wide warning |
| Version/update | App and engine version, launch/manual check, consented APK install |
| Crash/diagnostics | Local `crash.log` replayed into the engine log |
| No telemetry/backups | No telemetry, no backup, no-backup token storage |
| Protocol v1 / desktop untouched | No IPC change; the mobile facade and Android provider are additive |

All four location surfaces — Android phone, Android TV, the Windows GUI and
the TUI — use the same flat server-only list, country/city/hostname order,
one Ping all action and speed order that switches only at completion. The
Android phone and TV draw each server as its own house card (v0.9.1). The GUI
dashboard's native country select is intentionally text-only with a real flag
beside it (D39); the TUI keeps emoji flags.

## Related documentation

- [android-testing.md](android-testing.md) — toolchain, AAR, tests, APK
  verification and the physical acceptance checklist.
- [usage.md](usage.md) — the desktop CLI, TUI and settings reference.
- [troubleshooting.md](troubleshooting.md) — desktop troubleshooting and
  `kumiho doctor`.
- [install.md](install.md) — Linux and Windows installs.
