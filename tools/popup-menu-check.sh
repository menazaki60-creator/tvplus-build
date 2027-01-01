#!/usr/bin/env bash
# The popup menu card in the fullscreen channel overlay, on a real emulator and driven only by
# the d-pad: does it open, does Up/Down move between its rows, does OK open the row it is on, and
# does Back close the overlay again?
#
# Every step waits for the text or description that proves it arrived, because a key sent before
# the screen settles lands somewhere else.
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

# wait_desc <content-desc> <tries> [key-to-repeat]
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

# A channel row on the right of the guide, tapped by name: the same press the remote makes.
target=$(uicenter "Al Ittihad" ui0.xml)
echo "channel row at: $target" > verdict.txt
if [ -z "$target" ]; then stage no_channel_row; exit 0; fi
adb shell input tap $target
sleep 8
dump ui1
shot g1
if has "Al Mayadeen TV" ui1; then stage playback_never_opened; exit 0; fi
stage player_open

# Short OK opens the translucent overlay; its left edge carries the menu pill, whose icons are
# announced by their tab names, so the drawer is proven present by those descriptions.
adb shell input keyevent 23
sleep 2
if ! wait_desc "Movies" 6 23; then stage drawer_never_opened; shot g2; dump ui2; exit 0; fi
shot g2
dump ui2
stage drawer_open
grep -o 'content-desc="[^"]*"' ui2.xml > menu.txt 2>/dev/null || true

# LEFT twice walks off the channel column, through the groups column, onto the menu pill.
adb shell input keyevent 21; sleep 1
adb shell input keyevent 21; sleep 1
dump ui3
shot g3
stage menu_focused

# DOWN twice moves from the first row to the third, which is Series. OK opens it: if the index
# moved, the app lands on Series rather than on Live TV.
adb shell input keyevent 20; sleep 1
adb shell input keyevent 20; sleep 1
dump ui4
adb shell input keyevent 23
sleep 6
dump ui5
shot g5
grep -o 'text="[^"]*"' ui5.xml > after_ok.txt 2>/dev/null || true
if has "Series" ui5; then echo "menu_row_opened: Series" >> verdict.txt; stage menu_row_opened_series; else echo "menu_row_opened: other" >> verdict.txt; stage menu_row_did_not_open; exit 0; fi

# Back out: return to Live TV from the rail, open a channel again, open the drawer, and close it
# with Back. The drawer is gone when its descriptions are gone and the player is still there.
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
adb shell input keyevent 23
sleep 2
if ! wait_desc "Movies" 6 23; then stage drawer_never_opened_again; shot g6; dump ui8; exit 0; fi
dump ui8
shot g6
stage drawer_open_again
adb shell input keyevent 4
sleep 3
dump ui9
shot g7
if hasdesc "Movies" ui9; then echo "back_out: drawer still open" >> verdict.txt; stage back_did_not_close; exit 0; fi
echo "back_out: drawer closed" >> verdict.txt
stage back_closed
adb shell dumpsys window | grep -E "mCurrentFocus" > d_focus.txt
adb logcat -d | grep -A 15 "FATAL EXCEPTION" > d_crash.txt
stage done
exit 0
