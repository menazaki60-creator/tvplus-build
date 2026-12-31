#!/usr/bin/env bash
# Group management on a real emulator: rename, move up, hide, and the column after each.
#
# Every step writes a marker into stage.txt, so a failure names itself without a token to read
# the runner's log. The uiautomator dumps are the evidence: they carry the group names and
# order that the stills can only suggest.
set -x
set +e

STAGE_FILE="${GITHUB_WORKSPACE:-.}/stage.txt"
stage() { echo "$1" >> "$STAGE_FILE"; }
stage start

dump() { # dump <name>
  adb shell uiautomator dump "/sdcard/$1.xml" > /dev/null 2>&1
  adb pull "/sdcard/$1.xml" "$1.xml" > /dev/null 2>&1
}
shot() { # shot <name>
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

# Into the rail, then right into the group column.
key 21 2
key 22 2
# Walk to the bottom of the column, where the Groups entry sits.
for i in $(seq 1 14); do adb shell input keyevent 20; sleep 0.5; done
shot g1
dump ui1
stage column_bottom

# Open group management.
key 23 4
shot g2
dump ui2
stage manager_open

# First group row, then its actions.
key 23 3
shot g3
dump ui3
stage actions_open

# Rename: the first action, then type into the field and save.
key 23 3
dump ui4
adb shell input text "X"
sleep 1
shot g4
adb shell input keyevent 4   # close the keyboard
sleep 1
key 20 1
key 23 3
shot g5
dump ui5
stage renamed

# Move the same group up: open its actions, second item.
key 23 3
key 20 1
key 23 3
shot g6
dump ui6
stage moved

# Hide it: open its actions, last item.
key 23 3
for i in 1 2 3; do adb shell input keyevent 20; sleep 0.4; done
key 23 3
shot g7
dump ui7
stage hidden

# Back out to the app: the column must no longer carry the hidden group.
key 23 3
sleep 2
shot g8
dump ui8
stage closed

adb shell dumpsys window | grep -E "mCurrentFocus" > g_focus.txt
adb logcat -d | grep -A 15 "FATAL EXCEPTION" > g_crash.txt
stage done
exit 0
