#!/usr/bin/env bash
# The Settings card: it opens over whatever is on screen, the d-pad walks its rows, a row opens
# its own page, Back closes the card and puts focus back on the rail, and the double back still
# leaves the app from the guide.
set -x
set +e
STAGE_FILE="${GITHUB_WORKSPACE:-.}/stage.txt"
stage() { echo "$1" >> "$STAGE_FILE"; }
stage start
dump() { adb shell uiautomator dump "/sdcard/$1.xml" > /dev/null 2>&1; adb pull "/sdcard/$1.xml" "$1.xml" > /dev/null 2>&1; }
shot() { adb shell screencap -p "/sdcard/$1.png"; adb pull "/sdcard/$1.png" "$1.png" > /dev/null 2>&1; }
alive() { adb shell dumpsys activity activities 2>/dev/null | grep -q "ResumedActivity.*com.tvplus.player"; }
focusline() { grep -o 'text="[^"]*"[^>]*focused="true"' "$1.xml" 2>/dev/null | head -2; }

adb wait-for-device
stage booted
adb install -r app/build/outputs/apk/debug/app-debug.apk
stage installed
adb shell pm disable-user --user 0 com.google.android.youtube > /dev/null 2>&1
adb shell pm disable-user --user 0 com.google.android.apps.youtube.tv > /dev/null 2>&1
adb shell am force-stop com.tvplus.player
sleep 2
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 50
dump g0
shot g0
stage list_loaded

# The rail: LEFT walks out of the list, then DOWN until Settings has focus.
adb shell input keyevent 21; sleep 1.5
: > rail_walk.txt
for i in $(seq 1 6); do
  dump probe
  { echo "rail step $i:"; focusline probe; } >> rail_walk.txt
  grep -q 'text="Settings"[^>]*focused="true"' probe.xml && break
  adb shell input keyevent 20; sleep 0.8
done
stage rail_settings
adb shell input keyevent 23; sleep 4
dump c1; shot c1
stage card_open

# The rows: walk down, dumping the focused row after every press.
: > card_walk.txt
for i in $(seq 1 9); do
  adb shell input keyevent 20; sleep 0.8
  dump r$i
  { echo "card step $i:"; focusline r$i; } >> card_walk.txt
done
dump c2; shot c2
stage card_walked

# The row that is focused opens its own page inside the card.
adb shell input keyevent 23; sleep 4
dump c3; shot c3
stage row_opened

# Back once: the row's page closes, the card stays.
adb shell input keyevent 4; sleep 2
dump c4; shot c4
stage row_back

# Back again: the card closes and the app is still there.
adb shell input keyevent 4; sleep 2.5
dump c5; shot c5
alive && echo "card_back_app_alive: yes" >> verdict.txt || echo "card_back_app_alive: no" >> verdict.txt
{ echo "focus after close:"; focusline c5; } >> verdict.txt
grep -q 'text="Settings"[^>]*focused="true"' c5.xml && echo "focus_back_on_rail: yes" >> verdict.txt || echo "focus_back_on_rail: no" >> verdict.txt
stage card_closed

# The double back still leaves the app from the guide.
adb shell input keyevent 4; sleep 0.6
adb shell input keyevent 4; sleep 3
alive && echo "quick_pair_app_exited: no" >> verdict.txt || echo "quick_pair_app_exited: yes" >> verdict.txt
dump c6; shot c6
stage done
exit 0
