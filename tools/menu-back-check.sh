#!/usr/bin/env bash
# The two back-button checks, each from a clean launch:
#   one Back with the overlay open closes the overlay and does not exit
#   a quick double Back from the player exits, and a slow pair does not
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
alive() { adb shell pidof com.tvplus.player 2>/dev/null | tr -d '\r' | grep -q '[0-9]'; }
uicenter() {
  label="$1"; dumpfile="$2"
  b=$(grep -o "text=\"[^\"]*$label[^\"]*\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$dumpfile" 2>/dev/null | head -1 | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]')
  [ -z "$b" ] && { echo ""; return 0; }
  echo "$b" | sed 's/\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]/\1 \2 \3 \4/' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'
}
fresh() {
  adb shell am force-stop com.tvplus.player
  sleep 2
  adb shell am start -n com.tvplus.player/com.example.MainActivity
  sleep 45
  dump g
  local t
  t=$(uicenter "Al Ittihad" g.xml)
  [ -n "$t" ] && adb shell input tap $t
  sleep 8
}
open_drawer() {
  adb shell input keyevent 23
  sleep 2
  for i in 1 2 3 4 5 6; do
    dump probe
    hasdesc "Movies" probe && return 0
    adb shell input keyevent 23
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
adb shell logcat -c
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 50
stage list_loaded

# A. One Back with the overlay open: overlay closes, the app stays.
fresh
if ! open_drawer; then stage no_drawer_for_back; shot b1; dump b1; exit 0; fi
adb shell input keyevent 4
sleep 2
dump b1
shot b1
alive && echo "single_back_app_alive: yes" >> verdict.txt || echo "single_back_app_alive: no" >> verdict.txt
hasdesc "Movies" b1 && echo "single_back_overlay_closed: no" >> verdict.txt || echo "single_back_overlay_closed: yes" >> verdict.txt
stage single_back_done

# B. A slow pair from the player: 1200 ms apart, which should not exit.
adb shell input keyevent 4
sleep 1.2
adb shell input keyevent 4
sleep 2
dump b2
shot b2
alive && echo "slow_pair_app_alive: yes" >> verdict.txt || echo "slow_pair_app_alive: no" >> verdict.txt
stage slow_pair_done

# C. A quick pair from the player: 250 ms apart, which should exit.
fresh
adb shell input keyevent 4
sleep 0.25
adb shell input keyevent 4
sleep 3
alive && echo "quick_pair_app_exited: no" >> verdict.txt || echo "quick_pair_app_exited: yes" >> verdict.txt
dump b3
shot b3
stage quick_pair_done

# D. A pair 600 ms apart, to see how wide the window is.
fresh
adb shell input keyevent 4
sleep 0.6
adb shell input keyevent 4
sleep 3
alive && echo "pair_600ms_app_exited: no" >> verdict.txt || echo "pair_600ms_app_exited: yes" >> verdict.txt
dump b4
shot b4
stage pair600_done

adb shell dumpsys window | grep -E "mCurrentFocus" > d_focus.txt
adb logcat -d | grep -A 15 "FATAL EXCEPTION" > d_crash.txt
stage done
exit 0
