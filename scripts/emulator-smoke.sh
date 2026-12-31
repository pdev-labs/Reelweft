#!/usr/bin/env bash
set -euo pipefail

APK="${1:?APK path required}"
OUT="${2:-emulator-artifacts}"
PKG="com.pdevlabs.moviebox"
ACTIVITY="$PKG/.MainActivity"
mkdir -p "$OUT"

adb install -r "$APK"
adb logcat -c
adb shell am start -W -n "$ACTIVITY"

capture() {
  local name="$1"
  adb exec-out screencap -p > "$OUT/$name.png" || true
  adb shell uiautomator dump /sdcard/window.xml >/dev/null 2>&1 || true
  adb pull /sdcard/window.xml "$OUT/$name.xml" >/dev/null 2>&1 || true
}

# Give the app time to finish its home request (or surface an error state).
sleep 20
capture 01-home
adb shell dumpsys activity activities > "$OUT/activities.txt" 2>&1 || true
adb logcat -d > "$OUT/logcat.txt" 2>&1 || true
if ! adb shell pidof "$PKG" >/dev/null 2>&1; then
  echo "MovieBox process is not running after launch" >&2
  exit 1
fi
echo "Emulator smoke capture completed."
