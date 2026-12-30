#!/usr/bin/env bash
# Land the guide on one of the user's own channels and photograph it with its programme.
#
# Run after tools/guide_leg.sh, which leaves the app on the Guide with the grid focused near row
# 131. His channels sit thousands of rows down an alphabetical playlist (LBC International is
# around row 5000), so this pages down with PAGE_DOWN, which the guide maps to a one-page jump,
# and checks the dump between batches. PAGE_DOWN overshoots by up to one page, so a step-back
# walk follows whenever the target is not in view.
#
# Usage: guide_seek.sh "<channel name>" [approximate row] [max batches of five pages]
# Exit codes: 0 finished (found or not, the dump says which), 4 the app never came to front.
set -u

TARGET="${1:-}"
APPROX="${2:-0}"
MAX_BATCHES="${3:-130}"

focus() { adb shell dumpsys window 2>/dev/null | grep -E 'mCurrentFocus' | tail -1; }
app_front() { focus | grep -q "com.tvplus.player"; }
note() { echo "guide_seek: $*" >> focus.txt; }
dump_ui() {
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui.xml
  grep -q "com.tvplus.player" /tmp/ui.xml
}
ui_texts() { tr '>' '\n' < /tmp/ui.xml | grep -o 'text="[^"]*"' | sed 's/text="//; s/"$//' | grep -v '^$'; }
# Channel numbers only: everything after the grid's own header, so the category counts on the
# left rail (11126, 456, 1091) cannot be mistaken for the row number.
last_row_number() { ui_texts | awk '/CHANNELS/{f=1} f' | grep -E '^[0-9]{1,5}$' | awk '$1>0' | sort -n | tail -1; }

if [ -z "$TARGET" ]; then echo "guide_seek: no target given, nothing to do"; exit 0; fi
note "seek target '$TARGET' approx row $APPROX"

if ! app_front; then
  note "app not in front before the seek, relaunching"
  adb shell am force-stop com.tvplus.player >/dev/null 2>&1
  sleep 1
  adb shell am start -n com.tvplus.player/com.example.MainActivity >/dev/null 2>&1
  sleep 12
  adb shell input keyevent 23
  sleep 4
  for i in 1 2 3 4; do
    dump_ui || true
    if grep -q "Parental controls" /tmp/ui.xml || grep -q "Playlists (M3U" /tmp/ui.xml; then
      adb shell input keyevent 4
      sleep 3
    else
      break
    fi
  done
fi
if ! app_front; then note "app never came to the front: $(focus)"; exit 4; fi

found=0
pages=0
for b in $(seq "$MAX_BATCHES"); do
  for k in 1 2 3 4 5; do adb shell input keyevent 93; sleep 0.12; done
  sleep 0.6
  pages=$((pages + 5))
  dump_ui || { sleep 1; continue; }
  if grep -q "$TARGET" /tmp/ui.xml; then found=1; note "found '$TARGET' after $pages pages"; break; fi
  last=$(last_row_number)
  note "batch $b pages=$pages last_row=${last:-none}"
  # Stop paging once the window is clearly past the target: the row numbers in the dump are the
  # app's own, and the playlist index is only an estimate, so allow a wide margin.
  if [ "$APPROX" -gt 0 ] && [ -n "${last:-}" ] && [ "$last" -gt $((APPROX + 200)) ]; then
    note "past the target (last_row=$last), walking back"
    break
  fi
done

if [ "$found" = "0" ]; then
  for i in $(seq 200); do
    adb shell input keyevent 19
    sleep 0.08
    if [ $((i % 3)) -eq 0 ]; then
      dump_ui || continue
      if grep -q "$TARGET" /tmp/ui.xml; then found=1; note "found '$TARGET' walking back at step $i"; break; fi
    fi
  done
fi

sleep 2
bash tools/shot.sh sweep_16_seek_target.png
{ echo "=== screen text on the seek target ($TARGET) ==="; dump_ui >/dev/null 2>&1; ui_texts | head -90; } >> epg_rows.txt
adb logcat -d | grep -E "guide page start|epg coverage|epg manifest|epg url=" | tail -12 >> epg_rows.txt || true
note "seek finished found=$found pages=$pages last_row=$(last_row_number)"
adb shell dumpsys window | grep -E "mCurrentFocus" >> focus.txt || true
exit 0
