#!/usr/bin/env bash
# The popup menus in the fullscreen player, on a real emulator and driven only by the d-pad:
# does the channel overlay open, does the menu card take the d-pad, do Up/Down move between its
# rows, does OK open the row it is on, does the side options panel open, and does Back close it.
#
# Every state is also photographed, because the shape of these panels is what is being judged.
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
hasdesc() { grep -q "content-desc=\"$1\"" "$2.xml" 2>/dev/null; }

wait_desc() {
  local want="$1" tries="$2" keypress="$3" i
  for i in $(seq 1 "$tries"); do
    dump probe
    if hasdesc "$want" probe; then return 0; fi
    if [ -n "$keypress" ]; then adb shell input keyevent "$keypress"; fi
    sleep 1.5
  done
  return 1
}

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
adb shell pm disable-user --user 0 com.google.android.youtube > /dev/null 2>&1
adb shell pm disable-user --user 0 com.google.android.apps.youtube.tv > /dev/null 2>&1
adb shell am force-stop com.tvplus.player
sleep 2
adb logcat -c
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 50
dump ui0
shot g0
stage list_loaded

target=$(uicenter "Al Ittihad" ui0.xml)
echo "channel row at: $target" > verdict.txt
if [ -z "$target" ]; then stage no_channel_row; exit 0; fi
adb shell input tap $target
sleep 8
dump ui1
shot g1
if has "Al Mayadeen TV" ui1; then stage playback_never_opened; exit 0; fi
stage player_open

# --- the channel overlay: default focus, the menu card, and a row mid-list ---
adb shell input keyevent 23
sleep 2
if ! wait_desc "Movies" 6 23; then stage drawer_never_opened; shot g2; dump ui2; exit 0; fi
dump ui2
shot g2
stage drawer_open
grep -o 'content-desc="[^"]*"' ui2.xml > menu.txt 2>/dev/null || true

adb shell input keyevent 21; sleep 1
adb shell input keyevent 21; sleep 1
dump ui3
shot g3
stage menu_focused

adb shell input keyevent 20; sleep 1
adb shell input keyevent 20; sleep 1
dump ui4
shot g4
stage menu_row_moved

adb shell input keyevent 23
sleep 6
dump ui5
shot g5
grep -o 'text="[^"]*"' ui5.xml > after_ok.txt 2>/dev/null || true
if has "Series" ui5; then echo "menu_row_opened: Series" >> verdict.txt; stage menu_row_opened_series; else echo "menu_row_opened: other" >> verdict.txt; stage menu_row_did_not_open; fi

# --- back to Live TV, then the side options panel: default row, a row mid-list, and whatever the
# --- OK on that row opens ---
adb shell input keyevent 21; sleep 1.5
dump ui6
xy=$(uicenter "Live TV" ui6.xml)
echo "rail live tv at: $xy" >> verdict.txt
[ -n "$xy" ] && adb shell input tap $xy
sleep 6
dump ui7
target=$(uicenter "Al Ittihad" ui7.xml)
[ -n "$target" ] && adb shell input tap $target
sleep 8
adb shell input keyevent 22
sleep 3
dump ui8
shot g6
if grep -q 'text="Record"' ui8.xml || grep -q 'text="Audio"' ui8.xml; then stage side_options_open; else stage side_options_missing; fi
adb shell input keyevent 20; sleep 1
adb shell input keyevent 20; sleep 1
adb shell input keyevent 20; sleep 1
dump ui9
shot g7
stage side_options_row_moved
adb shell input keyevent 23
sleep 4
dump ui10
shot g8
stage side_options_opened_row

# --- back out: the overlay opens with OK and closes with Back ---
adb shell input keyevent 4; sleep 2
adb shell input keyevent 4; sleep 2
dump ui11
adb shell input keyevent 23
sleep 2
if ! wait_desc "Movies" 6 23; then stage drawer_never_opened_again; shot g9; dump ui12; exit 0; fi
dump ui12
shot g9
stage drawer_open_again
adb shell input keyevent 4
sleep 3
dump ui13
shot g10
if hasdesc "Movies" ui13; then echo "back_out: drawer still open" >> verdict.txt; stage back_did_not_close; exit 0; fi
echo "back_out: drawer closed" >> verdict.txt
stage back_closed
adb shell dumpsys window | grep -E "mCurrentFocus" > d_focus.txt
adb logcat -d | grep -A 15 "FATAL EXCEPTION" > d_crash.txt
stage done
exit 0
