#!/usr/bin/env bash
# Measures frame times while opening and closing an artist page (library Artists tab -> artist
# page -> back), using dumpsys gfxinfo. The app must be on the Artists tab.
#
#   scripts/measure-artist-transitions.sh "<artist name>" [rounds]   # default 6 rounds
set -euo pipefail

P=com.johnchque.musicplayer
ARTIST="$1"
ROUNDS="${2:-6}"

center_of() {
  adb shell uiautomator dump /sdcard/measure-ui.xml >/dev/null
  adb shell cat /sdcard/measure-ui.xml | tr '>' '\n' | grep -E "(text|content-desc)=\"$1\"" | head -1 \
    | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/' \
    | awk '{ printf "%d %d\n", ($1 + $3) / 2, ($2 + $4) / 2 }'
}

ARTIST_XY="$(center_of "$ARTIST")"
adb shell input tap $ARTIST_XY; sleep 1.5
BACK_XY="$(center_of "Back")"
adb shell input tap $BACK_XY; sleep 1.5

adb shell dumpsys gfxinfo "$P" reset >/dev/null
for ((i = 0; i < ROUNDS; i++)); do
  adb shell input tap $ARTIST_XY; sleep 1.2
  adb shell input tap $BACK_XY; sleep 1.2
done
adb shell dumpsys gfxinfo "$P" | grep -E 'Total frames rendered|Janky frames:|^9[05]th percentile|^99th percentile|Number Slow UI thread|Number Slow bitmap uploads|Number Slow issue draw commands|Number Frame deadline missed:'
