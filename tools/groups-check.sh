#!/usr/bin/env bash
# Group management on a real emulator, driven by the d-pad, with every step confirmed from a
# uiautomator dump before the next one is sent.
#
# Fixed key sequences were tried three times and each time the flow drifted, because a key sent
# before the screen settled lands somewhere else. So each step here waits for the text that
# proves it arrived, and retries the key a few times before giving up and naming the stage.
set -x
set +e

STAGE_FILE="${GITHUB_WORKSPACE:-.}/stage.txt"
stage() { echo "$1" >> "$STAGE_FILE"; }
stage start

dump() {
  adb shell uiautomator dump "/sdcard/$1.xml" > /dev/null 2>&1
  adb pull "/sdcard/$1.xml" "$1.xml" > /dev/null 2>&1
}
shot() {
  adb shell screencap -p "/sdcard/$1.png"
  adb pull "/sdcard/$1.png" "$1.png" > /dev/null 2>&1
}
has() { grep -q "text=\"$1\"" "$2.xml" 2>/dev/null; }

# wait_text <text> <tries> [key-to-repeat]
wait_text() {
  local want="$1" tries="$2" keypress="$3" i
  for i in $(seq 1 "$tries"); do
    dump probe
    if has "$want" probe; then cp probe.xml "seen_$(echo "$want" | tr ' ' '_').xml" 2>/dev/null; return 0; fi
    if [ -n "$keypress" ]; then adb shell input keyevent "$keypress"; fi
    sleep 1.5
  done
  return 1
}

adb wait-for-device
stage booted
adb install -r app/build/outputs/apk/debug/app-debug.apk
stage installed
adb shell pm disable-user --user 0 com.google.android.youtube > /dev/null 2>&1
adb shell pm disable-user --user 0 com.google.android.apps.youtube.tv > /dev/null 2>&1
adb shell am force-stop com.tvplus.player
sleep 2
adb logcat -c
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 50
shot g0
dump ui0
stage list_loaded

# LEFT into the rail, RIGHT into the group column, whose first item is the Groups entry.
adb shell input keyevent 21; sleep 2
adb shell input keyevent 22; sleep 2
dump ui1
shot g1
if ! has "Groups" ui1; then
  stage NO_GROUPS_ENTRY
  exit 0
fi
stage column_focused

# Open the manager: keep pressing OK until its Close row is on screen.
if ! wait_text "Close" 6 23; then stage manager_never_opened; shot g2; dump ui2; exit 0; fi
shot g2
dump ui2
stage manager_open

# The first group row is focused: OK opens its actions, whose first item is Rename.
adb shell input keyevent 23; sleep 2
if ! wait_text "Rename" 6 23; then stage actions_never_opened; shot g3; dump ui3; exit 0; fi
shot g3
dump ui3
stage actions_open

# Rename: OK on Rename, type into the focused field, close the keyboard, DOWN to Save, OK.
adb shell input keyevent 23; sleep 2
if ! wait_text "Save" 6 ""; then stage rename_dialog_missing; shot g4; dump ui4; exit 0; fi
adb shell input text "X"
sleep 1
adb shell input keyevent 4
sleep 1
dump ui4b
adb shell input keyevent 20; sleep 1
adb shell input keyevent 23; sleep 2
dump ui5
shot g5
if ! wait_text "Close" 4 ""; then stage rename_did_not_return; exit 0; fi
stage renamed

# Move it up: OK opens its actions, DOWN to Move up, OK.
adb shell input keyevent 23; sleep 2
if ! wait_text "Move up" 5 ""; then stage move_panel_missing; shot g6; dump ui6; exit 0; fi
adb shell input keyevent 20; sleep 1
adb shell input keyevent 23; sleep 2
dump ui6
shot g6
stage moved

# Hide it: OK opens its actions, three DOWNs to Hide group, OK.
adb shell input keyevent 23; sleep 2
if ! wait_text "Hide group" 5 ""; then stage hide_panel_missing; shot g7; dump ui7; exit 0; fi
for i in 1 2 3; do adb shell input keyevent 20; sleep 0.5; done
adb shell input keyevent 23; sleep 2
dump ui7
shot g7
stage hidden

# Close the manager and look at the column.
if ! wait_text "Close" 5 ""; then stage close_missing; exit 0; fi
adb shell input keyevent 20; sleep 0.5
adb shell input keyevent 23; sleep 2
dump ui8
shot g8
stage closed

adb shell dumpsys window | grep -E "mCurrentFocus" > g_focus.txt
adb logcat -d | grep -A 15 "FATAL EXCEPTION" > g_crash.txt
stage done
exit 0
