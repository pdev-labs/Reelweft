#!/usr/bin/env bash
set -euo pipefail

APK="${1:?APK path required}"
OUT="${2:-emulator-artifacts}"
PKG="com.reelweft"
ACTIVITY="$PKG/.MainActivity"
UI="scripts/ui.py"
mkdir -p "$OUT"

adb install -r "$APK"
adb logcat -c
adb shell am start -W -n "$ACTIVITY"

dump_ui() {
  adb shell uiautomator dump /sdcard/window.xml >/dev/null 2>&1 || true
  adb pull /sdcard/window.xml "$OUT/$1.xml" >/dev/null 2>&1 || true
}

dismiss_anr() {
  local xml="$1"
  if python3 "$UI" "$xml" --text "isn't responding" >/dev/null 2>&1; then
    # A cold emulator often leaves Pixel Launcher in an ANR dialog behind the
    # app under test. "Wait" lets it hang again immediately, so close the
    # launcher (Reelweft stays foreground) and fall back to Wait only if the
    # dialog has no Close app button.
    tap_ui "$xml" --text "Close app" --exact-text --pick first \
      || tap_ui "$xml" --text "Wait" --exact-text --pick first \
      || true
    sleep 2
    return 0
  fi
  return 1
}

capture() {
  local name="$1"
  local attempt
  for attempt in 1 2 3; do
    adb exec-out screencap -p > "$OUT/$name.png" || true
    dump_ui "$name"
    if dismiss_anr "$OUT/$name.xml"; then
      continue
    fi
    break
  done
}

tap_ui() {
  local xml="$1"
  shift
  local coords
  if coords=$(python3 "$UI" "$xml" "$@" 2>/dev/null); then
    # shellcheck disable=SC2086
    adb shell input tap $coords
    sleep 2
    return 0
  fi
  return 1
}

wait_for_file_text() {
  local prefix="$1" needle="$2" tries="${3:-12}"
  local i
  for ((i = 1; i <= tries; i++)); do
    dump_ui "$prefix"
    if python3 "$UI" "$OUT/$prefix.xml" --text "$needle" >/dev/null 2>&1; then
      return 0
    fi
    sleep 2
  done
  return 1
}

# 0. Wait for the app to appear, dismissing a launcher ANR dialog if the cold
# emulator boot leaves one on screen.
launch_ok=0
for ((i = 1; i <= 30; i++)); do
  dump_ui 00-launch
  if dismiss_anr "$OUT/00-launch.xml"; then
    continue
  fi
  if python3 "$UI" "$OUT/00-launch.xml" --text "Reelweft" >/dev/null 2>&1; then
    launch_ok=1
    break
  fi
  sleep 2
done
if [[ "$launch_ok" != "1" ]]; then
  echo "Reelweft home screen did not appear" >&2
  exit 1
fi

# Capture every page of the first-launch interactive tour for layout review,
# stepping through with Next, then dismiss it with Skip.
for step in 1 2 3 4 5 6 7; do
  dump_ui 00-tour
  if ! python3 "$UI" "$OUT/00-tour.xml" --text "Reelweft tour" >/dev/null 2>&1; then
    break
  fi
  capture "00-tour-$step"
  if ! tap_ui "$OUT/00-tour-$step.xml" --text "Next" --exact-text --pick first; then
    break
  fi
done
# Dismiss the first-launch interactive tour if it is still covering Home.
for ((i = 1; i <= 5; i++)); do
  dump_ui 00-launch
  if tap_ui "$OUT/00-launch.xml" --text "Skip" --exact-text --pick first; then
    sleep 2
    break
  fi
  sleep 1
done

# 1. Home feed should load from the live MovieBox provider.
sleep 20
capture 01-home

# 2. Search tab.
tap_ui "$OUT/01-home.xml" --text "Search" --pick bottom || true
sleep 2
capture 02-search

# 3. Type a query and submit with the IME action.
if tap_ui "$OUT/02-search.xml" --class-name EditText --pick first; then
  adb shell input text "Avatar"
  sleep 1
  adb shell input keyevent 66
  for ((i = 1; i <= 12; i++)); do
    sleep 3
    dump_ui 03-search-results
    if python3 "$UI" "$OUT/03-search-results.xml" --text "Avatar" --min-center-y 650 >/dev/null 2>&1 \
      || python3 "$UI" "$OUT/03-search-results.xml" --text "Something went wrong" >/dev/null 2>&1 \
      || python3 "$UI" "$OUT/03-search-results.xml" --text "No results" >/dev/null 2>&1; then
      break
    fi
  done
  capture 03-search-results

  # 4. Open the top result.
  if tap_ui "$OUT/03-search-results.xml" --desc-nonempty --exclude-desc "Search" --min-center-y 650 --max-center-y 2100 --pick top; then
    sleep 4
    capture 04-details
    if tap_ui "$OUT/04-details.xml" --desc "Add to Watchlist" --pick first; then
      sleep 1
      capture 04b-watchlist
    fi
    sleep 8
    adb shell input swipe 540 1850 540 700 350 || true
    sleep 2
    capture 05-details-sources

    # 5. Ask the engine to resolve the selected source.
    if tap_ui "$OUT/05-details-sources.xml" --text "Play ·" --pick bottom || tap_ui "$OUT/04-details.xml" --text "Play" --pick last; then
      if wait_for_file_text 06-ready "Ready to play" 15; then
        capture 06-ready
        tap_ui "$OUT/06-ready.xml" --text "Play" --pick last || true
        # Playback starts a media foreground service, so Android 13+ may ask
        # for notification permission as soon as the player opens.
        for ((i = 1; i <= 8; i++)); do
          dump_ui 06b-player-permission
          if tap_ui "$OUT/06b-player-permission.xml" --text "Allow" --exact-text --pick first; then
            sleep 2
            break
          fi
          if python3 "$UI" "$OUT/06b-player-permission.xml" --text "Up next" >/dev/null 2>&1; then
            break
          fi
          sleep 1
        done
        sleep 20
        capture 07-player
        dump_ui 07b-fullscreen
        tap_ui "$OUT/07b-fullscreen.xml" --text "Got it" --pick first || true
        sleep 1
        # Keep these gestures inside the 16:9 video surface at the top of the
        # half-screen player; below it sit clickable recommendation cards, and
        # a swipe that loses move events there can register as a poster tap.
        adb shell input tap 540 450 || true
        sleep 1
        capture 08-player-controls
        adb shell input swipe 260 450 820 450 450 || true
        sleep 0.3
        capture 08b-player-scrub
      fi
    fi
  fi
fi

# 6. Return to details, queue an offline download, then check Downloads.
dump_ui 08b-exit
tap_ui "$OUT/08b-exit.xml" --text "Got it" --pick first || true
sleep 1
adb shell input keyevent 4 || true
sleep 3
dump_ui 08b-mini-player
# Back minimizes the player to the floating mini-player; stop it before the
# download checks so it cannot cover later controls.
tap_ui "$OUT/08b-mini-player.xml" --desc "Stop playback" --pick first || true
sleep 2
dump_ui 08c-details
if ! tap_ui "$OUT/08c-details.xml" --desc "Download for offline" --pick first; then
  echo "Download button was not found on the details screen" >&2
  exit 1
fi
sleep 5
capture 08d-download-started
# Android 13+ asks for notification permission the first time a foreground
# download service starts. Allow it so the notification can report progress.
for ((i = 1; i <= 8; i++)); do
  dump_ui 08d-download-permission
  if tap_ui "$OUT/08d-download-permission.xml" --text "Allow" --exact-text --pick first; then
    sleep 2
    break
  fi
  if python3 "$UI" "$OUT/08d-download-permission.xml" --text "Downloads" >/dev/null 2>&1; then
    break
  fi
  sleep 1
done
capture 08e-download-queued
adb shell input keyevent 4 || true
sleep 3
dump_ui 09-main
if ! tap_ui "$OUT/09-main.xml" --text "Downloads" --pick bottom; then
  echo "Downloads tab was not reachable from the main screen" >&2
  exit 1
fi
sleep 2
capture 10-downloads
if ! tap_ui "$OUT/10-downloads.xml" --desc "Open " --pick first; then
  echo "Download title card was not found" >&2
  exit 1
fi
sleep 2
download_ready=0
for ((i = 1; i <= 200; i++)); do
  sleep 3
  dump_ui 10-download-title
  if python3 "$UI" "$OUT/10-download-title.xml" --text "Saved offline" >/dev/null 2>&1; then
    download_ready=1
    break
  fi
  if python3 "$UI" "$OUT/10-download-title.xml" --text "Download failed" >/dev/null 2>&1; then
    break
  fi
done
capture 10-downloads-complete
if [[ "$download_ready" != "1" ]]; then
  echo "Offline download did not complete during the smoke test" >&2
  exit 1
fi
if ! tap_ui "$OUT/10-downloads-complete.xml" --text "Play" --exact-text --pick first; then
  echo "Play button was not found for the saved download" >&2
  exit 1
fi
offline_ok=0
for ((i = 1; i <= 12; i++)); do
  sleep 1
  dump_ui 10c-offline-player
  if python3 "$UI" "$OUT/10c-offline-player.xml" --text "Could not start playback" >/dev/null 2>&1; then
    echo "Offline playback failed in the smoke test" >&2
    exit 1
  fi
  if python3 "$UI" "$OUT/10c-offline-player.xml" --desc "Fullscreen" >/dev/null 2>&1 \
    || python3 "$UI" "$OUT/10c-offline-player.xml" --desc "Exit fullscreen" >/dev/null 2>&1; then
    offline_ok=1
    break
  fi
done
capture 10b-offline-player
if [[ "$offline_ok" != "1" ]]; then
  echo "Offline player did not open in the smoke test" >&2
  exit 1
fi
adb shell input keyevent 4 || true
sleep 2
dump_ui 10d-after-minimize
tap_ui "$OUT/10d-after-minimize.xml" --desc "Stop playback" --pick first || true
sleep 1

# 7. Search history: clear the query, view recent searches, remove one entry.
if tap_ui "$OUT/10-downloads.xml" --text "Search" --pick bottom; then
  sleep 2
  capture 11-search-results
  if tap_ui "$OUT/11-search-results.xml" --desc "Clear search" --pick first; then
    sleep 2
    capture 12-search-history
    if tap_ui "$OUT/12-search-history.xml" --desc "Remove Avatar" --pick first; then
      sleep 2
      capture 13-search-history-removed
    fi
  fi
fi

# 8. You tab, watch library sub-screens, Settings and credits footer.
if ! tap_ui "$OUT/13-search-history-removed.xml" --text "You" --pick bottom; then
  dump_ui 13-search-history-removed
  if ! tap_ui "$OUT/13-search-history-removed.xml" --text "You" --pick bottom; then
    echo "You tab was not reachable from the main screen" >&2
    exit 1
  fi
fi
sleep 2
capture 14-you
if tap_ui "$OUT/14-you.xml" --text "See all" --pick first; then
  sleep 2
  capture 14b-you-library
  adb shell input keyevent 4 || true
  sleep 2
  capture 14c-you-return
fi
if tap_ui "$OUT/14c-you-return.xml" --desc "Settings" --pick first || tap_ui "$OUT/14-you.xml" --desc "Settings" --pick first; then
  sleep 2
  capture 15-settings
  # Scroll to the NetMirror server card and confirm the warning and URL field.
  for ((i = 1; i <= 5; i++)); do
    dump_ui 15a-settings-scroll
    if python3 "$UI" "$OUT/15a-settings-scroll.xml" --text "NetMirror server" >/dev/null 2>&1; then
      break
    fi
    adb shell input swipe 540 1750 540 650 350 || true
    sleep 1
  done
  capture 15b-settings-netmirror
  adb shell input keyevent 4 || true
  sleep 2
  capture 16-you-return
fi
for ((i = 1; i <= 4; i++)); do
  adb shell input swipe 540 1750 540 650 350 || true
  sleep 1
done
capture 17-you-scrolled
for ((i = 1; i <= 5; i++)); do
  if python3 "$UI" "$OUT/17-you-scrolled.xml" --text "Reelweft is made by" >/dev/null 2>&1; then
    break
  fi
  adb shell input swipe 540 1750 540 650 350 || true
  sleep 1
  capture 17-you-scrolled
done

# 9. Swipe between the main tabs (You -> Downloads -> Search -> Home).
for ((i = 1; i <= 3; i++)); do
  adb shell input swipe 180 600 980 600 280 || true
  sleep 1
done
capture 18-home-via-swipe

adb shell dumpsys activity activities > "$OUT/activities.txt" 2>&1 || true
adb logcat -d > "$OUT/logcat.txt" 2>&1 || true
if ! adb shell pidof "$PKG" >/dev/null 2>&1; then
  echo "Reelweft process is not running after launch" >&2
  exit 1
fi
echo "Emulator smoke capture completed."
