# Building, testing and releasing the Android app

This page is the maintainer's guide for the Android client: toolchain, AAR,
Gradle commands, APK verification, signing, release automation and the
physical acceptance checklist. The user guide is [android.md](android.md).

> **Status.** The app builds and both test suites are green on the current
> tree; the v1.0.0 CI run passed the JVM tests, lint, the debug APK and the
> API 36 phone and TV connected suites.
> Physical acceptance is a **partial pass with user-accepted exceptions** on a
> Galaxy S25 FE for v0.5.2; v0.6.0 through v1.1.0 physical acceptance is
> pending and the sign-off is recorded below. The release automation is
> implemented:
> `android-verify-apk.sh`, `android-release.sh`, the five Makefile targets, an
> Android CI job and Android signing steps in the release workflow. The scripts
> were exercised end to end with a throwaway signing key. The production-signed
> `v0.6.0`
> [release](https://github.com/benyamin-git/kumiho/releases/tag/v0.6.0) was
> published on 2026-10-24 with three Android APKs and `SHA256SUMS`; the `v0.5.2`
> release was published on 2026-10-23, `v0.5.1` on 2026-10-23 and `v0.5.0` on
> 2026-10-22. The production signing key and GitHub Actions secret values
> remain user-owned.

## Versions

| Piece | Pin | Where |
|---|---|---|
| App | `1.1.0`, `versionCode` 10100 | `android/app/build.gradle.kts` (`-PkumihoVersion`) |
| Package | `dev.benyamin.kumiho` (debug: `.debug`) | `android/app/build.gradle.kts` |
| minSdk | 26 (Android 8.0) | `android/app/build.gradle.kts` |
| targetSdk | 36 | `android/app/build.gradle.kts` |
| compileSdk | 37.2 | `android/app/build.gradle.kts` (the pins need `minCompileSdk 37`) |
| NDK | `28.2.13676358` | `android/app/build.gradle.kts`, `scripts/android-env.sh` |
| JDK | 17 | `scripts/android-env.sh` |
| Gradle | wrapper 9.6.0 | `android/gradle/wrapper/gradle-wrapper.properties` |
| gomobile | `golang.org/x/mobile/cmd/gomobile@v0.0.0-20261011034528-197770444867` | `go.mod` (built by `scripts/android-build-aar.sh`; setup may also install a copy) |

The Go version is the repository's `go.mod` (1.27.1). The app, the AAR and the
desktop binaries share one version: the Go build injects `internal/version`
and the Android build derives `versionName`/`versionCode` from
`-PkumihoVersion` (leading `v` stripped).

## Toolchain setup

Everything installs outside the checkout, under `$HOME/Android` (SDK, NDK,
JDK fallback) and `$HOME/go/bin` (the setup-installed gomobile; the AAR build
compiles its own pinned copy). Nothing is committed.

    bash scripts/android-setup.sh           # install anything missing
    bash scripts/android-setup.sh --check   # verify versions only, no installs
    bash scripts/android-setup.sh --ci      # non-interactive (no prompts, no apt)

`--check` is the fast preflight. It verifies the JDK, `sdkmanager`, the SDK
packages (`platform-tools`, `platforms;android-36`, `platforms;android-37.2`,
`build-tools;36.0.0`, `ndk;28.2.13676358`, `emulator`, the API 36 x86_64 system
image), the pinned gomobile revision, `adb`, and the Gradle wrapper (or the
9.6.0 bootstrap). It exits non-zero on the first missing piece it reports.

Source the environment in every shell that runs Gradle or the AAR script:

    source scripts/android-env.sh
    # android env: JAVA_HOME=... ANDROID_HOME=...

The script only sets `JAVA_HOME`, `ANDROID_HOME`/`ANDROID_SDK_ROOT`,
`ANDROID_NDK_HOME` and `PATH`. It honors an existing `JAVA_HOME`; otherwise it
uses the system OpenJDK 17, then the user-local Temurin JDK that
`android-setup.sh` installed.

The setup script is idempotent, verifies downloaded command-line tools, JDK
and Gradle zips against pinned SHA-256 sums, and never writes inside the
repository.

## Build the AAR

The app links a gomobile archive built from `mobile/` (the Go facade). The AAR
is a **git-ignored build output** under `android/app/libs/`; Gradle never runs
Go. From the repository root:

    make android-aar             # android/arm + android/arm64, release -> app/libs/kumiho.aar
    make android-aar-emulator    # android/amd64 (x86_64), debug    -> app/libs/kumiho-emulator.aar

Both targets call `scripts/android-build-aar.sh`, which:

- sources `scripts/android-env.sh`;
- builds `gobind` and `gomobile` from the `go.mod`-pinned
  `golang.org/x/mobile` revision into a temporary directory and puts them first
  on `PATH` (a cold machine needs the Go module cache, i.e. one network fetch);
- runs `gomobile bind -target … -androidapi 26 -javapkg=dev.benyamin.kumiho.go
  -trimpath` with the same `VERSION`/`COMMIT`/`DATE` ldflags as the Makefile
  (all three can be overridden from the environment);
- uses `GOFLAGS=-mod=readonly` so the bind reads `go.mod`/`go.sum` instead of
  the vendor tree and writes neither;
- checks the archive contains `classes.jar` and one
  `jni/<abi>/libgojni.so` per target;
- for the release AAR, extracts the arm64 `.so` and fails unless every LOAD
  segment has `p_align >= 0x4000` (16 KB pages).

Expected release layout: `classes.jar`, `jni/armeabi-v7a/libgojni.so`,
`jni/arm64-v8a/libgojni.so`. The emulator archive carries
`jni/x86_64/libgojni.so` instead and is **never** part of a release. Device and
release packaging excludes `lib/x86/**` and `lib/x86_64/**`; the universal
release APK contains both arm ABIs and no x86 engine or dependency libraries.
The verifier enforces this on every release APK.

If you do not want to use `make`:

    scripts/android-build-aar.sh
    scripts/android-build-aar.sh --emulator

Build the AAR again after any Go change under `mobile/` or `internal/`. A
plain Gradle build without `android/app/libs/kumiho.aar` fails; with only the
emulator AAR it fails to resolve `libs/kumiho.aar`.

## Gradle commands

All commands run from `android/` after sourcing the environment. Add
`--offline` once the Gradle cache is warm; the first resolve needs network
access. The Makefile wrappers run from the repository root and build the AAR
first:

    make android-debug
    make android-test                 # JVM tests + lint + debug APK
    make android-emulator-test        # connected suite; emulator must be running
    make android-release KUMIHO_VERSION=1.1.0 KUMIHO_EXPECT_CERT_SHA256=<fingerprint>
    KUMIHO_EXPECT_CERT_SHA256=<fingerprint> make android-verify

Pass `GRADLE_FLAGS=--offline` to any of the Gradle-backed targets once the
cache is warm. The unit/lint/assemble gate directly:

    source scripts/android-env.sh
    cd android
    ./gradlew --offline :app:testDebugUnitTest :app:lintDebug :app:assembleDebug

Current expected result on the current tree:

- the JVM tests pass with 0 failures;
- lint reports 0 errors; remaining warnings are existing dependency, SDK,
  resource and modifier notices;
- `app/build/outputs/apk/debug/app-debug.apk` is produced.

The debug build is one APK containing the AAR's arm libraries and installs as
`dev.benyamin.kumiho.debug` beside a release build. The emulator build selects
the x86_64 AAR and turns off ABI splits:

    ./gradlew --offline -PkumihoEmulator=true :app:assembleDebug

Release packaging (per-ABI plus universal) turns splits on automatically:

    cd android && ./gradlew :app:assembleRelease

Without signing material this produces `app-arm64-v8a-release-unsigned.apk`,
`app-armeabi-v7a-release-unsigned.apk` and `app-universal-release-unsigned.apk`
and is only a compile check. See [Signing and release](#signing-and-release)
before treating any release APK as shippable.

You can override the version for a one-off build:

    ./gradlew -PkumihoVersion=v1.1.0 :app:assembleDebug

### Instrumented tests on the emulator

The connected suite runs on the x86_64 emulator with the emulator AAR. Create
the AVD once (T6 did this on the development machine):

    avdmanager create avd -n kumiho-api36 \
      -k "system-images;android-36;google_apis;x86_64" \
      -d medium_phone --force

Boot it headless:

    emulator -avd kumiho-api36 -no-window -no-audio -no-boot-anim \
      -gpu swiftshader_indirect -no-snapshot -port 5554
    adb -s emulator-5554 wait-for-device
    adb -s emulator-5554 shell getprop sys.boot_completed   # 1

Then run:

    source scripts/android-env.sh
    cd android
    ./gradlew --offline -PkumihoEmulator=true :app:connectedDebugAndroidTest

The phone job runs the full connected suite; the TV-only testcases skip by
assumption on the phone AVD. The suite includes the AAR probe, setup, the
phone Ledger, the TV dashboard deck and tiles, the Locations sidecar/count/speed paths,
Settings groups and summaries, split tunneling, account, the Logs health
strip, Diagnostics grouping, the stateless Blocked region guide, notification
and tile reducers, and the screenshot capture tests. A connected run
uninstalls the app and its external files when it finishes.

### API 26 and API 36 coverage

- The JVM suite covers the pure logic, including the API 33
  `excludeRoute`/API 26–32 complement split, the 256-prefix cap, the
  `0.0.0.0/0` and whole-IPv4 rejections, the DNS-host carve-out and the tile's
  consent reducer.
- The connected suite runs on an **API 36** x86_64 AVD. There is no API 26
  emulator image in this repository's setup script, and no API 26 run has been
  recorded.
- The route-complement connection path, `allow_lan`, user exclusions and the
  tile's API 26–28 behaviour still need a real **API 26–32** device or a
  manually created emulator; they are in the physical checklist.
- The 16 KB page-size checks are the AAR `p_align` check plus `zipalign -P 16`
  on each APK. A 16 KB emulator/device run is optional and pending; do not
  claim it.

## Android TV tests

The TV suite lives under `android/app/src/androidTest/java/dev/benyamin/kumiho/tv/`
and is filtered by the `dev.benyamin.kumiho.tv` package. Every TV test calls
`TvEnvironment.isTelevision`, so the phone job skips the package and the TV job
skips the phone tests.

Create the Google TV AVD once (the setup script already installs the image):

    sdkmanager "system-images;android-36;google-tv;x86_64"
    avdmanager create avd -n kumiho-tv-api36 \
      -k "system-images;android-36;google-tv;x86_64" -d tv_1080p
    emulator -avd kumiho-tv-api36 -no-snapshot -gpu swiftshader_indirect &

Then run:

    make android-tv-emulator-test

This builds the x86_64 AAR and runs only the TV package. The screenshot test
writes Home, setup, the card Locations list and Settings captures in Light,
Dark and OLED to
`/sdcard/Android/data/dev.benyamin.kumiho.debug/files/tv-screenshots`; pull
them with `adb pull` and review the real flags, overscan, focus and contrast.
The manual `Screenshots` workflow runs the same capture classes on the CI TV
emulator and uploads them; see
[scripts/screenshots/README.md](../scripts/screenshots/README.md).

The TV physical checklist is in [docs/android-tv.md](android-tv.md#physical-tv-checklist-sony-x90l-api-31).

## APK verification

`scripts/android-verify-apk.sh` is the release gate. It checks the badging
(package, version, min/target SDK), the exact ABI contents, absence of
x86/x86_64 native libraries, `zipalign -c -P 16 -v 4`, the arm64 `libgojni.so`
`p_align >= 0x4000`, the signature via `apksigner`, and the universal size cap:

    source scripts/android-env.sh
    scripts/android-verify-apk.sh dist/kumiho-v1.1.0-android-universal.apk

    # Unsigned output from a compile-check assembleRelease:
    KUMIHO_ALLOW_UNSIGNED=1 scripts/android-verify-apk.sh \
      android/app/build/outputs/apk/release/app-universal-release-unsigned.apk

Use `--help` for the `KUMIHO_EXPECT_*` overrides and the default 60 MiB
universal cap. The verifier is release-focused; it rejects the x86_64 emulator
build, and a debug APK needs the `dev.benyamin.kumiho.debug` package override.
`make android-verify` runs it over every `dist/kumiho-*-android-*.apk`.

The equivalent manual commands (use the build-tools directory because
`aapt2`/`zipalign` are not always on `PATH`):

    source scripts/android-env.sh
    BT="$ANDROID_HOME/build-tools/36.0.0"
    APK=android/app/build/outputs/apk/debug/app-debug.apk

    "$BT/aapt2" dump badging "$APK" | head -5
    unzip -l "$APK" | grep libgojni
    "$BT/zipalign" -c -P 16 -v 4 "$APK"

Expect `aapt2` to report `package: name='dev.benyamin.kumiho.debug'`,
`versionCode='10100'`, `versionName='1.1.0-debug'`, `minSdkVersion:'26'` and
`targetSdkVersion:'36'`; `zipalign` to say `Verification successful`; and the
archive to contain only the expected ABI(s). For a signed APK the signature
check is:

    "$BT/apksigner" verify --print-certs "$APK"

## Signing and release

### Signing configuration

- `android/app/build.gradle.kts` reads `android/keystore.properties` **only if
  it is present**; keys: `storeFile`, `storePassword`, `keyAlias`,
  `keyPassword`. The file is git-ignored (`android/.gitignore`), as are
  `*.jks`/`*.keystore` at the repository root. The committed
  `android/keystore.properties.example` shows the shape.
- With the file absent, `:app:assembleRelease` stays unsigned — a compile
  check, not a release.
- With the file present, the release build type uses the `release` signing
  config and the APKs are signed.
- `scripts/android-release.sh` requires the file and refuses to start without
  a non-empty value for all four keys and an existing `storeFile`. It also
  requires `KUMIHO_EXPECT_CERT_SHA256`, the public SHA-256 fingerprint of the
  release certificate, so a wrong or rotated key fails before publishing.

### Signed release build

    cp android/keystore.properties.example android/keystore.properties
    # edit the four values; use an absolute storeFile path
    CERT_SHA256=$(keytool -list -v \
      -keystore ~/kumiho-android-release.jks -alias kumiho \
      | awk '/SHA256:/ { print $2; exit }' | tr -d ':')
    make android-release KUMIHO_VERSION=1.1.0 \
      KUMIHO_EXPECT_CERT_SHA256="$CERT_SHA256"
    KUMIHO_EXPECT_CERT_SHA256="$CERT_SHA256" make android-verify

`android-release.sh` validates the semantic version, builds the arm/arm64 AAR
with the release label, runs `:app:assembleRelease`, copies the three APKs to
`dist/`, verifies each one and prints its SHA-256. It refuses a dirty worktree
unless `KUMIHO_ALLOW_DIRTY=1` is set for a local experiment. The outputs are:

    dist/kumiho-v<version>-android-arm64-v8a.apk
    dist/kumiho-v<version>-android-armeabi-v7a.apk
    dist/kumiho-v<version>-android-universal.apk

The per-ABI names are the release assets; the universal APK is capped at 60 MiB
by the verifier. The v0.5.2 APKs are published on GitHub; the v0.5.1 APKs
remain available on their release page.

### Creating a release keystore (offline, once)

Do this on a trusted offline machine, then back the keystore and its passwords
up separately. **Losing the key means no future update can install over the
existing app** (Android rejects a different signing certificate); there is no
recovery beyond uninstalling, which erases app data.

    keytool -genkeypair -v \
      -keystore ~/kumiho-android-release.jks \
      -alias kumiho \
      -keyalg RSA -keysize 4096 -validity 10000

Never commit the keystore or passwords. For a local signed build, create
`android/keystore.properties` (untracked):

    storeFile=/home/you/kumiho-android-release.jks
    storePassword=<store password>
    keyAlias=kumiho
    keyPassword=<key password>

`storeFile` is resolved with `rootProject.file(...)`: an absolute path is used
as-is; a relative path is relative to `android/`. Then run
`make android-release KUMIHO_VERSION=1.1.0 KUMIHO_EXPECT_CERT_SHA256=<fingerprint>`
as shown above. The fingerprint is public metadata, not a secret.

### GitHub Actions secrets and tagged release

The release workflow expects five repository secrets:

| Secret | Value |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | `base64 -w0` of the release keystore |
| `ANDROID_KEYSTORE_PASSWORD` | keystore password |
| `ANDROID_KEY_ALIAS` | key alias (`kumiho` in the example) |
| `ANDROID_KEY_PASSWORD` | key password |
| `ANDROID_CERT_SHA256` | certificate SHA-256 fingerprint (public) |

`.github/workflows/release.yml` decodes the keystore into `$RUNNER_TEMP`,
writes `android/keystore.properties` with mode 600, runs
`scripts/android-release.sh`, appends the three APKs to `SHA256SUMS`, and
attaches them to the GitHub release. A step trap removes the temporary
keystore and properties, and an `always()` step is a backstop. The workflow
runs on stable `vMAJOR.MINOR.PATCH` tags. While the project is on the `v0.x`
series, the GitHub release is marked as a prerelease. Hyphenated tags such as
`v0.5.0-rc.1` are skipped because the Android release script expects a stable
`MAJOR.MINOR.PATCH` version. Tags
`v0.5.0` (2026-10-22), `v0.5.1` (2026-10-23), `v0.5.2` (2026-10-23),
`v0.6.0` (2026-10-24), `v0.7.0` (2026-10-28), `v0.7.1` (2026-10-30) and
`v0.7.2` (2026-10-30) ran the workflow successfully and published the desktop
and Android assets.

### Published v0.7.2 release

Tag `v0.7.2` points at commit `a2a45e8`. The
[release workflow](https://github.com/benyamin-git/kumiho/actions/runs/41014756649)
passed and the [release](https://github.com/benyamin-git/kumiho/releases/tag/v0.7.2)
contains Linux amd64/arm64 and Windows amd64 zips, the three signed Android
APKs, and `SHA256SUMS`. The workflow's APK verifier checked package
`dev.benyamin.kumiho`, version `0.7.2`/702, min/target SDK 26/36, the exact arm
ABIs, 16 KB alignment, the arm64 `p_align=0x4000` and the production
certificate. The universal APK is 26.08 MiB (arm64-v8a 14.26 MiB, armeabi-v7a
13.90 MiB). v0.7.2 physical acceptance is pending.

The release includes the v0.7.1 sibling-host sign-in fix and the TV setup layout
and connected-suite fixes. The main-branch CI run for `a2a45e8` passed all four
jobs before the tag was created.

### Published v0.7.1 release

Tag `v0.7.1` points at commit `b152f7c`. The
[release workflow](https://github.com/benyamin-git/kumiho/actions/runs/40955499396)
passed and the [release](https://github.com/benyamin-git/kumiho/releases/tag/v0.7.1)
contains Linux amd64/arm64 and Windows amd64 zips, the three signed Android
APKs, and `SHA256SUMS`. The workflow's APK verifier checked package
`dev.benyamin.kumiho`, version `0.7.1`/701, min/target SDK 26/36, the exact arm
ABIs, 16 KB alignment, the arm64 `p_align=0x4000` and the production
certificate. The universal APK is 26.08 MiB (arm64-v8a 14.26 MiB, armeabi-v7a
13.90 MiB). v0.7.1 physical acceptance is pending.

The tag's main-branch CI exposed a TV setup layout bug: the side column took the
row width and left the step content at zero width. It is fixed in v0.7.2,
together with the TV connected-test fixes.

### Published v0.6.0 release

Tag `v0.6.0` points at commit `a0e0019`. The
[release workflow](https://github.com/benyamin-git/kumiho/actions/runs/40066695067)
passed and the [release](https://github.com/benyamin-git/kumiho/releases/tag/v0.6.0)
contains Linux amd64/arm64 and Windows amd64 zips, the three signed Android
APKs, and `SHA256SUMS`. The APKs were verified after download: package
`dev.benyamin.kumiho`, version `0.6.0`/600, min/target SDK 26/36, exact arm
ABIs, 16 KB alignment, arm64 `p_align=0x4000`, and the production certificate
`4bfbd2690546a969d1416e0729c2d5b93d39211d2ceb67068b03705b5bff707e`; the
universal APK is 26.80 MiB (arm64-v8a 14.55 MiB, armeabi-v7a 14.16 MiB).
v0.6.0 physical acceptance is pending user testing.

### Published v0.5.2 release

Tag `v0.5.2` points at commit `dc66a25`. The
[release workflow](https://github.com/benyamin-git/kumiho/actions/runs/39938142181)
passed and the [release](https://github.com/benyamin-git/kumiho/releases/tag/v0.5.2)
contains Linux amd64/arm64 and Windows amd64 zips, the three signed Android
APKs, and `SHA256SUMS`. The APKs were verified after download: package
`dev.benyamin.kumiho`, version `0.5.2`/502, min/target SDK 26/36, exact arm
ABIs, 16 KB alignment, arm64 `p_align=0x4000`, and the production certificate
`4bfbd2690546a969d1416e0729c2d5b93d39211d2ceb67068b03705b5bff707e`; the
universal APK is 25.52 MiB.

### Published v0.5.1 release

Tag `v0.5.1` points at merge commit `100ce46`. The
[release workflow](https://github.com/benyamin-git/kumiho/actions/runs/39908498009)
passed and the [release](https://github.com/benyamin-git/kumiho/releases/tag/v0.5.1)
contains Linux amd64/arm64 and Windows amd64 zips, the three signed Android
APKs, and `SHA256SUMS`. The APKs were verified after download: package
`dev.benyamin.kumiho`, version `0.5.1`/501, min/target SDK 26/36, exact arm
ABIs, 16 KB alignment, arm64 `p_align=0x4000`, and the production certificate
`4bfbd2690546a969d1416e0729c2d5b93d39211d2ceb67068b03705b5bff707e`; the
universal APK is 25.51 MiB.

### Published v0.5.0 release

Tag `v0.5.0` points at merge commit `7202426`. The
[release workflow](https://github.com/benyamin-git/kumiho/actions/runs/39819623775)
passed and the [release](https://github.com/benyamin-git/kumiho/releases/tag/v0.5.0)
contains Linux amd64/arm64 and Windows amd64 zips, the three signed Android
APKs, and `SHA256SUMS`. The APKs were verified after download: package
`dev.benyamin.kumiho`, version `0.5.0`/500, min/target SDK 26/36, exact arm
ABIs, 16 KB alignment, arm64 `p_align=0x4000`, and the production certificate
`4bfbd2690546a969d1416e0729c2d5b93d39211d2ceb67068b03705b5bff707e`; the
universal APK is 25.51 MiB.

### Release checks

Before any release, the local script and CI gate on: `aapt2` badging
(package/version/min/target), an exact arm-only ABI set (no x86/x86_64 or other
native ABI directories), `zipalign -c -P 16 -v 4`, `llvm-readelf`
`p_align >= 0x4000` on **every** arm64 native library, `apksigner
verify --print-certs` with the expected certificate fingerprint, and a
universal APK at or under 60 MiB with per-ABI sizes recorded.
`make android-verify` reruns the structural checks over `dist/`; pass
`KUMIHO_EXPECT_CERT_SHA256=<fingerprint>` to pin the certificate there too.

## Physical acceptance checklist

The checklist has been partially run on a physical S25 FE. The user explicitly
accepted the remaining untested items as exceptions on 2026-10-22; the
exception sign-off is recorded below. This is not a full checklist pass. It is
the release gate and the T11 first-connect gate; any P0/P1 failure stops the
release. Record one result per device.

### Recorded evidence (not a sign-off)

On 2026-10-22, a Samsung Galaxy S25 FE (SM-S731B, Android SDK 37, debug package
`dev.benyamin.kumiho.debug`) completed the first-connect DNS check after the
userspace resolver fix: `CONNECTED`, VPN DNS `10.8.0.1`, Private DNS off,
fresh-domain browsing, and the Exit IP card showing the proxy address. The
build was `0.5.0-debug` with the pre-commit Go label
`v0.4.1-36-g3157d64-dirty`; its source tree is the content committed as
`78237c9`. The clean sign-off candidate is the rebuild from that commit:
`0.5.0-debug` (versionCode 500), SHA-256
`53b08383ca34bebb33329350d782efa42eb140bb4b2cde6a80535d9378a02b8a`.

These are the only captured device results so far. Unchecked boxes below
remain open.

### Devices and prerequisites

- [ ] An **API 33+ arm64 phone** with a working SIM/Wi-Fi connection and a
      Firefox Account holding the VPN entitlement.
- [ ] An **API 26–32 phone or emulator** for the route-complement path. (There
      is no API 26 AVD in the repo today; create one if no phone is available.)
- [ ] A **16 KB page-size device or emulator**, if one is available. If not,
      record that explicitly and rely on the `zipalign`/`p_align` checks — do
      not silently skip it.
- [ ] The APK under test is built from the commit being signed off; record
      the commit, app version and `versionCode`. Note whether it is a debug
      or release build.
- [ ] Baseline before installing: record the phone's public exit IP and DNS
      servers with Kumiho disconnected.
- [ ] `adb` access to the phone (for `dumpsys`, `logcat` and screenshots).
- [ ] No Private DNS hostname configured (or record it and test again after
      restoring it).

### Install, setup and sign-in

- [ ] Fresh install succeeds (`adb install -r <apk>` or the file manager) and
      the app launches to the four-step setup.
- [ ] The consent step requires the tick; **Continue** is disabled until it is
      ticked, and the tick is visible with the action on first paint.
- [ ] Sign-in completes with email → password; a 2FA account completes the
      code step; an email-link account shows the waiting state and signs in
      after the link is confirmed or **Re-check**.
- [ ] A wrong password is shown inline and the form stays usable. When Mozilla
      asks for an image captcha, the image appears inline, a wrong answer shows
      a new image, **Verify** completes the sign-in and **Use the browser
      instead** continues the same attempt in the browser sign-in flow.
- [ ] Denying VPN consent and notification permission still allows **Finish**;
      the state reads *Not granted* / *Not allowed*, not a fake grant.
- [ ] Granting both and using **Finish and connect** reaches the dashboard and
      starts a session; **Finish without connecting** reaches the dashboard
      disconnected.
- [ ] Always-on/lockdown rows show the real Android state (on an Android 10+
      device) and **Open Android VPN settings** opens the right page.

### First real connect (T11 STOP/GO)

- [ ] Connect from the dashboard or the tile; the state moves through
      *Connecting* to *Connected* and the foreground notification appears.
- [ ] `adb shell dumpsys connectivity` shows a VPN network with DNS
      `10.8.0.1`; the engine log/notification shows the session.
- [ ] Browse several HTTPS sites through the tunnel; pages load and the
      **Exit IP** card shows the proxy address, not the carrier address.
- [ ] DNS resolution works for new domains (not just cached ones), including
      from an app other than the browser.
- [ ] `test-ipv6.com` (or an equivalent IPv6 check) shows no IPv6 path and no
      leak; an IPv6-only target fails rather than bypassing the tunnel.
- [ ] The **Session** card populates with real numbers.
- [ ] Disconnect, confirm the notification disappears, then reconnect and
      confirm a fresh session and a fresh exit IP where expected.
- [ ] While connected, toggle Wi-Fi/mobile data: the watchdog redials the
      upstream without dropping the interface, and the UI follows the real
      state (no duplicate tunnel, no stuck spinner).
- [ ] With lockdown on, disconnect through the confirmation dialog: the phone
      has no traffic until a reconnect, and **Open VPN settings** works.
- [ ] **STOP** if in-tunnel DNS fails while the tunnel is up: collect the
      establish → bind → query evidence, do not switch to Private DNS or a
      fallback resolver, and re-plan the DNS delivery.

### Locations

- [ ] Open Locations on a phone. Expect the selection summary and **Fastest**
      card above one flat server-only list (in a side column from 720 dp), no
      country or city headers/carets and no expand/collapse action.
      Recommended is first in the full list; each row
      is a rounded card with a hairline outline, and selecting one adds the
      primary tint, a matching outline and the check. Rows show a real flag,
      `Country · City`, then `hostname:port · protocols`, with latency or a
      selection check trailing. A locked row shows a **Locked** badge, and the
      footer toggles **Show/Hide locked locations**.
- [ ] Search by country name/code, city name/code, hostname, `host:port` and a
      protocol name. The field starts hidden; tap the magnifying-glass action
      to expand it and take focus. A miss shows **No matches** with the search
      scope; the placeholder reads **Country, city, server, or protocol**. No
      connected-location hint appears.
- [ ] Select a row: the check and summary update, and the next connection uses
      it. The current session is unchanged.
- [ ] Ping all while a search is active. Every visible server is probed even if
      filtered out; labels stream in without moving rows; the full list
      switches to speed order only when the engine emits `ping_done`
      (Recommended first, failures last). Fastest stays in the summary.
      Refresh restores country order and reloads fresh cached labels.
- [ ] Confirm Fastest is disabled with **Run Ping all to enable Fastest** until
      a fresh result exists, then selecting it persists the actual server.
- [ ] Confirm a quarantined or targetless server is absent from the list and is
      not pinged; a hidden locked server is absent and is not pinged.

### Region settings

- [ ] Open Settings → Region. Confirm `allow_locked` toggles the Locations
      footer and list. Enter a malformed `relay_url` and confirm the engine's
      error; enter a valid HTTPS origin.
- [ ] Set a relay token: the row offers **Set** and never shows the value;
      after saving it offers **Replace** and **Clear**; **Clear** removes it
      and returns the row to **Set**.
- [ ] Tap **Test** with no relay URL (`relay_url is not set`), with a rejecting
      token (**Relay rejected the token**) and with a reachable URL (**Relay
      OK — N ms**). Confirm no probe sends tunnel traffic.

### Notification, Quick Settings tile and proxy-only (T16)

- [ ] The status notification shows state · location, uptime and ↑/↓ totals;
      it is silent/ongoing and updates in place.
- [ ] It offers **Disconnect** and **Open**, and **no Connect**; Disconnect
      ends the session, Open brings the app forward.
- [ ] Signing out while Always-on is set posts the sign-in prompt on the
      default-importance alerts channel; a failed connect posts a one-shot
      error alert.
- [ ] Add the **Kumiho** tile, then tap it disconnected: it connects the saved
      selection (not an arbitrary server) and never starts proxy-only.
- [ ] On first use the tile opens Android's VPN consent dialog; after granting
      it, the connect completes on the next tile sighting or a re-tap (the
      extra step is expected).
- [ ] On **API 29+** the tile shows subtitles (Connected · location,
      Connecting…, Sign in required, and so on); on **API 26–28** only
      label/state change and no subtitle is expected.
- [ ] Tapping an active tile disconnects; a signed-out or service-unavailable
      tile opens the app instead of attempting a connect.
- [ ] **Proxy only** from the options sheet connects with **no VPN consent
      prompt** and creates **no VPN interface** (`dumpsys connectivity` shows
      no VPN network); the dashboard reads *Proxy only* and the service stays
      in the foreground.
- [ ] The local SOCKS5 proxy works (`curl --socks5-hostname 127.0.0.1:1080
      https://example.com`) and, with `http_proxy` on, the HTTP proxy works
      (`curl -x http://127.0.0.1:8080 https://example.com`).
- [ ] A second app on the phone can use those proxies without extra setup
      (device-wide); another device on the LAN cannot reach them.
- [ ] Proxy-only has no per-app split and no Always-on interface claim; the
      disconnect action still works.

### Always-on and lockdown

- [ ] Turn Always-on on in Android VPN settings; kill the app/service, and
      confirm Android starts Kumiho and it connects while signed in.
- [ ] Reboot the phone with Always-on on: Kumiho starts after boot and
      connects; the dashboard/Details says Android may start it after a
      reboot.
- [ ] Sign out, then let Always-on restart the service: a sign-in notification
      appears and it does **not** fight lockdown.
- [ ] Turn lockdown on, disconnect, and reboot: Android restarts the tunnel;
      connectivity returns when it connects, and the UI reflects the restart
      rather than claiming a manual session.
- [ ] Disconnecting under lockdown warns about losing connectivity, offers
      **Keep connected**, and the confirm path leaves the phone offline until
      the restart.
- [ ] No in-app kill-switch or autoconnect toggle exists; the read-only rows
      open Android VPN settings. On Android 8.0–9 both rows read **Off**
      because the OS does not expose the flags.

### Split tunneling and route exclusions

- [ ] **Off**: every app uses the tunnel; Kumiho itself stays outside (the
      locked *Always outside* row).
- [ ] **Exclude apps**: selected apps bypass the tunnel (verify with their
      public IP) while everything else is tunneled; Kumiho stays outside.
- [ ] **Include apps**: only selected apps are tunneled; everything else
      bypasses; Kumiho is omitted from the list.
- [ ] **Empty Include**: the warning appears, and every app is tunneled with
      Kumiho outside rather than nothing being tunneled.
- [ ] Changing the mode or selection while connected shows *The tunnel is up.
      Reconnect to apply this selection.*; reconnecting applies it; the
      dashboard and Diagnostics split card show the real mode and count.
- [ ] Uninstalling a selected app removes it from the saved selection after
      the app list reloads.
- [ ] `allow_lan` on: LAN addresses (router, printer, local SSH) are reachable;
      turn it off and they stop being reachable while the internet still works.
- [ ] `exclude_cidrs` accepts a bare address, masks host bits, rejects IPv6,
      `/0` and whole-IPv4 unions; a valid exclusion bypasses the tunnel.
- [ ] The tunnel DNS still resolves with `allow_lan` on and with a user CIDR
      covering `10.0.0.0/8` (the DNS host `10.8.0.1` stays routed).
- [ ] On **API 33+**: exclusions use `excludeRoute` and behave correctly.
- [ ] On **API 26–32**: the complement-route path connects, `allow_lan` and
      user exclusions work, and DNS resolves. Record the device/API.
- [ ] Split × lockdown: the OS still restarts the service and the app shows
      the mode it actually sent; record any OS behaviour that ignores the
      filters.

### Keeping connections open across a transition

This is the physical acceptance for **Keep connections outside the tunnel**
(Android-only; no engine or protocol change).

- [ ] On the S25 FE, with Always-on on and lockdown off, turn **Keep
      connections outside the tunnel** on **before** connecting. Open an SSH
      session to a LAN host, run a command, connect Kumiho's full tunnel, run
      the command again, disconnect, and run it again. The same session must
      survive both transitions. Record the SSH host, client app and Android
      build.
- [ ] With the setting off, the same LAN session drops on connect/disconnect
      (the previous behavior). With it on, a public SSH session carried
      through the tunnel still drops (its exit IP changes); this is expected.
- [ ] With lockdown on, the setting stays visible and editable, the override
      line is shown, and Android still drops the session when the VPN changes.

**User-reported pass (2026-10-23).** The user tested the v0.5.2 build on a
Galaxy S25 FE and reported it working flawlessly; the SSH host, client app and
Android build were not captured. The boxes above stay open until the per-item
details are recorded.

### Account, logs, diagnostics and lifecycle

- [ ] Account shows email, UID, subscription, bandwidth and token
      expiry; **Refresh** works; a failed refresh keeps the last fields.
- [ ] Sign out confirms, clears the session, stays on Account and lets you
      sign back in.
- [ ] Logs show the Live log health strip and retained counts, the snapshot +
      live lines, the level filter, search, Follow and Clear; the 2000-line
      cap note is truthful.
- [ ] **Share** writes a log file and opens the share sheet; the file contains
      no tokens or passwords; nothing is uploaded automatically.
- [ ] Diagnostics runs the Android facts + doctor, shows the Health check
      counts and Fail/Warn/Skip/Passed groups, and **Re-run** reflects a
      settings change.
- [ ] **Reset local state** clears the cache/log ring/failure counters but
      leaves you signed in.
- [ ] The battery and notification shortcuts open the right pages; battery
      state and notification permission match Android settings.
- [ ] Revoke the VPN permission while connected: the session ends, the
      notification is removed and the dashboard asks for permission again.
- [ ] Deny the VPN prompt on a connect: the notice is honest and a subsequent
      grant lets the next connect succeed.
- [ ] Kill and reopen the app mid-session: the session and UI state recover
      from the bound service rather than restarting the tunnel.
- [ ] Force a crash once (debug build) and confirm `crash.log` is replayed
      into the engine log on the next start and then removed.

### Software updates

- [ ] With a newer release available and no check in the last 24 hours (fresh
      install or cleared app data), relaunch the app: the consent dialog
      appears once. **Later** suppresses that version on the next launch,
      while Settings → Software updates still offers **Update now**.
- [ ] **Update now** downloads to 100%, Android's installer opens, and
      granting **Install unknown apps** lets the install complete over the
      same signing key. Accounts, settings and split selection survive.
- [ ] Cancel Android's installer once: the app returns to **Install update**
      and retrying does not download the APK again.
- [ ] A debug build shows no launch prompt, and its Settings check opens the
      release page instead of installing.

### 16 KB page size

- [ ] On a 16 KB device/emulator (if available): the APK installs, the app
      starts, connects and does not crash; `unzip -l` shows the arm64 `.so`
      and `llvm-readelf -lW` reports `p_align 0x4000` for every LOAD segment.
- [ ] Every APK passes `zipalign -c -P 16 -v 4`.
- [ ] If no 16 KB device is available, record that here and keep the AAR
      alignment check as the only evidence.

## Sign-off

The user accepted the remaining unchecked boxes as release exceptions on
2026-10-22. The rows below are **partial passes**, not full checklist passes;
future releases should complete the open boxes. Attach logs/screenshots
elsewhere.

| Date | Device | Android version / API | App version / build | Tester | Result |
|---|---|---|---|---|---|
| 2026-10-22 | Samsung SM-S731B (Galaxy S25 FE) | SDK 37 | 0.5.0-debug (500), source 78237c9 | user | Partial pass with exceptions: connect/DNS/browse/exit IP verified; remaining checklist waived; no P0/P1 reported |
| 2026-10-23 | Samsung SM-S731B (Galaxy S25 FE) | SDK 37 | 0.5.2 (502) | user | Keep connections outside the tunnel: user-reported pass — tested the v0.5.2 build and reported it working flawlessly; per-item details not recorded |
|  |  |  |  |  |  |
|  |  |  |  |  |  |

The T11 physical first-connect gate is passed on this device. T18 is accepted
with the exceptions above; T17 (release signing/CI/release workflow) is
implemented and the `v0.5.0` release was published on 2026-10-22, followed by
`v0.5.1` and `v0.5.2` on 2026-10-23. The production keystore and GitHub secret
values remain user-owned.

## Rollback and uninstall

The Android client is additive; desktop state, protocol v1 and the existing
Go gate are unaffected. To roll back:

- **Uninstall the app** — `adb uninstall dev.benyamin.kumiho` (release) or
  `adb uninstall dev.benyamin.kumiho.debug` (debug), or Settings → Apps →
  Kumiho → Uninstall. This removes all app-private state: tokens, settings,
  logs, cached server list and split selection. It does not touch the desktop
  daemon or your Firefox Account.
- **Turn off Always-on/lockdown first** in Android VPN settings if they were
  enabled. An uninstalled VPN app leaves the system setting pointing at
  nothing, and lockdown can leave the phone without network access.
- **Downgrade** by installing an older APK signed with the **same** key over
  the newer one. Android refuses a lower `versionCode` unless you uninstall
  (`adb install -r -d <apk>` allows a downgrade on a debuggable build); a
  different signing key always requires an uninstall and loses app data.
- **Build rollback** — revert the Android commits and delete `android/`,
  `mobile/` and the real `internal/platform/android` provider; the previous
  compile-only stub and the desktop gate remain. AARs and APKs are untracked
  build outputs, so there is no artifact to migrate.
- **Release rollback** — if a signed release is bad, unpublish or mark the
  release and publish a new `versionCode` built from a fixed tree; never
  re-sign with a different key. Restore the keystore from its offline backup
  only.

## Related documentation

- [android.md](android.md) — the user guide.
- [usage.md](usage.md) — desktop CLI, TUI and the full settings reference.
- [windows-testing.md](windows-testing.md) — the equivalent manual checklist
  for Windows.
- [troubleshooting.md](troubleshooting.md) — desktop troubleshooting and
  `kumiho doctor`.
