#!/usr/bin/env bash
# Measures frame times while swiping between library tabs (Songs <-> Artists) on a connected
# device, using dumpsys gfxinfo. The app must be open on the library.
#
#   scripts/measure-tab-swipes.sh [swipes]   # default 10
set -euo pipefail

P=com.johnchque.musicplayer
SWIPES="${1:-10}"
read -r W H < <(adb shell wm size | awk -F'[ x]' '/Physical/ {print $3, $4}')
Y=$((H / 2))

adb shell dumpsys gfxinfo "$P" reset >/dev/null
for ((i = 0; i < SWIPES; i++)); do
  if ((i % 2 == 0)); then
    adb shell input swipe $((W * 85 / 100)) $Y $((W * 20 / 100)) $Y 250
  else
    adb shell input swipe $((W * 20 / 100)) $Y $((W * 85 / 100)) $Y 250
  fi
  sleep 0.8
done
adb shell dumpsys gfxinfo "$P" | grep -E 'Total frames rendered|Janky frames:|^50th|^90th|^95th|^99th|Number Slow UI thread|Number Frame deadline missed'
