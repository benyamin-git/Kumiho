# Android TV

Kumiho ships one APK for phones and televisions. On a TV it uses the same
engine, `VpnService`, account store, split tunneling and diagnostics as the
phone app, with a ten-foot Compose for TV shell: a navigation rail (left in
English, right in Persian), a large focus ring and remote-only controls.

## Requirements

- Android TV / Google TV on Android 8.0 (API 26) or newer.
- An `arm64-v8a` or `armeabi-v7a` device with the standard Android TV
  launcher. The APK is sideloaded; there is no Play or F-Droid listing.
- A Firefox Account with an active Mozilla VPN entitlement.
- A remote with a D-pad and a select button. No touchscreen is required.

## Install

Build the debug APK on the development machine:

    make android-debug

Copy it to the TV and install it over ADB, or use a file manager:

    adb connect <tv-ip>:5555
    adb install -r android/app/build/outputs/apk/debug/app-debug.apk

The application id is `dev.benyamin.kumiho` for release builds and
`dev.benyamin.kumiho.debug` for debug builds. A release APK is produced by
`make android-release` with the signing certificate as described in
[android-testing.md](android-testing.md).

## Launcher presence

The manifest declares both `LAUNCHER` and `LEANBACK_LAUNCHER` and an
`android:banner`. The TV launcher therefore shows the Kumiho banner in the
apps row and on the home screen. `tv_banner.png` is 320×180 and
`ic_launcher_tv.png` is the 160×160 TV icon asset; keep both at their intended
aspect ratios when replacing them.

On Google TV the app also publishes a preview channel named **Kumiho** with
two cards:

- **Open Kumiho** — opens the dashboard.
- **Connect** — opens Kumiho and sends one connect request to the dashboard.

The channel is app-owned and best-effort: the launcher decides whether to show
it, and some launchers hide new channels until the app has been opened once.
The cards use the `kumiho://tv/open` and `kumiho://tv/connect` deep links.
Publishing never blocks startup and never crashes the app if the launcher
rejects it.

## First run

1. Choose **System**, **English** or **فارسی** in the inline language row at
   the top of the consent step, then accept it. The language row stays visible
   above the scrollable consent copy so the D-pad can reach it first. Continue
   runs the six-host region preflight; a blocked network opens the same
   **Blocked region** guide as the phone (a separate screen, not a fifth
   step).
2. Sign in with Firefox Accounts. **Continue in browser** opens the in-app
   WebView; the HTTPS Firefox Accounts success redirect is intercepted and
   returns to the app. If the WebView cannot start, use **Paste redirect URL
   instead** or **Use password**.
3. Grant the VPN permission and allow notifications.
4. Review Android's Always-on guidance. Always-on and lockdown are Android
   settings; Kumiho can open the right system page but cannot enable them.

After setup the TV shell opens on **Home**. The same account and settings are
shared with the phone app only if both use the same application id and the
same app-private data; a debug TV install is separate from a release phone
install.

## Remote navigation

- **Up/Down** moves inside the left rail and inside every list or dialog.
- **Left/Right** moves between the rail and the page, or between a row's
  actions.
- **Center/Select** activates the focused control.
- **Back** returns from a dialog or the More page. From a top-level tab,
  Back exits to the TV launcher.
- **Home / Locations / Settings / More** are the four rail tabs.
  **More** opens Logs and Diagnostics; account management is the first group
  of Settings, not a tab.
- Text fields (settings editor fields, the search field inside Logs and Split
  tunneling) open the system on-screen keyboard. Enter/Search closes the
  keyboard; the field keeps its value.

Every action on Home, Locations, Settings (including its Account group), split
tunneling, Logs and Diagnostics is reachable without a pointer. Focus is
never drawn only with colour: the TV theme gives every focused phone control
the 2 dp primary inset ring, and the shell rail controls also scale and gain a
border when focused.

## Language and RTL

The TV app shares the phone app's `language` setting (`system`, `en` or `fa`,
default `system`) and the same DataStore mirror.

- **Language row.** It is the first row of **Settings → Kumiho app** and it is
  also inline on the consent step. The three choices are **System**,
  **English** and **فارسی**; the current choice is checked, and **System**
  shows the resolved language in the note.
- **Immediate switching.** Changing the language rebuilds the TV context and
  the channel without reconnecting the tunnel or restarting setup.
- **RTL rail.** Persian puts the rail on the right and mirrors the rail order,
  focus movement, back/forward chevrons, dialogs and progress. Flags, the
  Kumiho banner/logo and the power glyph stay unmirrored.
- **Remote focus.** Moving between rail and content follows the visual
  direction: Right reaches the content from the right-side rail, and Left
  returns to it. The rail focuses the selected tab when a screen opens, so a
  programmatic open (for example the connect card) never leaves focus on Home.
- **Typography and values.** Latin and UI text use JetBrains Mono; Persian
  uses Vazirmatn with the TV type scale and more line height. Persian digits
  and Jalali dates appear in user-facing values, while IPs, ports, versions,
  hostnames, logs and diagnostic facts stay Latin and isolated.
- **System surfaces.** The Google TV channel and the status notification use
  the localized context after a change.

## TV behaviour

- The tunnel, watchdog, quota polling and account rotation run in the same
  foreground `VpnService` as on a phone. The TV app has no daemon.
- Split tunneling works exactly as on the phone, including the
  Kumiho-always-outside rule.
- Software updates work on the TV too: the launch check can download and
  verify the ABI APK, then Android's installer asks for confirmation. When
  there is no APK asset, or on a debug build, the Settings check opens the
  release page in an in-app WebView so a TV without a browser still shows the
  release notes and download link.
The TV shows the same Compose screens as the phone inside the ten-foot shell,
with the TV type scale and focus ring instead of the phone glass. Setup,
Home, Locations, Settings (including Account), Split tunneling, Logs,
Diagnostics and the Blocked-region guide all render that shared code.

- Home is the phone's Ledger screen arranged for the ten-foot viewport: the
  accent hero and traffic/rates panel on the left, the connection-facts panel
  on the right, and the single pinned **Connect**/**Disconnect** action below.
  A missing live value shows the em dash; the page fits without touch
  scrolling.
- Logs is the phone console: the level dropdown (**All**, Debug, Info, **Warn**
  (warnings and errors), Error) and **Following**/**Paused** pill on the left,
  Search and the overflow menu (**Share log file**, **Clear log**) on the
  right, the compact health line, and the fixed-height rung-1 console where
  each line copies. Dragging is touch-only; the toolbar and remote can toggle
  Follow, search and clear, and following pauses while search is open.
- The Locations tab has the same flat server-only list as the phone: a
  selection summary above the list (or beside it when the window is at least
  720 dp wide), matched **Refresh** and **Ping all** buttons, and one server
  card per entry with real 4:3 flags, the two-line `Country · City` /
  `hostname:port · protocols` body, latency or the selection marker, and a
  **Show locked locations** / **Hide locked locations** footer. There is no
  search field or search action. Locked rows carry a text **Locked** badge.
  The speed order applies only to the full list when the engine emits
  `ping_done`; there is no timer.
- Settings uses the phone's seven collapsible sections, each starting
  collapsed: **Account**, **Appearance**, **Kumiho app**, **Connection**,
  **Region**, **Android VPN** and **Advanced**. Every group header shows its
  icon, title and one-line live summary; selecting it expands its cards for
  D-pad traversal. The **Appearance** block has the live theme cards, the
  accent grid and the App/System font cards; the phone-only **Glass effects**
  switch is hidden on TV. **Region** carries the **Blocked region** guide
  action, `allow_locked`, the HTTPS `relay_url`, the write-only `relay_token`
  with Replace/Clear, and **Test relay** with its inline result. The guide is
  a full-screen, D-pad reachable page: hero actions, network hosts, the
  collapsible Option 1/2/3 cards and relay form, and the pass note.
- The update prompt uses the phone's version-chip dialog. When the release
  page needs to open on a TV with no browser, TV shows it in an in-app WebView.
- Diagnostics uses the phone verdict hero, attention cards and grouped checks,
  and appends the TV **Android facts** card.
- Proxy-only mode remains available but needs a local client; a TV usually
  has none, so the normal use is a full tunnel.
- IPv6 is blackholed, non-DNS UDP is blocked, and DNS runs as DoH inside the
  tunnel, exactly as on the phone. See
  [docs/android.md](android.md#limitations).

## Performance notes

- The TV shell renders on the device GPU with Compose for TV. Use the
  launcher's own frame rate as the reference; there is no TV-specific
  rendering path or WebView in the tunnel path.
- The flat location list and log console use lazy lists. Very large server
  lists or a log ring at its cap stay scrollable; focus movement is bounded
  by the visible list.
- The TV channel publish happens once per activity start on a background
  coroutine and does not touch the engine.

## Tests

Create and boot the Google TV AVD once:

    sdkmanager "system-images;android-36;google-tv;x86_64"
    avdmanager create avd -n kumiho-tv-api36 \
      -k "system-images;android-36;google-tv;x86_64" -d tv_1080p
    emulator -avd kumiho-tv-api36 -no-snapshot -gpu swiftshader_indirect &

Then run:

    make android-tv-emulator-test   # TV connected suite; phone tests skipped
    make android-emulator-test      # phone connected suite; TV tests skipped
    make android-test               # JVM tests, lint and debug APK

The TV screenshots are written by `TvScreenshotsTest` to
`/sdcard/Android/data/dev.benyamin.kumiho.debug/files/tv-screenshots` for
Home, setup, Locations, Settings, Logs, Diagnostics and the guide in Light,
Dark and OLED. Pull them with:

    adb pull /sdcard/Android/data/dev.benyamin.kumiho.debug/files/tv-screenshots

## Physical TV checklist (Sony X90L, API 31)

Run this after the app is installed and the TV is awake. It is the acceptance
list for a real device; the emulator covers navigation and rendering, not the
TV's own launcher or Wi-Fi behaviour.

- [ ] The Kumiho banner appears in the apps row and the home screen.
- [ ] The Google TV **Kumiho** channel shows **Open Kumiho** and **Connect**
      (allow time for the launcher to refresh, and open the app once).
- [ ] **Open Kumiho** opens the dashboard; **Connect** opens it and starts a
      tunnel when an account is signed in.
- [ ] Setup: consent, browser sign-in (WebView), VPN permission,
      notifications and Always-on guidance all complete with the remote.
- [ ] Home: connect, disconnect and reconnect from the single pinned action;
      the hero, rates and connection facts fit the ten-foot page.
- [ ] Locations: no search field or search action; matched Refresh and Ping
      all; real 48×36 flags; flat focusable server cards with one focus ring;
      select a server, inspect the speed order (Recommended first, failures
      last), and toggle the locked footer.
- [ ] Settings → Account: add, rename, remove and sign out.
- [ ] Settings: collapsed groups expand and collapse with the remote; theme,
      accent and font apply immediately; update check and the consented
      install flow, split tunneling, bypass, every engine row/dialog, and the
      Region URL/token/Test relay controls.
- [ ] Logs: level filter, search, Follow, clear and share/copy.
- [ ] Diagnostics: verdict hero, attention cards, Android facts card, re-run,
      copy, shortcuts and reset.
- [ ] Sleep/wake and a Wi-Fi drop keep the service and the watchdog healthy
      (the background probe's redial step).
