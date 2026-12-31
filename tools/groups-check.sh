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

# Move: take the second group and move it up one step. The first group has no Move up, which is
# correct, and expecting one there is what stopped the previous run.
adb shell input keyevent 20; sleep 1
adb shell input keyevent 23; sleep 2
if ! wait_text "Move up" 5 ""; then stage move_panel_missing; shot g6; dump ui6; exit 0; fi
adb shell input keyevent 20; sleep 1
adb shell input keyevent 23; sleep 2
dump ui6
shot g6
# The order changed if the group that was second now sits above the one that was first.
if python3 - <<'ORDER'
import re,sys
t=open('ui6.xml').read()
def y(name):
    m=re.search(r'text="%s"[^>]*bounds="\[(\d+),(\d+)\]' % re.escape(name), t)
    return int(m.group(2)) if m else -1
a,b=y("Egypt"),y("XLebanon")
print("egypt_y",a,"lebanon_y",b)
sys.exit(0 if 0 <= a < b else 1)
ORDER
then stage moved; else stage move_order_unchanged; exit 0; fi

# Hide the group that is focused now (the one that just moved). Hide is the panel's last item, so
# extra DOWNs clamp on it instead of overshooting.
adb shell input keyevent 23; sleep 2
if ! wait_text "Hide group" 5 ""; then stage hide_panel_missing; shot g7; dump ui7; exit 0; fi
for i in $(seq 1 5); do adb shell input keyevent 20; sleep 0.4; done
adb shell input keyevent 23; sleep 2
dump ui7
shot g7
# A hidden group leaves the list and comes back as a row with Unhide, below the visible rows, so
# walk to the bottom of the list before looking for it.
for i in $(seq 1 10); do adb shell input keyevent 20; sleep 0.3; done
dump ui7b
shot g7b
# The published evidence list is fixed in the workflow, so write the answer where it will be read.
grep -o 'text="[^"]*"' ui7b.xml > unhide_text.txt 2>/dev/null || true
if has "Unhide" ui7b; then echo "unhide yes" > unhide.txt; stage hidden; else echo "unhide no" > unhide.txt; stage hide_no_unhide_row; fi

# Close the manager and look at the column. Extra DOWNs clamp on the Close row.
for i in $(seq 1 12); do adb shell input keyevent 20; sleep 0.3; done
adb shell input keyevent 23; sleep 2
dump ui8
shot g8
if has "Close" ui8; then stage close_still_open; exit 0; fi
stage closed

# The second way back, independent of the panel: Settings, Hidden Groups & Channels, Unhide.
# Written with taps by text because that screen is a long list and a blind d-pad walk drifts.
uicenter() {
  label="$1"; dump="$2"
  b=$(grep -o "text=\"$label\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$dump" 2>/dev/null | head -1 | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]')
  if [ -z "$b" ]; then
    b=$(grep -o "content-desc=\"$label\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$dump" 2>/dev/null | head -1 | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]')
  fi
  [ -z "$b" ] && { echo ""; return 0; }
  echo "$b" | sed 's/\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]/\1 \2 \3 \4/' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'
}

adb shell input keyevent 21; sleep 1.5
dump rail
xy=$(uicenter "Settings" rail.xml)
echo "rail settings at: $xy" > settings_unhide.txt
[ -n "$xy" ] && adb shell input tap $xy
sleep 5
dump set1
shot g9
# The row title carries an ampersand, which uiautomator writes as &amp;, so match on a fragment
# of the title rather than the whole string.
uifind() {
  frag="$1"; dump="$2"
  b=$(grep -o "text=\"[^\"]*$frag[^\"]*\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$dump" 2>/dev/null | head -1 | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]')
  [ -z "$b" ] && { echo ""; return 0; }
  echo "$b" | sed 's/\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]/\1 \2 \3 \4/' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'
}
# The Hidden Groups & Channels row sits inside the Parental controls page, not on the main list.
xy=$(uicenter "Parental controls" set1.xml)
echo "parental row at: $xy" >> settings_unhide.txt
[ -n "$xy" ] && adb shell input tap $xy
sleep 4
dump set1b
found=""
for i in $(seq 1 14); do
  xy=$(uifind "Hidden Groups" set1b.xml)
  if [ -n "$xy" ]; then found="$xy"; break; fi
  adb shell input keyevent 20; sleep 0.6
  dump set1b
done
echo "hidden row at: $found" >> settings_unhide.txt
if [ -z "$found" ]; then stage settings_hidden_row_missing; exit 0; fi
adb shell input tap $found
sleep 4
dump set2
shot g10
grep -o 'text="[^"]*"' set2.xml >> settings_unhide.txt 2>/dev/null || true
if ! has "Group: Lebanon" set2; then stage settings_dialog_no_group; exit 0; fi
stage settings_dialog_shows_group

# Unhide it from the dialog, then confirm the row is gone.
xy=$(uicenter "Unhide" set2.xml)
echo "unhide button at: $xy" >> settings_unhide.txt
[ -n "$xy" ] && adb shell input tap $xy
sleep 3
dump set3
shot g11
if has "Group: Lebanon" set3; then stage settings_unhide_did_nothing; exit 0; fi
stage settings_unhidden

# Close the dialog, go back to the guide and look for the group in the column again.
xy=$(uicenter "Close" set3.xml)
[ -n "$xy" ] && adb shell input tap $xy
sleep 3
adb shell am force-stop com.tvplus.player
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 45
dump ui9
shot g12
grep -o 'text="[^"]*"' ui9.xml >> settings_unhide.txt 2>/dev/null || true
if has "Lebanon" ui9; then stage group_back_in_column; else stage group_missing_after_unhide; exit 0; fi
stage done

adb shell dumpsys window | grep -E "mCurrentFocus" > g_focus.txt
adb logcat -d | grep -A 15 "FATAL EXCEPTION" > g_crash.txt
exit 0
