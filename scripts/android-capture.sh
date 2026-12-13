#!/usr/bin/env bash
# Capture the README screenshots from a booted Android phone or TV emulator.
#
# The AGP connected task uninstalls the app when it finishes, which deletes the
# captures written under the app's external files directory. This script
# installs the debug APKs, runs only the screenshot test classes, and pulls the
# PNGs while the app is still installed. The Screenshots workflow calls it; the
# same commands work locally:
#
#   source scripts/android-env.sh
#   scripts/android-capture.sh phone artifacts/android-phone
#
# The first argument selects the surface (phone or tv); the second is the
# output directory (default artifacts/<surface>). Set ANDROID_SERIAL when more
# than one device is attached.
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

surface="${1:-}"
case "$surface" in
phone)
	classes="dev.benyamin.kumiho.ui.dashboard.DashboardScreenshotsTest,dev.benyamin.kumiho.ui.locations.LocationsScreenshotsTest,dev.benyamin.kumiho.ui.settings.SettingsScreenshotsTest,dev.benyamin.kumiho.ui.screenshots.LanguageScreenshotsTest"
	dirs=(dashboard-screenshots locations-screenshots settings-screenshots language-screenshots-phone)
	;;
tv)
	classes="dev.benyamin.kumiho.tv.TvScreenshotsTest,dev.benyamin.kumiho.tv.LanguageTvScreenshotsTest"
	dirs=(tv-screenshots language-screenshots-tv)
	;;
*)
	echo "usage: $0 phone|tv [output-dir]" >&2
	exit 2
	;;
esac

out="${2:-artifacts/android-$surface}"

# shellcheck source=./android-env.sh
. "$repo_root/scripts/android-env.sh" >/dev/null

if [ -z "${ANDROID_SERIAL:-}" ]; then
	ANDROID_SERIAL="$(adb devices | awk 'NR > 1 && $2 == "device" { print $1 }')"
	count="$(printf '%s\n' "$ANDROID_SERIAL" | grep -c . || true)"
	if [ "$count" != 1 ]; then
		echo "set ANDROID_SERIAL; found $count attached devices" >&2
		exit 1
	fi
fi
export ANDROID_SERIAL

app_apk="$repo_root/android/app/build/outputs/apk/debug/app-debug.apk"
test_apk="$repo_root/android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
for apk in "$app_apk" "$test_apk"; do
	if [ ! -f "$apk" ]; then
		echo "missing $apk; build the debug APKs first:" >&2
		echo "  cd android && ./gradlew -PkumihoEmulator=true :app:assembleDebug :app:assembleDebugAndroidTest" >&2
		exit 1
	fi
done

adb -s "$ANDROID_SERIAL" install -r "$app_apk" >/dev/null
adb -s "$ANDROID_SERIAL" install -r "$test_apk" >/dev/null

result="$(adb -s "$ANDROID_SERIAL" shell am instrument -w \
	-e class "$classes" \
	dev.benyamin.kumiho.debug.test/androidx.test.runner.AndroidJUnitRunner)"
printf '%s\n' "$result"
case "$result" in
*"OK ("*) ;;
*)
	echo "screenshot instrumentation did not pass" >&2
	exit 1
	;;
esac

rm -rf "$out"
mkdir -p "$out"
for dir in "${dirs[@]}"; do
	adb -s "$ANDROID_SERIAL" pull \
		"/sdcard/Android/data/dev.benyamin.kumiho.debug/files/$dir" \
		"$out/$dir"
done
