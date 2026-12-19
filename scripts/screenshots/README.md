# README screenshots

Actions → **Screenshots** → **Run workflow** captures the complete README set
without a local toolchain. The `desktop` job runs `capture.sh` for the English
GUI/TUI images and the Persian GUI subset; the `android` matrix runs
`scripts/android-capture.sh` on the phone and TV emulators. Download the
`desktop-captures`, `android-phone-captures` and `android-tv-captures`
artifacts, then copy the files in the tables below into `screenshots/`. The
local instructions remain the fallback.

`README.md` embeds only the home screen per platform. The Windows GUI, Android
phone and Android TV homes show Light, Dark and OLED variants; the Linux TUI
has no theme setting and uses one capture. The remaining committed captures stay
available for review and `README.fa.md`.

`capture.sh` regenerates the ten English desktop images under `screenshots/`
and, with `--lang fa`, the Persian review matrix:

- `screenshots/windows-gui/` — the real GUI assets served by the Windows
  WebView2 shell, captured in the Linux dev harness at 1280×800. The English
  README's dashboard uses the Light, Dark and OLED variants; the remaining
  English captures use OLED, and the Persian subset stays Dark. The images are
  the app content; the native Windows title bar and tray are not included.
- `screenshots/linux-tui/` — the real Bubble Tea views, rendered from
  `internal/tui/capture_test.go` with fixed sample data at 100×28 and framed
  as a terminal window. The TUI stays English.
- `screenshots/fa/windows-gui/` — the committed Persian GUI subset: dashboard
  and settings.
- `screenshots/fa/android-phone/` and `screenshots/fa/android-tv/` — the
  committed Persian phone and TV subset, produced by the instrumented tests
  below.

Run from the repository root:

    scripts/screenshots/capture.sh

The script rebuilds the web harness with the v1.0.0 UI target label (override
with `KUMIHO_CAPTURE_VERSION`), starts it on `0.0.0.0:7407`, and restarts it
before each screen so a notice from one state cannot leak into the next. It
stops the harness when done. The label is a screenshot target, not an app
version bump.

## Persian captures

    scripts/screenshots/capture.sh --lang fa

writes the full Persian review matrix under `/tmp/opencode/fa-captures/fa`
(or `KUMIHO_CAPTURES_DIR` if set), including the dashboard, locations,
settings and Blocked region guide. It does not touch the committed English
images and does not capture the TUI.

    scripts/screenshots/capture.sh --lang fa --commit-subset

captures only the Persian GUI dashboard and settings and copies them to
`screenshots/fa/windows-gui/`; the English `screenshots/windows-gui/` set is
left alone. The full review matrix stays in `/tmp`; only the README subset is
committed.

The Persian phone and TV images are not produced by this script. Run the
instrumented screenshot tests below, pull the files, and copy:

| Output | Source |
| --- | --- |
| `screenshots/fa/android-phone/dashboard.png` | `fa-dashboard.png` |
| `screenshots/fa/android-phone/settings.png` | `fa-settings.png` |
| `screenshots/fa/android-tv/home.png` | `fa-tv-home.png` |

The other Persian phone/TV images stay in `/tmp/opencode/fa-captures` for the
review gate and are not committed.

## Prerequisites

- Go 1.27.1.
- Node 22+ and a primed Playwright cache. The GUI capture uses
  `scripts/visual/capture.mjs`; the TUI renderer uses `npx playwright
  screenshot`. The resolution order and cache setup are documented in
  `scripts/visual/README.md`.
- The real 4:3 GUI SVG flags under
  `internal/gui/web/static/flags/4x3/` and Noto Color Emoji, so the TUI
  country flags render as flags instead of fallback letters:

      sudo apt-get install -y fonts-noto-color-emoji
      fc-cache -f
      fc-list : family | grep -i 'Noto Color Emoji'

  The script fails early when `fc-list` cannot find the font. The harness
  itself serves the mock daemon only and needs no other system change.

## How it works

The GUI images come from the existing visual-review manifest:

| Output | Source |
| --- | --- |
| `windows-gui/dashboard-light.png` | `dashboard/light-connected.png` |
| `windows-gui/dashboard-dark.png` | `dashboard/dark-connected.png` |
| `windows-gui/dashboard-oled.png` | `dashboard/oled-connected.png` |
| `windows-gui/locations.png` | `locations/oled-speed-order.png` |
| `windows-gui/settings.png` | `settings/oled-settings-region.png` |
| `windows-gui/blocked-region.png` | `blocked-region/oled-prepared.png` |
| `fa/windows-gui/dashboard.png` | `fa/dashboard/dark-connected.png` |
| `fa/windows-gui/settings.png` | `fa/settings/dark-settings-region.png` |

`--lang fa` passes through to `scripts/visual/capture.mjs`, which pins the
catalog with `?lang=fa` and writes under an `fa/` subdirectory. The TUI side
runs the normal test package with `KUMIHO_TUI_CAPTURE_DIR` set, which makes
`TestCaptureViews` write raw ANSI for the dashboard, locations, settings and
Blocked region guide views. `render-tui.mjs` converts the SGR colour codes to
styled spans, draws the terminal frame, and asks Playwright for a full-page
PNG. It maps the TUI's ANSI accents (42, 203, 208, 214, 244) to the house
palette so the terminal and GUI captures sit together. The TUI sample data is
fixed and uses the reserved `example.com` domain, `user@example.com` and
TEST-NET-3 addresses.

The full visual-review output stays under `/tmp/opencode/captures` (English)
and `/tmp/opencode/fa-captures` (Persian) and is not committed; the script
copies only the selected desktop images into `screenshots/`.

## Android captures

The `Screenshots` workflow runs the same tests on the CI phone and TV
emulators. Download the artifact from the run and copy the files below; the
manual commands remain the local fallback. The workflow rewrites the debug
`app_name` to `Kumiho` before building, so the English TV capture never shows
`Kumiho Debug`.

Run the phone screenshots on the phone emulator and the TV screenshots on the
TV emulator. The AGP connected task uninstalls the app after the run, which
deletes its external files, so install the already-built APKs and run the
instrumentation directly:

    source scripts/android-env.sh
    adb -s emulator-5554 install -r android/app/build/outputs/apk/debug/app-debug.apk
    adb -s emulator-5554 install -r android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
    adb -s emulator-5554 shell am instrument -w \
      -e class 'dev.benyamin.kumiho.ui.dashboard.DashboardScreenshotsTest,dev.benyamin.kumiho.ui.locations.LocationsScreenshotsTest,dev.benyamin.kumiho.ui.settings.SettingsScreenshotsTest' \
      dev.benyamin.kumiho.debug.test/androidx.test.runner.AndroidJUnitRunner
    adb -s emulator-5554 pull \
      /sdcard/Android/data/dev.benyamin.kumiho.debug/files/dashboard-screenshots
    adb -s emulator-5554 pull \
      /sdcard/Android/data/dev.benyamin.kumiho.debug/files/locations-screenshots
    adb -s emulator-5554 pull \
      /sdcard/Android/data/dev.benyamin.kumiho.debug/files/settings-screenshots

Copy the theme home captures `t11-connected-{light,dark,oled}.png` to
`screenshots/android-phone/dashboard-{light,dark,oled}.png`, and the OLED
`t12-tree-oled.png` and `t13-app-oled.png` to
`screenshots/android-phone/{locations,settings}.png`.
For the TV, run `TvScreenshotsTest` on `emulator-5556`, pull `tv-screenshots`,
and copy `t13-home-{light,dark,oled}.png` to
`screenshots/android-tv/home-{light,dark,oled}.png` and the OLED
`t13-{locations,settings}-oled.png` to
`screenshots/android-tv/{locations,settings}.png`.

For the Persian phone set, run `LanguageScreenshotsTest` and pull
`language-screenshots-phone`:

    adb -s emulator-5554 shell am instrument -w \
      -e class 'dev.benyamin.kumiho.ui.screenshots.LanguageScreenshotsTest' \
      dev.benyamin.kumiho.debug.test/androidx.test.runner.AndroidJUnitRunner
    adb -s emulator-5554 pull \
      /sdcard/Android/data/dev.benyamin.kumiho.debug/files/language-screenshots-phone

For the Persian TV set, start the TV emulator, run
`LanguageTvScreenshotsTest` and pull `language-screenshots-tv`:

    adb -s emulator-5556 shell am instrument -w \
      -e class 'dev.benyamin.kumiho.tv.LanguageTvScreenshotsTest' \
      dev.benyamin.kumiho.debug.test/androidx.test.runner.AndroidJUnitRunner
    adb -s emulator-5556 pull \
      /sdcard/Android/data/dev.benyamin.kumiho.debug/files/language-screenshots-tv

The tests render the real Compose screens with fixed sample data at the
emulators' native sizes (1080×2400 phone, 1920×1080 TV). The phone captures go
through `AppShell` and the TV captures through `TvAppShell`, so the top bar, the
bottom bar (phone), the rail and the overscan frame (TV) are the ones the app
draws. The Persian suites set `LayoutDirection.Rtl` and a Persian localized
context, so the saved images show the same rail side and mirrored order as the
running app. The version rows read `BuildConfig.VERSION_NAME` with the debug
suffix stripped, so a regenerated capture never shows a stale release. The
English TV rail uses the debug `app_name`; for a release-like capture,
temporarily set it to `Kumiho` in
`android/app/src/debug/res/values/strings.xml`, rebuild the debug APK, then
restore the file after the test. The Persian TV capture uses `values-fa` and
already reads `Kumiho`.

The committed README copies are downscaled from those native captures to
540×1200 for phone and 960×540 for TV, matching the display widths; keep those
dimensions when refreshing the files.

The script leaves `dist/kumiho-gui-web-linux-amd64` built with the release
version label. Run `make build-web` to restore the normal git-describe build.

These images are documentation assets, not test fixtures: no test reads them
and the build gate does not run this directory.
