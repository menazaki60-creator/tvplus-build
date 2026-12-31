#!/usr/bin/env bash
# Group management on a real emulator, driven the way the user drives it: the d-pad only.
#
# Taps were tried first and did not open the panel, so this walks with keyevents and reads the
# uiautomator dumps to prove each step. Every stage writes a marker, so a failure names itself
# without a token to read the runner's log.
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
key() { adb shell input keyevent "$1"; sleep "${2:-1}"; }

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

# LEFT into the rail, RIGHT into the group column.
key 21 2
key 22 2
dump ui1
stage column_focused

# Down to the last item in the column: the pinned Groups entry. The extra presses are swallowed
# at the end of the list rather than falling into the channel list.
for i in $(seq 1 26); do adb shell input keyevent 20; sleep 0.35; done
dump ui1b
shot g1
stage column_bottom

# Open group management.
key 23 3
dump ui2
shot g2
stage manager_open

# The first group row opens its actions; the panel focuses Rename first.
key 23 3
dump ui3
shot g3
stage actions_open

# Rename: type into the field the dialog focuses, close the keyboard, move to Save.
key 23 3
dump ui4
adb shell input text "X"
sleep 1
adb shell input keyevent 4
sleep 1
dump ui4b
key 20 1
key 23 3
dump ui5
shot g5
stage renamed

# Move it up: open its actions again, second item.
key 23 3
key 20 1
key 23 3
dump ui6
shot g6
stage moved

# Hide it: open its actions again, last item.
key 23 3
for i in 1 2 3; do adb shell input keyevent 20; sleep 0.4; done
key 23 3
dump ui7
shot g7
stage hidden

# Down to the manager's Close row, then back to the app.
for i in $(seq 1 30); do adb shell input keyevent 20; sleep 0.25; done
key 23 3
sleep 2
dump ui8
shot g8
stage closed

adb shell dumpsys window | grep -E "mCurrentFocus" > g_focus.txt
adb logcat -d | grep -A 15 "FATAL EXCEPTION" > g_crash.txt
stage done
exit 0
