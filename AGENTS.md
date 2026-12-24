# AGENTS.md

Guidance for coding agents working in the Kumiho repository.

Kumiho is a Go daemon + TUI/CLI/GUI client for the Firefox-account VPN
entitlement, plus a native Android app with the same engine embedded in
process. The daemon owns the desktop tunnel; clients — the TUI, the CLI and a
Windows GUI — talk to it over local IPC. Supported targets: **Ubuntu 24.04
LTS** (amd64/arm64, systemd + Unix socket), **Windows 11 amd64** (service +
Wintun + named pipe), **Android 8.0+** (arm64-v8a/armeabi-v7a, sideloaded
`VpnService` app over gomobile) on phones and Android TV/Google TV. Read
[README.md](README.md) first; the protocol and design live in
[PLAN.md](PLAN.md), user documentation in [docs/](docs/) (Android:
[docs/android.md](docs/android.md),
[docs/android-testing.md](docs/android-testing.md)).

## Commands

Everything is cross-compiled with vendored dependencies; no network access is
needed to build or test the Go tree. The Android AAR bind is the exception: it
builds the pinned gomobile and gobind tools from the Go module graph, so a cold
machine needs the module cache once (see
[docs/android-testing.md](docs/android-testing.md)).

    make build          # linux/amd64   -> dist/kumiho-linux-amd64
    make build-arm64    # linux/arm64   -> dist/kumiho-linux-arm64
    make build-windows  # windows/amd64 -> dist/kumiho-windows-amd64.exe + dist/kumiho-gui-windows-amd64.exe
    make build-gui      # windows/amd64 -> dist/kumiho-gui-windows-amd64.exe
    make build-probe    # windows/amd64 -> dist/kumiho-gui-probe-windows-amd64.exe
    make build-web      # linux/amd64   -> dist/kumiho-gui-web-linux-amd64 (dev harness)
    make android-setup  # install JDK 17, SDK 36 + 37.2, NDK 28.2, gomobile
    make android-aar    # android/arm + android/arm64 -> android/app/libs/kumiho.aar
    make android-aar-emulator  # android/amd64 -> android/app/libs/kumiho-emulator.aar
    make android-debug  # AAR + debug APK
    make android-test   # JVM tests + lint + debug APK
    make android-emulator-test  # connected tests (emulator running)
    make android-tv-emulator-test  # connected TV tests (Google TV AVD running)
    make android-release KUMIHO_VERSION=0.7.2 KUMIHO_EXPECT_CERT_SHA256=<sha256>
    make android-verify # verify every release APK in dist/
    make test           # go test ./...
    make test-integration  # go test -tags integration ./... (real endpoints)
    make lint           # gofmt check + go vet ./...
    make vet            # go vet ./...
    make fmt            # gofmt -w over the tree (skips vendor/)
    make clean          # remove dist/

The Go version is pinned in `go.mod` (1.27.1). Every commit must leave this
gate green:

    make lint && make test && go test -race -count=1 ./... && make build && \
      GOOS=windows GOARCH=amd64 go vet ./... && \
      GOOS=windows GOARCH=amd64 go build ./... && \
      GOOS=android GOARCH=arm64 go build ./...

Android app changes additionally leave the app gate green:

    make android-test
    # emulator only (AVD kumiho-api36, x86_64, booted):
    make android-emulator-test

The Android app compiles against SDK 37.2 while `targetSdk` stays 36 (the
pinned Compose/Core/Lifecycle/Navigation releases require `minCompileSdk 37`);
the AAR is built with `-androidapi 26`. Gradle never runs Go, so the AAR must
be built first; the `make` targets do that. The unit/lint/assemble and
connected suites are the `android` CI job, not part of the Go gate above; run
them locally for any change under `android/`, `mobile/` or
`internal/platform/android/`. See [docs/android-testing.md](docs/android-testing.md).

## Dev scripts

- `scripts/install-release.sh` — one-command Linux install of the newest
  published release; verifies the release `SHA256SUMS` and runs the bundled
  `install.sh`. Supports `--version vX.Y.Z` and forwards `uninstall`/`--purge`.
- `scripts/dev-env.sh`, `scripts/dev-env.ps1` — point `KUMIHO_CONFIG`,
  `KUMIHO_STATE`, `KUMIHO_TOKENS` and `KUMIHO_RUNTIME_DIR` at a scratch dev
  directory (`~/.local/state/kumiho-dev`, `%TEMP%\kumiho-dev`); source them
  before running a foreground daemon from `dist/`.
- `scripts/dev-daemon.sh start|stop|log` — Linux dev daemon as root with a
  file log (production capabilities live in the systemd unit).
- `scripts/dev-gui-web.sh start|stop|log` — Linux GUI web harness
  (`make build-web`) on `127.0.0.1:7407` (dashboard-registered; override the
  port with `KUMIHO_GUI_WEB_PORT`, opt into LAN access with
  `KUMIHO_GUI_WEB_BIND=0.0.0.0`, which requires the tokenized URL the log
  prints), serving the real UI assets in a browser against the mock daemon;
  the `/dev` panel drives scenarios, latency and failures.
- `scripts/watchdog-retest.sh` — live watchdog heal check against a real edge
  (`ss -K`, needs root).
- `scripts/android-setup.sh [--check] [--ci]` — install or verify JDK 17,
  SDK 36 + 37.2, build-tools 36.0.0, NDK 28.2.13676358, the API 36 x86_64
  system image, the pinned gomobile and the Gradle wrapper bootstrap. It
  selects the pinned NDK for the build and, in CI, exports it through
  `GITHUB_ENV`; `scripts/android-env.sh` exports the same toolchain for a
  shell.
- `scripts/android-build-aar.sh [--emulator]` — build the git-ignored gomobile
  AAR that Gradle links (`make android-aar` /
  `make android-aar-emulator`), compiling `gomobile`/`gobind` from the
  `go.mod`-pinned revision first.
- `scripts/android-verify-apk.sh <apk>` — release gate for badging, ABI,
  16 KB alignment, arm64 `p_align`, signature and universal size; accepts
  `KUMIHO_ALLOW_UNSIGNED=1` for an unsigned CI compile check.
- `scripts/android-release.sh` — with `KUMIHO_VERSION`,
  `KUMIHO_EXPECT_CERT_SHA256` and `android/keystore.properties`, build the
  AAR, sign the per-ABI and universal APKs into `dist/`, verify them against
  the expected certificate and print SHA-256.
- `scripts/android-connected-test.sh` — source the Android environment and run
  the connected suite; also the emulator action entry point.
- `scripts/android-capture.sh phone|tv [output-dir]` — install the debug APKs,
  run only the README screenshot test classes and pull the PNGs; the manual
  `Screenshots` workflow uses it.
- `scripts/screenshots/capture.sh` — regenerate the README's GUI and TUI
  screenshots; builds the web harness with a release version label (default
  `v1.0.0`, override with `KUMIHO_CAPTURE_VERSION`), restarts it on
  `0.0.0.0:7407` per GUI screen, and renders the
  TUI captures. The English README embeds only the dashboard/home capture per
  platform; Windows GUI, Android phone and Android TV show Light, Dark and OLED
  variants while the Linux TUI has no theme setting. The remaining captures
  stay committed for review and the Persian README. Remaining English Windows
  GUI and Android captures use the OLED theme (the Persian subset stays
  Dark/Light as documented in `scripts/screenshots/README.md`). Noto Color
  Emoji is required for the flag captures.
- `assets/readme-banner.png`, `assets/social-preview.png` — the OLED README
  top banner (1760×320, displayed at 880×160) and GitHub social preview card
  (1280×640, uploaded manually through the repository settings because GitHub
  has no API for it).

## CI jobs

- `.github/workflows/ci.yml`
  - `build-test` (ubuntu-24.04): vet, tests, race tests, `make build` and
    `make build-arm64` + version smoke, Windows/Android cross-builds,
    informational doctor smoke.
  - `windows` (windows-latest): vet, tests, CLI + GUI builds and version
    smokes, `install.ps1` parse check.
  - `android` (ubuntu-24.04): JDK 17 + SDK/NDK/gomobile, emulator AAR, JVM
    tests/lint/debug APK, the API 36 connected suite, an unsigned
    `assembleRelease`, and the verifier over the unsigned release APKs.
  - `android-tv` (ubuntu-24.04): the same JVM/lint/assemble build and the
    API 36 Google TV connected suite (`tv_1080p`, `scripts/android-tv-connected-test.sh`).
  - `android-debug-apk` (ubuntu-24.04): builds the device debug APK with the
    real arm/arm64 AAR and uploads it as the `kumiho-debug-apk` artifact for
    installing on a real TV.
- `.github/workflows/screenshots.yml` — manual `workflow_dispatch` capture of
  the README's desktop (Windows GUI, Linux TUI) and Android phone and TV
  screenshots; the desktop job runs `scripts/screenshots/capture.sh`, the
  emulator matrix runs `scripts/android-capture.sh`, and both upload the PNG
  trees as artifacts.
- `.github/workflows/release.yml` — on `v*` tags: builds linux/amd64,
  linux/arm64 and windows/amd64; packages zips (CLI, `kumiho-gui.exe`,
  `wintun.dll`, `install.sh`/`install.ps1`, systemd units, licenses including
  the WebView2 loader), builds and verifies the signed Android APKs with the
  five `ANDROID_*` secrets (including the certificate fingerprint), appends
  the APKs to `SHA256SUMS`, attaches all desktop and Android assets, and
  creates a **draft** GitHub release. The signing material is removed by a
  step trap and an `always()` step. The draft is published manually as the
  latest release after the Android phone and TV builds pass, so the
  `/releases/latest` compatibility links resolve; v0.7.2 and earlier remain
  prereleases. Hyphenated tags are not published.
  Assets use versioned primary names plus stable aliases for
  `/releases/latest` compatibility. User-facing download links (README,
  `README.fa.md`, release notes and handoffs) use the versioned primary names,
  never the stable aliases or an ad-hoc file share. The release description is
  built from the matching `CHANGELOG.md` section plus a download table. The
  manual checklist (including the repository About panel) is
  [docs/releasing.md](docs/releasing.md).
- The Android CI job and release steps are implemented and were exercised by
  the `v0.5.0` release on 2026-10-22, the `v0.5.1` release on 2026-10-23, the
  `v0.5.2` release on 2026-10-23, the `v0.6.0` release on 2026-10-24, the
  `v0.7.0` release on 2026-10-28, the `v0.7.1` release on 2026-10-30, the
  `v0.7.2` release on 2026-10-30, the `v0.8.0` release on 2026-10-30, the
  `v0.8.1` release on 2026-10-30, the `v0.8.2` release on 2026-10-30, the
  `v0.8.3` release on 2026-10-31, the `v0.9.0` release on 2026-10-31, the
  `v0.9.1` release on 2026-11-01, the `v0.9.2` release on 2026-11-02, the
  `v0.9.3` release on 2026-11-03, the `v0.10.0` and `v0.10.1` releases on
  2026-11-05, the `v0.10.2` release on 2026-11-06, the `v0.10.3` release on
  2026-11-09, the `v0.11.0` and `v0.11.1` releases on 2026-11-10, the
  `v0.12.0` language and RTL release on 2026-11-11, the `v0.12.1` release on
  2026-11-12, the `v0.13.0` release on 2026-11-12, the `v1.0.0` release on
  2026-11-13, the `v1.1.0` release on 2026-11-15, the `v1.1.1` release on
  2026-11-16, the `v1.2.0` release on 2026-11-17, the `v1.3.0` release on
  2026-11-27, the `v1.4.0` release on 2026-12-01, the `v1.4.1` documentation
  release on 2026-12-02, the `v1.5.0` design-system release on 2026-12-04, the
  `v1.5.1` phone and TV polish release on 2026-12-05, the `v1.6.0` design
  release on 2026-12-13, the `v1.6.1` glass chrome release on 2026-12-14, and
  the `v1.7.0` ClyTrade phone glass release on 2026-12-19, the `v1.7.1`
  accent-following glass pool release on 2026-12-19, the `v1.7.2` Android
  Fastest-card cleanup release on 2026-12-19, the `v1.8.0` Android phone
  redesign release on 2026-12-20, the `v1.8.1` phone polish release on
  2026-12-21, the `v1.8.2` phone menu and Home polish release on
  2026-12-21, the `v1.8.3` phone Home layout release on 2026-12-21, the
  `v1.8.4` phone Settings card and button release on 2026-12-21, the `v1.8.5`
  phone Settings Frosted buttons and header summaries release on 2026-12-21,
  the `v1.8.6` phone Diagnostics, Logs and account polish release on
  2026-12-22, the `v1.8.7` phone Logs Follow fix release on 2026-12-23, and
  the `v1.9.0` Android TV parity release on 2026-12-24;
  each release workflow uploaded the desktop and Android assets.
  See [docs/android-testing.md](docs/android-testing.md).

## Architecture map

- **Composition root**: `cmd/kumiho` → `internal/cli`;
  `internal/platform/auto` selects the OS provider once and injects it.
- **The engine is OS-free** (`internal/engine`): states, FxA/Guardian, server
  list, HTTP/2 CONNECT edge session, SOCKS, watchdog, exit check. It consumes
  the frozen `platform.Provider` seam (`internal/platform/platform.go`); do
  not add OS branches to it — platform behavior goes through the provider.
- **v0.4.0 engine helpers**: `internal/fastly` (Fastly challenge solver,
  stdlib only; isolated per-solve jar, cookies installed into the shared
  control-plane jar), `internal/tlsplit` (best-effort ClientHello
  fragmentation; `off|first-byte|sni`), and `internal/httpproxy` (loopback
  HTTP/CONNECT proxy). The engine owns their lifecycle: the SOCKS5 listener
  also serves the DNS-only `UDP ASSOCIATE` relay, and `http_proxy=on` starts
  the local HTTP proxy alongside the tunnel; both start and stop with the
  tunnel and stay out of the `internal/platform` seam.
- **In-tunnel DNS** (`internal/dns`): the resolver answers `AAAA` queries
  empty (NOERROR/NODATA) without resolving or caching them, strips `AAAA`
  from `ANY` replies, and leaves IPv6 blackholed on every platform.
- **v0.6.1 sign-in/accounts**: `internal/fxa` owns direct Firefox Accounts
  OAuth (authorization URL, PKCE S256, code exchange, profile lookup and
  best-effort refresh-token destroy) alongside the existing password client
  and refresh. The engine consumes it in `internal/engine/browser.go`: an
  in-memory flow with a ten-minute deadline, no listener, and start/status/
  complete/cancel commands; `login_complete` accepts the complete HTTPS
  success redirect URL.
  Clients only open the returned URL and poll `login_status`/
  `accounts_add_status`; desktop clients paste the success-page URL, while
  Android intercepts it in the in-app WebView. A challenged sign-in step is
  not terminal: the engine attaches a person solver and returns
  `step: captcha` with `captcha_image` (a `data:image/…` URL) while the
  asynchronous run waits; `login_captcha` carries the answer back, a wrong
  answer returns a fresh image, and an empty answer switches that same
  attempt to the browser flow. The run covers the password request, the 2FA
  methods (verify code, TOTP, unblock, session status, resend) and the token
  exchange; `Login2FA` is asynchronous for the same reason. The Windows GUI
  and the Android phone/TV app render the image inline; the TUI and CLI
  answer with an empty `login_captcha`. The engine can also drop the password
  pending state and return a `browser` step for the same email/account, so
  clients must accept `step: browser` from `login_password` and poll that
  flow. Browser sign-in uses the public Firefox for Android client
  `a2270f727f45f648` and its HTTPS success page. Password sign-in now uses
  the same client, the auth server's `POST /oauth/authorization` code endpoint
  and the OAuth form exchange at `/v1/token`; the legacy fxa-credentials
  `/oauth/token` exchange (`5882386c6d801776`) is only a fallback because
  Fastly hard-blocks it. `Tokens.ClientID` records the issuing client so each
  token refreshes through the right endpoint. A hard-blocked token exchange
  also continues in the browser flow. Resend is the additive
  `login_2fa {resend:true}` and replies with `code_sent`.
  `internal/webauth` is gone.
  `internal/engine/accounts.go` owns `accounts.json` v2 (five-account cap,
  labels, active id, `last_method`, FxA tokens, durable `reauth_required`) and
  migration from legacy `tokens.json`, which remains a synchronized rollback
  copy until logout; start removes accounts that only carry the superseded
  opaque `Browser` token. `internal/engine/rotation.go` owns opt-in
  before-connect quota rotation and the connected quota poller; it never
  rotates mid-session. `logout` best-effort destroys every stored FxA refresh
  token, then always clears local state.
- **v0.11.0 blocked-region first run**: `internal/engine/passfile.go` owns
  `pass.json` beside `tokens.json` (0600, atomic, account-bound, ten-minute
  TTL), cached-pass reuse while more than 60 seconds remain, startup cleanup,
  and deletion on logout/account switch. `internal/engine/region.go` owns
  `region_check` (six unauthenticated probes, 5 s each/20 s total) and
  `prepare` (server list → profile → pass, only the pass persisted).
  `internal/engine/connect.go` dials the control plane through the local
  SOCKS5 listener while a session is connected, direct otherwise, then retries
  once through the relay on HTTP 451; a failed connect after a prepared pass
  reports `bootstrap_required`. `region_check` reports the relay configured
  when `relay_url` is set; the token is optional. The reusable **Blocked
  region** guide leads with **Try Prepare now** (password sign-in and the
  automatic FxA sibling/Guardian doubled-path fallbacks), then another VPN,
  then the user's relay. It is a TUI modal, a GUI `#/blocked-region` route,
  and an Android app-scoped overlay shared by phone and TV; `kumiho prepare
  [--json]` and `kumiho guide` are additive CLI commands. Protocol v1 stays
  byte-compatible.
- **v0.12.0 language and RTL**: `internal/settings` owns the `language` key
  (`system`, `en` or `fa`, default `system`), shared by the Windows GUI and
  Android. GUI strings live in `internal/gui/web/static/i18n/{en,fa}.json`;
  Android strings live in `res/values/strings.xml` and
  `res/values-fa/strings.xml`, with Vazirmatn bundled for Persian. The Android
  root in `ui/App.kt` replaces `LocalContext` with a localized configuration
  context, so it must capture and re-provide
  `LocalActivityResultRegistryOwner`; otherwise setup's VPN and notification
  launchers throw before first paint. The Settings language row is keyed on
  `LocalLayoutDirection`: Material3 caches the segmented buttons' directional
  outline, so an RTL/LTR switch must remount it or the old corners remain.
  `README.fa.md` and `docs/translations/fa.md` are part of the release. The
  TUI, CLI and logs stay English.
- **v0.9.0 region truth**: `internal/relay` is an `http.RoundTripper` that
  sends a control-plane request through the user's Worker only after HTTP 451,
  with exactly one retry, the five-host allowlist and
  `X-Kumiho-Relay-Token`. Guardian FPN requests first retry Mozilla's doubled
  `/api/v1/fpn/` path; only a doubled 451 falls through to the relay. FxA
  requests (login, refresh and code exchange) retry the sibling
  `oauth.accounts.firefox.com` host on 451 before the relay; the FxA client's
  transport passes the primary host's 451 through so the relay wrapper cannot
  swallow it. A 451 is never handed to the challenge solver. `relay.token`
  lives beside `tokens.json` (0600) and is write-only across IPC.
  `internal/serverlist` evaluates the Firefox version and a JEXL subset
  (`versionCompare`, `env.country`), fails open and marks `locked` records;
  the engine hides them unless `allow_locked` is on.
  Real-edge ping opens a temporary CONNECT session per candidate (4 in flight,
  10 s each), caches RTTs for 30 minutes and closes each run with `ping_done`.
  Favorites and recents stay as engine state (`state.json`) and additive
  protocol commands for older clients; no current client surfaces them.
  Fastest resolves the minimum fresh RTT once and persists the actual server.
- **Platform seam** (`internal/platform/`): `linux/` (TUN + tun2socks, policy
  routing/SO_MARK, nftables kill switch, resolvectl DNS, netlink watch),
  `windows/` (Wintun device, IP Helper routes + interface DNS, dynamic WFP
  kill switch, IP Helper link watch + `GetIpForwardTable2`), `android/` (fd
  adoption, IPv6 blackhole, no-op net config, userspace tunnel DNS — the
  VpnService advertises a routed `10.8.0.1` answered in the tun2socks stack
  because apps cannot bind port 53; the OS VPN interface is built by the
  Kotlin `VpnService`, not by Go) and `unsupported/` stubs. Prefer additive
  interface methods over breaking the seam.
- **IPC**: `internal/ipc` is control protocol v1 (newline-delimited JSON) and
  must stay byte-compatible. v0.6.0 adds the additive command types
  `login_start`/`login_status`/`login_cancel`,
  `accounts_list`/`accounts_add_start`/`accounts_add_status`/
  `accounts_add_cancel`, `accounts_remove`, `accounts_use`,
  `accounts_update`, `accounts_set_rotation` and `accounts_info`; existing
  envelopes and fields are unchanged. v0.6.1 additively adds `redirect_url` to
  `LoginCompletePayload`; `code` stays in the struct for protocol shape, but
  the browser flow rejects it. v0.9.0 additively adds `favorite_location`,
  `clear_recents`, `settings_set` keys `allow_locked`/`relay_url`/
  `relay_token`, `relay_test`, the `fastest` connect/select field, cached
  `latency` and `allow_locked` in the locations reply, and the `ping_done`
  event; existing envelopes stay byte-compatible. The inline CAPTCHA adds the
  `login_captcha` command and `captcha_image` field additively; the resend
  path adds `resend` to `login_2fa` and `code_sent` to the login state
  additively; protocol v1 stays byte-compatible.
  `ipc.DefaultTransport()` selects the
  platform transport (`default_unix.go` / `default_windows.go`): Unix socket
  vs a `go-winio` named pipe with the `kumiho` group ACL. Windows `shutdown` is
  administrators-only (Linux root parity).
- **Windows GUI** (`internal/gui`, `cmd/kumiho-gui*`): a Windows-only
  (build-tagged `*_windows.go`) WebView2 shell + tray client, plus an untagged
  dev harness (`cmd/kumiho-gui-web`) and a support probe (`cmd/kumiho-gui-probe`).
  It is purely additive: a client over the same control protocol and platform
  transport that reuses `internal/doctor` and `internal/ipc`, so the engine and
  protocol v1 stay OS-free and byte-identical. The UI is hand-written
  HTML/CSS/JS embedded with `go:embed` and served from an in-process loopback
  server; `internal/gui/mock` backs the harness and the Go tests,
  `internal/gui/theme` computes the palette, `internal/gui/prefs` owns
  `gui.toml`. The five-item rail has no separate Account page: account
  management, Add account and the session-wide sign-out are the first Settings
  section (`js/account-section.js` plus `css/account-section.css`), and the
  page-level Refresh reloads the account projection. The harness binds
  `127.0.0.1:7407` by default (dev only, never released); a LAN bind is the
  `KUMIHO_GUI_WEB_BIND` opt-in and requires the per-run token.
- **Android app** (`mobile/`, `internal/platform/android/`, `android/`): the
  Go engine is embedded in the app process, not exposed over IPC. `mobile/`
  (module root, package `mobile`) is the gomobile facade: `Mobile.start`
  with a five-key paths JSON, `command` taking the same control-protocol v1
  JSON envelopes as the daemon, `palette`/`version`, and the Kotlin
  `DeviceBridge`/`Listener` callbacks. `scripts/android-build-aar.sh` binds it
  for `android/arm,android/arm64` (release) or `android/amd64` (emulator) into
  a git-ignored AAR under `android/app/libs/`; Gradle never runs Go. The app
  (`android/app/src/main/java/dev/benyamin/kumiho/`) is Kotlin/Compose:
  `vpn/` owns `KumihoVpnService`, the bridge, the interface spec, the
  coordinator, notifications and the QS tile; `widget/` owns the two
  phone-only home-screen providers, the pure `WidgetState` reducer and the
  transparent consent activity; `engine/` is the pure-JVM client
  over the facade; `ui/` is the shell and screens; `data/` holds DataStore
  preferences and split tunneling; `crash/` the local crash log;
  `diagnostics/` the Android facts. Browser sign-in is a full-screen in-app
  WebView over `accounts.firefox.com` that intercepts the HTTPS success
  redirect and submits the complete URL through `login_complete`;
  `ui/account/AccountBrowser.kt`
  is only the validated system-browser fallback when the WebView cannot be
  created, and the waiting card offers paste and password alternatives. WebView
  cookies persist across attempts and are cleared on sign-out.
  `ui/tv/` is the additive ten-foot shell (rail, TV focus surfaces, the page
  frame and in-app release browser) over the shared phone Compose screens;
  `TvTheme` supplies the TV type scale, Material 3 inset focus rings and
  `LocalKumihoTvMode`, so there is no second TV screen tree.
  `tv/TvEnvironment` selects it and
  `tv/TvChannelPublisher` publishes the best-effort Google TV channel. There
  is no Account destination on the phone or TV: account management, Add
  account and the session-wide sign-out are the first Settings group, and the
  entitlement/quota cards are gone. Settings has 24 catalog rows (22 engine
  rows, 21 writes plus the Test relay
  action, and 2 Android-owned read-only rows); the Region group owns
  `allow_locked`, `relay_url`, the write-only `relay_token` and `relay_test`,
  and a **Blocked region** guide action outside the catalog. Every phone
  Settings section starts collapsed and expanded rows are separate glass-sub
  cards; the collapsible Appearance section
  (`ui/settings/AppearanceSettings.kt`) owns
  theme, accent, font and the **Glass effects** switch; `data/GlassRepository`
  resolves that switch before the shell paints, and `ui/components/Glass.kt`
  owns the phone material. The app-scoped
  `GuideController`/`AppContainer.guide` overlay is shared by phone and TV and
  is opened from setup consent, Settings → Region and the dashboard notice.
  Locked visibility is shared engine state rendered by `LocationTree.rows`.
  The app-scoped `update/UpdateManager` owns the
  launch check (24 h throttle), the consented ABI APK download, SHA-256 and
  package/version verification and the system-installer hand-off;
  `ui/update/UpdatePromptHost` is the shared phone/TV consent dialog. Debug
  builds keep the release-page check.
  `res/xml/network_security_config.xml` permits cleartext only for
  `127.0.0.1`/`localhost`, while app-wide cleartext stays off. The Android
  provider adopts the detached
  fd, drops IPv6, leaves interface route/DNS work to Kotlin and answers the
  advertised tunnel DNS in userspace (apps cannot bind port 53).
  Protocol v1, `internal/ipc`, the daemon and the desktop clients are
  untouched and stay byte-compatible. The v1.8.0 phone redesign (`ui/dashboard/
  LedgerHome.kt`, `DashboardScreen.kt`, `locations/`, `logs/`,
  `diagnostics/`, `settings/`, `setup/`, `guide/BlockedRegionGuide.kt`,
  `update/UpdatePrompt.kt`) keeps the 64dp glass top bar, 80dp
  Home/Locations/More bottom bar, More sheet, type scale and collapsible
  Appearance.
  Phone Home has the Ledger hero, one pinned power action and vertically
  stacked connection facts; its scroll column fills the viewport, spreading
  spare height evenly around the panels with a 12dp minimum gap, and the
  traffic panel carries no offline waiting hint; phone Locations removes
  search and pairs Refresh
  with Ping all, with auto-sized one-line server hosts; phone Logs is a
  fixed-height rung-1 `LazyColumn` console under a compact level/Follow
  toolbar, search field and health line (level labels All/Debug/Info/Warn/
  Error, auto-dismissing glass-menu toasts); dragging the list pauses Follow
  from its interaction source, tapping Follow scrolls to the newest entry,
  and following waits while search is open; Diagnostics leads with
  a verdict hero (short version and localized metadata), attention cards with
  plain text settings actions and grouped checks; the phone Blocked-region
  guide is a
  state-honest glass sheet (Option 1 Selected/prepared only when a pass
  exists); Setup uses glass chrome, segmented progress and a measured action
  bar; the update prompt uses the version-chip dialog on phone and TV. TV
  renders the shared phone screens inside the ten-foot shell: `TvTheme`
  supplies TV type and Material 3 inset focus rings, `TvScreenFrame` adds the
  page title, `AppearanceSettings` hides the phone-only glass switch,
  Diagnostics keeps the TV Android facts card, the Blocked-region guide renders
  full-screen, and TV keeps an in-app WebView release page. There are no
  parallel TV screens or dialogs.
- **Deliberate OS branches outside the seam** (all small and paired):
  `internal/cli/doctor.go` (`runtime.GOOS` branches) plus
  `doctor_{windows,other}.go` (doctor checks),
  `internal/cli/service_{windows,other}.go` (SCM host vs foreground),
  `internal/daemon/sink_{unix,windows}.go` (log sink),
  `internal/tui/export_*.go` and `prefs_*.go` (per-user paths), and
  `internal/netcfg/exec_*.go` / `mark_*.go`. `kumiho cleanup` reaches
  `Cleanup`/`CleanupStale` through interfaces, not OS switches.
- **Settings/paths**: `internal/settings` owns the per-OS config/state/tokens
  layout plus the `KUMIHO_*` overrides; `accounts.json` lives beside
  `tokens.json` (the legacy rollback copy). The Android app passes its own
  app-private paths (`filesDir`, `noBackupFilesDir`, `cacheDir`) through the
  facade.

## Design

- Palette: skill `design` — six accents, default blue; pure-grey house
  neutrals (Light `#fcfcfc`, Dark `#141414`, OLED `#000000`; rungs
  `#ffffff/#f5f5f5/#eeeeee/#e7e7e7/#e2e2e2` and their dark/OLED ladders),
  retinted 2026-12-13
- Direction: Full — Light / Dark / OLED, six accents, App / System font
- Font setting: App (JetBrains Mono with Vazirmatn) or System (platform UI
  font) in Windows GUI Settings and Android phone/TV Settings; sizes, weights
  and the closed type scale do not change
- Themes: Light / Dark / OLED; first run follows prefers-color-scheme; OLED opt-in
- Type: JetBrains Mono for Latin/UI, Vazirmatn for Persian; one family per
  script, closed 12/14/16/20/24/32 scale (v1.5.0 design pass)
- Flags: Android phone/TV and the Windows GUI use the bundled real 4:3
  `flag-icons` assets; the TUI keeps country-flag emoji, an approved departure
  from design ban 3 (v0.5.1). The GUI dashboard keeps its native `<select>`
  with text-only option labels; a real flag sits beside the selected country
  (v0.8.0 D39).
- TV: Compose for TV type scale and remote-first focus (larger type, focus
  ring, overscan-safe frame) is an approved form-factor departure, not a
  second palette. TV assets: `tv_banner`, `ic_launcher_tv`, channel logo.
- Accent feature panel: one `primary-surface`/`primary-line` panel per screen
  for the primary object (dashboard connection deck, selected-location
  summary, guide hero, diagnostics summary, account strip); actions inside it
  stay tonal/text, never a filled primary button.
- Buttons (approved 2026-12-21, Settings Frosted study): filled primary,
  borderless glass-tint tonal, quiet on-surface text for dismiss/cancel, and
  a 14% loss-tint danger wash with loss text (no outline). Shared
  `KumihoTonalButton`/`KumihoDangerButton` and `KumihoQuietButton` carry it.
- Surface rungs: inputs rung 1, cards rung 2, menus rung 3, dialogs rung 4;
  bordered layers use `outline-variant`, grouped-row dividers use
  `outline-soft`.
- Locations: Android phone and Android TV draw every server as its own house
  card (rung-2 fill, or the tint-only glass sub on the phone; 1 dp
  outline-variant hairline, 12 dp radius, 8 dp gaps); the selected row adds
  the primary-line outline and a check, and the TV card keeps the focus ring
  as its only inner outline (v0.9.1, rung/type updated v1.5.0, phone glass
  2026-12-13).
- Phone glass (issue #4, Android phone only; redone to ClyTrade v0.13.3
  2026-12-18; accent-following pool per ClyTrade v0.13.7 2026-12-19): one
  static quiet field behind the whole phone app (`ui/components/Glass.kt`,
  `GlassRoot`/`GlassBackdrop`): the theme background, one centered accent
  pool (`circle 62dvh at 50% 46%`, stops 0% / 52% / 78%; the active
  accent's theme primary — Light uses the light primary, Dark/OLED the dark
  primary — at fixed per-theme alphas Light `.32` → `.15`, Dark `.141` →
  `.05`, OLED `.09` → `.032`; default blue reproduces the original values
  Light `rgba(53,99,156,.32)` → `.15`, Dark `rgba(125,174,236,.141)` →
  `.05`, OLED `rgba(125,174,236,.09)` → `.032`), a circular
  vignette (`circle 75vmax at 50% 46%`, transparent 55%; Light
  `rgba(28,28,28,.16)`, Dark/OLED black `.45`) and ClyTrade's exact SVG
  `feTurbulence` (`baseFrequency=0.9`, one octave, `stitchTiles=stitch`,
  `saturate=0`) rasterized to `res/drawable-nodpi/glass_grain.png` (640 px,
  from a scaled `viewBox` whose 160-unit filter region aligns `stitchTiles`
  with the tile border; verified wrap-seamless), tiled at 160 dp at 4% Light
  / 3% Dark/OLED.
  The grain is mean-neutral with per-pixel alpha; the pool follows the
  active accent's theme primary at those fixed alphas (blue default) and
  updates with the accent setting. One
  9 dp blur tier (`9dp saturate 115%`) for chrome, panel, sheet and menu;
  sub, tint, field and track are fill, 160deg sheen and hairline only.
  ClyTrade v0.13.7 tokens copied per theme: `glass-panel` (Light white
  .36, Dark/OLED `#141414` .14), `glass-sheet` (white .74, .14, .14),
  `glass-menu` (.64, .68, .68), `glass-chrome` (.64, .68 `#141414`, .68
  black), `glass-panel-sub` (.24, `.10` `#0a0a0a`, .10), `glass-tint`
  (.18, .055, .06), `glass-tile` (.045, .045, .06), `glass-hover`,
  `glass-sheen`/`glass-sheen-sub`, `glass-edge`, control
  sheen/soft/edge/shade, and the exact CSS lifts (`GlassLift`: panel/sheet/
  menu `0 14px 36px` `.07`/`.22`/`.22`, sub/field/track `0 2px 10px` `.12`,
  chrome two layers Light `0 8px 20px -6px .16, 0 2px 6px .04`, Dark
  `0 10px 24px -8px .50, 0 2px 8px .24`, OLED `0 8px 20px -6px .35,
  0 2px 6px .18`). Lifts use a custom exterior-only Gaussian shadow: the
  spread-adjusted shape is offset, blurred with Android `BlurMaskFilter` at
  the CSS blur radius's converted mask radius, and the surface outline is
  cleared from the alpha layer so no shadow bleeds under translucent
  sub/field/track fills; negative spread insets the shape and positive
  spread expands it; tint/tile cast none and glass-off drops lifts. Lit top
  edges and control edge/shade lines are inset one full 1 dp border inside
  the outer hairline. A sheet, dialog or menu samples the whole-screen Haze
  source across its window; page cards sample the quiet field. Chrome is
  one floating stack: the shell top bar (`KumihoTopBar`) and bottom
  bar/rail use the glass-chrome fill, blur and panel sheen with one chrome
  stack lift; the top bar floats over scrolling content, the scroll areas
  are offset by the chrome height through `LocalShellInsets`, and stacked
  bars draw only the 1 px `outline-soft` divider between them — the last
  bar has no border in glass-on. The floating chrome samples scrolling
  content where the list viewport spans beneath it (Settings, Diagnostics,
  Dashboard top), while screens with pinned search/toolbars or pinned action
  bars (Locations, Logs, Split tunneling, Dashboard bottom bar, setup action
  bar) sample the quiet field behind chrome (documented departure).
  Off/unavailable restores opaque
  `surface-container-low` bars with per-bar `outline-soft` hairlines and
  drops the stack lift. Sheets and dialogs share ClyTrade's 50% modal
  scrim (`GlassScrimAlpha`; sheet `scrimColor`, dialog window
  `setDimAmount`) and the sheet Haze effects bake that 50%
  black scrim into the sampled backdrop before the sheet fill; menus get
  no scrim. Overlay windows (dialogs, sheets, dropdown menus, the browser
  dialog) capture and re-provide `LocalContext`, `LocalConfiguration` and
  `LocalLayoutDirection` inside their content (`rememberOverlayLocals`/
  `ProvideOverlayLocals`) so Persian strings and RTL stay intact. The
  sheet drag handle is a 36 × 4 dp `outline-variant` pill with Material's
  22 dp vertical spacing and a localized `sheet_drag_handle` content
  description. Text fields put their label above the outlined box inside the
  same `BasicTextField` decoration (8 dp gap; house section label, uppercase
  Latin whose family follows the active App/System font choice via
  `kumihoSectionLabelStyle()` / plain Persian `labelMedium`, always
  `onSurfaceVariant`) so the label merges into the editable node's semantics,
  expose localized `field_error_invalid` error semantics when invalid, and
  apply `glassField` only to the input/outline box; Settings editor text
  fields also carry a semantics-only accessible name from their localized
  setting label; selected chips are solid primary without `glassTint`;
  unselected chips and the Logs Follow/Clear buttons use
  `controlOutlineColor()`.
  Coverage: panel cards (`KumihoCard` panel, dashboard rates/facts,
  diagnostics service/split, setup permission/always-on, browser waiting
  card), glass sheets (`GlassSheetBody`, 16 dp top radius), glass dialogs
  (`KumihoAlertDialog` rebuilt on `BasicAlertDialog` with the same layout),
  glass menus (`KumihoDropdownMenu`, a house `Popup` with an 8 dp anchor gap
  and no inner vertical inset so selected rows reach the menu edge), sub
  panels (grouped settings, locations server/fastest rows, guide cards,
  diagnostics checks, split mode cards and notice banners), control tint
  (chips, status chips, tonal buttons, account method badges, icon fallback
  tiles), glass fields on every input and glass-track segmented controls
  (solid primary active option with check). Control borders use `control-outline`
  (`outline-variant` glass-on, theme `outline` glass-off). Solid exceptions:
  switches, theme preview/selection cards, accent feature panels, the
  opaque rung-1 logs console and the WebView. The Settings **Appearance**
  block's **Glass effects** switch defaults on and resolves from DataStore
  before first paint; off hides the field, maps panel/sub/chrome to rung 2,
  sheet rung 4, menu/tint/track rung 3 and field rung 1, and switches
  control borders to the theme outline. Without backdrop blur the field,
  fills, sheen and lift remain and only the blur pass drops ("glass
  without blur"). `GlassTokensTest` pins the 22 tokens, the CSS lift
  geometry, every accent × theme pool RGB/alphas against the palette fixture,
  and control-outline/composite contrast. Deliberate departures:
  Settings enum rows keep the modal glass radio editor instead of
  ClyTrade's combobox listbox, the setup action bar samples the field
  rather than page content, and Persian screenshot captures run under
  `GlassRoot` with glass-on dialog and More-sheet shots plus glass-off
  overlay shots. GUI, TUI and TV glass remain out of scope.
- Phone appearance (2026-12-13): the Settings appearance block follows the
  ClyTrade anatomy: an info line, the `THEMES` eyebrow, one live theme card per
  theme with a solid real-token miniature, a three-per-row accent grid with
  real primary/secondary/tertiary triads, App/System font specimen cards, and
  the glass toggle. No apply button; every choice persists immediately.
- Departures: Ban 2 (glass surfaces) — approved app-wide for the Android phone
  app only; switches, theme preview/selection cards, accent feature panels, the
  logs console and the WebView stay solid; GUI, TUI and TV glass remain out of
  scope.
- Approved: 2026-10-15; locations redesign approved 2026-10-29; v1.5.0
  design-system pass 2026-12-04; glass home and App/System font approved
  2026-12-12; app-wide phone glass and the appearance rebuild approved
  2026-12-13; field grain and frosted chrome divider 2026-12-14; phone
  glass redone to ClyTrade v0.13.3 (floating glass chrome, dense menu/sheet
  fills, control-outline and full tier coverage) approved 2026-12-18;
  accent-following glass pool per ClyTrade v0.13.7 approved 2026-12-19;
  approved round-2 Android phone redesign (current shell/type/glass,
  restyled phone screens only) approved 2026-12-20

## Vendor policy

- Go dependencies are vendored under `vendor/` (`go mod vendor`); commit
  `go.mod`, `go.sum` and `vendor/` together. Builds and tests must not need
  the network.
- `third_party/wintun/` commits the signed Wintun 0.14.1 `amd64/wintun.dll`
  with its Prebuilt Binaries license and checksums so Windows builds stay
  hermetic (decision D11). It ships side-by-side with `kumiho.exe`; never
  embed it or load it from memory. Verify with
  `cd third_party/wintun && sha256sum -c SHA256SUMS`; the replacement
  procedure is in `third_party/wintun/README.md`.
- `github.com/jchv/go-webview2` (and its `jchv/go-winloader` dependency) is
  vendored for the Windows GUI; the build embeds Microsoft's WebView2Loader
  DLL from its `webviewloader/sdk/x64/` payload, so no loader DLL ships as a
  separate file. `third_party/webview2-loader/` keeps the Microsoft 3-Clause
  BSD license text (pruned from the vendored tree) and checksums; verify with
  `cd third_party/webview2-loader && sha256sum -c SHA256SUMS`.
- The Android gomobile AAR is a **build output**, never committed
  (`android/app/libs/*.aar` is ignored). It is rebuilt from the vendored engine
  by `scripts/android-build-aar.sh`; `golang.org/x/mobile` is a pinned Go tool
  dependency (`go.mod`/`vendor/` for `gobind`), and the AAR script compiles
  `gomobile`/`gobind` from that same module-cache revision. The emulator AAR
  (`x86_64`) is for tests only — never ship it.
- Android app dependencies (AndroidX, Jetpack Compose, Kotlin, kotlinx
  coroutines) are Maven artifacts resolved by Gradle from Google/Maven
  Central, not vendored. The versions are pinned in
  `android/gradle/libs.versions.toml`; `--offline` works after the first
  resolve. Their Apache-2.0/BSD notices are recorded in `NOTICE`.
- `scripts/flags/generate-android-flags.sh` renders the GUI SVGs directly at
  192×144. Size librsvg with `-width 192 -height 144`; its default 100×100
  square surface adds transparent top/bottom bands that look like padding
  inside every flag border.
- Update `NOTICE` when adding third-party code or binaries.

## Commit style

- One logical change per commit; every commit leaves the gate above green.
- Subject: `type: lowercase imperative summary`; types in use: `feat`, `fix`,
  `refactor`, `test`, `docs`, `ci`, `chore` (see `git log`).
- **Never push without being asked.** Do not create tags, amend published
  commits, force-push, or open PRs unless explicitly requested.
- `.superpowers/` and `.ai-state` are local scratch; keep them out of commits.

## T3 Code

T3 Code is the primary harness. Do not restart `kumiho.service`, its emulator,
or any Gradle build from a T3 thread; follow the service rules above.
