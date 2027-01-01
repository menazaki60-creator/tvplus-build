#!/usr/bin/env bash
# The five-item pill in the fullscreen channel overlay, driven only by the d-pad, with a frame of
# every state: does Left reach the pill on Search, do Down presses move to the tabs, does OK open
# a tab, does OK on Search open the search screen, and does Right come back to the groups column?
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
hastext() { grep -q "text=\"$1" "$2.xml" 2>/dev/null; }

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

open_drawer() {
  adb shell input keyevent 23
  sleep 2
  wait_desc "Movies" 6 23
}

back_to_player() {
  # Leave whatever screen we are on and open a live channel again.
  adb shell input keyevent 4; sleep 1.5
  adb shell input keyevent 4; sleep 1.5
  dump rail
  xy=$(uicenter "Live TV" rail.xml)
  [ -n "$xy" ] && adb shell input tap $xy
  sleep 6
  dump guide
  target=$(uicenter "Al Ittihad" guide.xml)
  [ -n "$target" ] && adb shell input tap $target
  sleep 8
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

if ! open_drawer; then stage drawer_never_opened; shot g2; dump ui2; exit 0; fi
dump ui2
shot g2
stage drawer_open
grep -o 'content-desc="[^"]*"' ui2.xml > menu.txt 2>/dev/null || true

# LEFT twice: channels column, groups column, then the pill, where Search is the first item.
adb shell input keyevent 21; sleep 1
adb shell input keyevent 21; sleep 1
dump ui3
shot g3
stage search_focused

# DOWN once: the first tab (Live TV).
adb shell input keyevent 20; sleep 1
dump ui4
shot g4
stage first_tab_focused

# DOWN once more: Movies. OK opens it.
adb shell input keyevent 20; sleep 1
dump ui5
shot g5
adb shell input keyevent 23
sleep 6
dump ui6
shot g6
grep -o 'text="[^"]*"' ui6.xml > after_ok.txt 2>/dev/null || true
if has "Movies" ui6 && ! has "All Channels" ui6; then echo "tab_opened: Movies" >> verdict.txt; stage tab_opened_movies; else echo "tab_opened: no" >> verdict.txt; stage tab_did_not_open; fi

# Back to a playing channel, to the pill, and OK on Search (the first item).
back_to_player
if ! open_drawer; then stage drawer_never_opened_for_search; shot g7; dump ui7; exit 0; fi
adb shell input keyevent 21; sleep 1
adb shell input keyevent 21; sleep 1
dump ui8
adb shell input keyevent 23
sleep 4
dump ui9
shot g7
grep -o 'text="[^"]*"' ui9.xml > after_search.txt 2>/dev/null || true
if hastext "Search" ui9; then echo "search_opened: yes" >> verdict.txt; stage search_opened; else echo "search_opened: no" >> verdict.txt; stage search_did_not_open; fi

# Out of search, back to a channel, to the pill, then Right: the groups column has to answer.
adb shell input keyevent 4; sleep 2
back_to_player
if ! open_drawer; then stage drawer_never_opened_for_right; shot g8; dump ui10; exit 0; fi
adb shell input keyevent 21; sleep 1
adb shell input keyevent 21; sleep 1
adb shell input keyevent 22; sleep 1
dump ui11
shot g8
stage right_back_to_groups
adb shell input keyevent 20; sleep 1
adb shell input keyevent 23; sleep 2
dump ui12
shot g9
if has "Favourites" ui12 && ! has "Aghani Aghani TV" ui12; then echo "right_returned: groups" >> verdict.txt; stage groups_column_responds; else echo "right_returned: no" >> verdict.txt; stage groups_column_silent; fi

adb shell dumpsys window | grep -E "mCurrentFocus" > d_focus.txt
adb logcat -d | grep -A 15 "FATAL EXCEPTION" > d_crash.txt
stage done
exit 0
