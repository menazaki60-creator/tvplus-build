#!/usr/bin/env bash
# Two stills of the Settings screen: the list at rest, and the bottom of it after scrolling.
set -x
set +e
STAGE_FILE="${GITHUB_WORKSPACE:-.}/stage.txt"
stage() { echo "$1" >> "$STAGE_FILE"; }
stage start
dump() { adb shell uiautomator dump "/sdcard/$1.xml" > /dev/null 2>&1; adb pull "/sdcard/$1.xml" "$1.xml" > /dev/null 2>&1; }
shot() { adb shell screencap -p "/sdcard/$1.png"; adb pull "/sdcard/$1.png" "$1.png" > /dev/null 2>&1; }
uicenter() {
  label="$1"; dumpfile="$2"
  b=$(grep -o "text=\"[^\"]*$label[^\"]*\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$dumpfile" 2>/dev/null | head -1 | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]')
  [ -z "$b" ] && { echo ""; return 0; }
  echo "$b" | sed 's/\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]/\1 \2 \3 \4/' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'
}
adb wait-for-device
stage booted
adb install -r app/build/outputs/apk/debug/app-debug.apk
stage installed
adb shell am force-stop com.tvplus.player
sleep 2
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 50
dump guide
stage list_loaded
adb shell input keyevent 21; sleep 2
dump rail
xy=$(uicenter "Settings" rail.xml)
echo "rail settings at: $xy" > verdict.txt
[ -n "$xy" ] && adb shell input tap $xy
sleep 6
dump s1
shot s1
stage settings_open
# To the bottom of the list: walk down until the highlight stops moving, then still it.
for i in $(seq 1 10); do adb shell input keyevent 20; sleep 0.5; done
dump s2
shot s2
grep -o 'text="[^"]*"' s2.xml > settings_text.txt 2>/dev/null || true
stage scrolled
: > dpad_walk.txt
# Walk the list with the d-pad, dumping after every press so the movement is provable.
adb shell input keyevent 22; sleep 1.5
for i in $(seq 1 8); do
  adb shell input keyevent 20; sleep 0.8
  dump row$i
  {
    echo "step $i:"
    grep -o 'text="[^"]*"[^>]*focused="true"' row$i.xml 2>/dev/null | head -3
  } >> dpad_walk.txt
done
stage dpad_walk_done
# Then open About by tapping the row itself, so the frame does not depend on the walk.
dump cur
xy=$(uicenter "About" cur.xml)
echo "about row at: $xy" >> dpad_walk.txt
[ -n "$xy" ] && adb shell input tap $xy
sleep 6
dump a3
shot a3
grep -o 'text="[^"]*"' a3.xml > about_text.txt 2>/dev/null || true
stage about_open
adb shell dumpsys window | grep -E "mCurrentFocus" > d_focus.txt
stage done
exit 0
