#!/usr/bin/env bash
# Group management on a real emulator: rename, move up, hide, and the column after each.
#
# Taps by text rather than counting d-pad steps: the column's focus chain is not what a count
# assumes, and a wrong step count lands the flow in the channel list (which is how the first
# attempt at this check wandered into Movies). Every tap is followed by a dump, and every stage
# writes a marker, so a failure names itself without a token to read the runner's log.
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
# Centre of the first node whose text matches exactly, from the newest dump.
center() {
  python3 - "$1" "$2" <<'PY'
import re,sys
dump,label=sys.argv[1],sys.argv[2]
try:
    t=open(dump,encoding='utf-8',errors='ignore').read()
except FileNotFoundError:
    print(""); raise SystemExit
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',t):
    if m.group(1)==label:
        x=(int(m.group(2))+int(m.group(4)))//2; y=(int(m.group(3))+int(m.group(5)))//2
        print(f"{x} {y}"); raise SystemExit
print("")
PY
}
tap_text() { # tap_text <dump> <label>
  local xy=$(center "$1" "$2")
  if [ -z "$xy" ]; then echo "MISSING: $2"; return 1; fi
  adb shell input tap $xy
  sleep 2.5
  return 0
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

# Into the group column: LEFT to the rail, RIGHT into the column.
adb shell input keyevent 21; sleep 1.5
adb shell input keyevent 22; sleep 1.5
dump ui1
shot g1
stage column_focused

# The way in: the Groups entry at the bottom of the column.
tap_text ui1 "Groups"
dump ui2
shot g2
stage manager_open

# The first real group in the manager, then its actions.
# The manager is centred, and its own title sits above its rows. The app behind it is still in
# the dump, so a row is a text inside the panel's x range and below its title.
FIRST=$(python3 - <<'PY'
import re
t=open('ui2.xml',encoding='utf-8',errors='ignore').read()
nodes=[]
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',t):
    label=m.group(1)
    x1,y1,x2,y2=(int(m.group(i)) for i in (2,3,4,5))
    nodes.append((label,x1,y1,x2,y2))
title=[n for n in nodes if n[0]=='Groups' and n[1]>600]
if not title:
    print(""); raise SystemExit
_,tx1,ty1,tx2,ty2=title[0]
rows=[n for n in nodes if n[2]>ty2 and tx1-40<=n[1]<=tx2+40 and n[0] not in ('Groups','Close','')]
rows.sort(key=lambda n:n[2])
print(rows[0][0] if rows else "")
PY
)
echo "first group: $FIRST"
tap_text ui2 "$FIRST"
dump ui3
shot g3
stage actions_open

# Rename it.
tap_text ui3 "Rename"
dump ui4
shot g4
adb shell input text "X"
sleep 1
dump ui4b
shot g4b
adb shell input keyevent 4
sleep 1
dump ui4c
tap_text ui4c "Save"
dump ui5
shot g5
stage renamed

# Move the renamed group up.
tap_text ui5 "${FIRST}X"
dump ui6
tap_text ui6 "Move up"
dump ui6b
shot g6
stage moved

# Hide it.
tap_text ui6b "${FIRST}X"
dump ui7
tap_text ui7 "Hide group"
dump ui7b
shot g7
stage hidden

# Close the manager: the column must no longer carry the hidden group.
tap_text ui7b "Close"
dump ui8
shot g8
stage closed

adb shell dumpsys window | grep -E "mCurrentFocus" > g_focus.txt
adb logcat -d | grep -A 15 "FATAL EXCEPTION" > g_crash.txt
stage done
exit 0
