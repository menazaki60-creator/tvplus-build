#!/usr/bin/env bash
# Every surface that should be a card over the live screen, photographed one at a time at TV size.
set -x
set +e
STAGE_FILE="${GITHUB_WORKSPACE:-.}/stage.txt"
stage() { echo "$1" >> "$STAGE_FILE"; }
stage start
dump() { adb shell uiautomator dump "/sdcard/$1.xml" > /dev/null 2>&1; adb pull "/sdcard/$1.xml" "$1.xml" > /dev/null 2>&1; }
shot() { adb shell screencap -p "/sdcard/$1.png"; adb pull "/sdcard/$1.png" "$1.png" > /dev/null 2>&1; }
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
adb shell am force-stop com.tvplus.player
sleep 2
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 50
dump base; shot base
stage guide

# The channel list from Left.
adb shell input keyevent 21; sleep 3
dump left; shot left
stage left_done
adb shell input keyevent 4; sleep 2

# The channel options menu from Right.
adb shell input keyevent 22; sleep 3
dump right; shot right
stage right_done
# Its Groups row, if it has one.
xy=$(uicenter "Groups" right.xml)
[ -n "$xy" ] && adb shell input tap $xy
sleep 3
dump groupmenu; shot groupmenu
stage groupmenu_done
adb shell input keyevent 4; sleep 2
adb shell input keyevent 4; sleep 2

# The Settings card and the Playback page inside it.
adb shell input keyevent 21; sleep 1.5
dump probe
xy=$(uicenter "Settings" probe.xml)
[ -n "$xy" ] && adb shell input tap $xy
sleep 4
dump settings; shot settings
stage settings_done
xy=$(uicenter "Playback" settings.xml)
[ -n "$xy" ] && adb shell input tap $xy
sleep 4
dump playback; shot playback
stage playback_done
adb shell input keyevent 4; sleep 2
adb shell input keyevent 4; sleep 2

# Width of the visible card against the screen, from the dumps, so the answer is measured.
for f in settings playback left right groupmenu; do
  echo "== $f" >> geometry.txt
  grep -o 'bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' $f.xml | sort -u | head -3 >> geometry.txt
done
adb shell wm size >> geometry.txt
stage done
exit 0
