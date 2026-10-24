#!/usr/bin/env bash
# Creates or removes a large synthetic music library on a connected device, for measuring
# switching speed and list performance (milestone M5 in docs/PLAN.md).
#
#   scripts/test-library.sh push [count]      # default 5000 songs, 30 s each
#   scripts/test-library.sh artists [count]   # default 300 artists, one tagged song each
#   scripts/test-library.sh remove            # removes both
#
# push: one small untagged MP3 is encoded locally (needs ffmpeg), pushed once, and copied on the
# device. Untagged files make MediaStore use the file name as the title, so every song is
# distinct. Files go to /sdcard/Music/MusicPlayerLargeTest/.
# artists: one song per artist, with names spread over A–Z and a few starting with a digit, for
# the Artists list and its fast scroller. Files go to /sdcard/Music/MusicPlayerArtistTest/.
set -euo pipefail

DIR=/sdcard/Music/MusicPlayerLargeTest
ARTIST_DIR=/sdcard/Music/MusicPlayerArtistTest
SECONDS_PER_SONG=30

scan() {
  adb shell content call --uri content://media --method scan_volume --arg external_primary >/dev/null
}

count_songs() {
  adb shell content query --uri content://media/external/audio/media --projection _id \
    --where "relative_path=\'Music/MusicPlayerLargeTest/\'" | grep -c '^Row' || true
}

case "${1:-}" in
  push)
    count="${2:-5000}"
    work="$(mktemp -d)"
    trap 'rm -rf "$work"' EXIT
    # 8 kbps mono keeps each song around 30 KB, so 5,000 songs need about 150 MB.
    ffmpeg -loglevel error -y -f lavfi -i "sine=frequency=440:duration=$SECONDS_PER_SONG" \
      -map_metadata -1 -ac 1 -ar 8000 -b:a 8k "$work/base.mp3"
    size_kb=$(( $(wc -c < "$work/base.mp3") / 1024 + 1 ))
    need_kb=$(( size_kb * count + 200 * 1024 ))  # plus a 200 MB safety margin
    free_kb=$(adb shell df -k /sdcard | awk 'NR==2 {print $4}')
    if [ "$free_kb" -lt "$need_kb" ]; then
      echo "Not enough space: need ~$((need_kb / 1024)) MB, device has $((free_kb / 1024)) MB free" >&2
      exit 1
    fi
    adb shell mkdir -p "$DIR"
    adb push "$work/base.mp3" "$DIR/.base.mp3" >/dev/null
    adb shell "i=1; while [ \$i -le $count ]; do cp $DIR/.base.mp3 \"$DIR/Track \$(printf %05d \$i).mp3\" || exit 1; i=\$((i+1)); done; rm $DIR/.base.mp3"
    scan
    echo "MediaStore now has $(count_songs) songs in $DIR"
    ;;
  artists)
    count="${2:-300}"
    work="$(mktemp -d)"
    trap 'rm -rf "$work"' EXIT
    ffmpeg -loglevel error -y -f lavfi -i "sine=frequency=440:duration=$SECONDS_PER_SONG" \
      -map_metadata -1 -ac 1 -ar 8000 -b:a 8k "$work/base.mp3"
    words=(Amber Blue Coral Delta Echo Falcon Garnet Harbor Indigo Juniper Kestrel Lumen Meadow
      Nova Onyx Pine Quartz River Silver Tidal Umber Velvet Willow Xenon Yonder Zephyr)
    mkdir "$work/out"
    for i in $(seq 1 "$count"); do
      if [ $((i % 25)) -eq 0 ]; then name="$((i % 9 + 1))0 Band $i"; else name="${words[$((i % 26))]} Band $i"; fi
      # Stream copy: only the tags change, so this is quick.
      ffmpeg -loglevel error -y -i "$work/base.mp3" -c copy \
        -metadata artist="$name" -metadata title="Song by $name" -metadata album="$name Album" \
        "$work/out/$(printf %04d "$i").mp3"
    done
    adb shell mkdir -p "$ARTIST_DIR"
    adb push "$work/out/." "$ARTIST_DIR/" >/dev/null
    scan
    echo "Pushed $count tagged songs (one per artist) to $ARTIST_DIR"
    ;;
  remove)
    adb shell rm -rf "$DIR" "$ARTIST_DIR"
    scan
    echo "Removed $DIR and $ARTIST_DIR; MediaStore has $(count_songs) songs left in $DIR"
    ;;
  *)
    sed -n '2,14p' "$0"
    exit 1
    ;;
esac
