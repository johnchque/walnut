#!/usr/bin/env bash
# Drives a debug build on a connected device and prints song-switch timings (milestone M5).
# The app must be open on the song list with at least 6 songs. Timings come from the
# app's SwitchTiming log: user action -> the new song reports isPlaying.
#
#   scripts/measure-switching.sh [rounds]   # default 5 rounds of: tap, tap, next, previous
set -euo pipefail

ROUNDS="${1:-5}"
PAUSE=1.5

# Prints the center "x y" of the first on-screen node whose text or content-desc equals $1.
center_of() {
  adb shell uiautomator dump /sdcard/measure-ui.xml >/dev/null
  adb shell cat /sdcard/measure-ui.xml | tr '>' '\n' \
    | grep -E "(text|content-desc)=\"$1\"" | head -1 \
    | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/' \
    | awk '{ printf "%d %d\n", ($1 + $3) / 2, ($2 + $4) / 2 }'
}

tap() {
  local xy
  xy="$(center_of "$1")"
  if [ -z "$xy" ]; then echo "Can't find \"$1\" on screen" >&2; exit 1; fi
  # shellcheck disable=SC2086
  adb shell input tap $xy
  sleep "$PAUSE"
}

# Song titles currently on screen, from the list (skips the header and mini-player).
visible_titles() {
  adb shell uiautomator dump /sdcard/measure-ui.xml >/dev/null
  adb shell cat /sdcard/measure-ui.xml | tr '>' '\n' | grep -oE 'text="[^"]+"' | sed -E 's/text="(.*)"/\1/' \
    | grep -vE ' · |^Songs$' | head -6
}

adb logcat -c
titles=()
while IFS= read -r line; do titles+=("$line"); done < <(visible_titles)  # bash 3.2 (macOS) has no mapfile
if [ "${#titles[@]}" -lt 4 ]; then echo "Need at least 4 songs on screen" >&2; exit 1; fi

for ((round = 0; round < ROUNDS; round++)); do
  tap "${titles[$((round % 2 + 1))]}"   # a song in the list
  tap "${titles[$((round % 2 + 2))]}"   # another song in the same, unchanged list
  tap "Next"
  tap "Previous"
done

sleep 1
adb logcat -d -s SwitchTiming:I | grep -oE '(Tap|Next|Previous) [0-9.]+ ms \(queue [0-9]+\)' \
  | awk '{ n[$1]++; s[$1] += $2; v[$1, n[$1]] = $2; q[$1] = $5 }
    END {
      for (k in n) {
        line = ""; for (i = 1; i <= n[k]; i++) line = line sprintf(" %.0f", v[k, i])
        printf "%-8s avg %6.1f ms  (n=%d, queue %s)  runs:%s\n", k, s[k] / n[k], n[k], q[k], line
      }
    }' | sed 's/)$//'
