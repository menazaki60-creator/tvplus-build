#!/usr/bin/env bash
# The Playback page: the four rows are there with their values, a value changes, Back steps out
# of the page before it closes the card, the double back still leaves, and the value survives a
# restart.
set -x
set +e
STAGE_FILE="${GITHUB_WORKSPACE:-.}/stage.txt"
stage() { echo "$1" >> "$STAGE_FILE"; }
stage start
dump() { adb shell uiautomator dump "/sdcard/$1.xml" > /dev/null 2>&1; adb pull "/sdcard/$1.xml" "$1.xml" > /dev/null 2>&1; }
shot() { adb shell screencap -p "/sdcard/$1.png"; adb pull "/sdcard/$1.png" "$1.png" > /dev/null 2>&1; }
alive() { adb shell dumpsys activity activities 2>/dev/null | grep -q "ResumedActivity.*com.tvplus.player"; }
uicenter() {
  label="$1"; dumpfile="$2"
  b=$(grep -o "text=\"[^\"]*$label[^\"]*\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$dumpfile" 2>/dev/null | head -1 | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]')
  [ -z "$b" ] && { echo ""; return 0; }
  echo "$b" | sed 's/\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]/\1 \2 \3 \4/' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'
}
open_card() {
  adb shell input keyevent 21; sleep 1.5
  dump probe
  xy=$(uicenter "Settings" probe.xml)
  [ -n "$xy" ] && adb shell input tap $xy
  sleep 4
  dump card
}
open_playback() {
  dump card
  xy=$(uicenter "Playback" card.xml)
  [ -n "$xy" ] && adb shell input tap $xy
  sleep 4
}
adb wait-for-device
stage booted
adb install -r app/build/outputs/apk/debug/app-debug.apk
stage installed
adb shell am force-stop com.tvplus.player
sleep 2
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 50
stage list_loaded

open_card
open_playback
dump p1; shot p1
grep -o 'text="[^"]*"' p1.xml > playback_text.txt 2>/dev/null || true
stage page_open
grep -q 'text="Buffer size"' p1.xml && echo "row_buffer: yes" >> verdict.txt || echo "row_buffer: no" >> verdict.txt
grep -q 'text="Video decode"' p1.xml && echo "row_video: yes" >> verdict.txt || echo "row_video: no" >> verdict.txt
grep -q 'text="Audio decode"' p1.xml && echo "row_audio_decode: yes" >> verdict.txt || echo "row_audio_decode: no" >> verdict.txt
grep -q 'text="Audio output"' p1.xml && echo "row_audio_output: yes" >> verdict.txt || echo "row_audio_output: no" >> verdict.txt

# Change the buffer size by pressing its own row.
xy=$(uicenter "Buffer size" p1.xml)
[ -n "$xy" ] && adb shell input tap $xy
sleep 4
dump p2; shot p2
grep -o 'text="[^"]*MB[^"]*"' p2.xml | head -3 >> verdict.txt
stage buffer_changed

# One Back leaves the page but not the card; a second closes the card.
adb shell input keyevent 4; sleep 2.5
dump p3; shot p3
grep -q 'text="Buffer size"' p3.xml && echo "back_to_list: yes" >> verdict.txt || echo "back_to_list: no" >> verdict.txt
adb shell input keyevent 4; sleep 2.5
dump p4; shot p4
grep -q 'text="Buffer size"' p4.xml && echo "card_still_open: yes" >> verdict.txt || echo "card_still_open: no" >> verdict.txt
alive && echo "card_closed_app_alive: yes" >> verdict.txt || echo "card_closed_app_alive: no" >> verdict.txt
stage card_closed

# The double back still leaves the app.
adb shell input keyevent 4; sleep 0.6
adb shell input keyevent 4; sleep 3
alive && echo "quick_pair_app_exited: no" >> verdict.txt || echo "quick_pair_app_exited: yes" >> verdict.txt
stage done

# Restart and look again: the value has to survive.
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 45
open_card
open_playback
dump p5; shot p5
grep -o 'text="[^"]*MB[^"]*"' p5.xml | head -3 > persisted_value.txt
stage restarted
exit 0
