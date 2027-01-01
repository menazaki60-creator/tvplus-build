#!/usr/bin/env bash
# The menus that live behind the player, plus the search popup and the add-playlist QR.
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
focused() {
 grep -o '<node[^>]*focused="true"[^>]*>' "$1" 2>/dev/null | head -1 | grep -o 'text="[^"]*"\|content-desc="[^"]*"' | tr '\n' ' '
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

# The player's own menus: options from Right, the list from Left.
xy=$(uicenter "Al Ittihad" base.xml)
[ -n "$xy" ] && adb shell input tap $xy
sleep 12
dump player; shot player
stage player_open
adb shell input keyevent 22; sleep 3
dump menu; shot menu
stage menu_done
adb shell input keyevent 4; sleep 2
adb shell input keyevent 21; sleep 3
dump drawer; shot drawer
stage drawer_done
adb shell input keyevent 4; sleep 2
adb shell input keyevent 4; sleep 3

# The search popup from the rail.
adb shell input keyevent 21; sleep 1.5
dump rail
xy=$(uicenter "" rail.xml)
# The magnifier has no text: find the search button by its content-desc.
b=$(grep -o 'content-desc="[^"]*[Ss]earch[^"]*"[^>]*bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' rail.xml | head -1 | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]')
if [ -n "$b" ]; then
 xy=$(echo "$b" | sed 's/\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]/\1 \2 \3 \4/' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}')
 adb shell input tap $xy; sleep 5
 shot card
 stage settings_card
 if goto "Playlists" card; then
  stage settings_playlists_focused
  adb shell input keyevent 23; sleep 5
  dump pl; shot pl
  stage playlists_open
  # The Playlists row opens the playlist dialog straight away in this build; if it ever lands
  # on a page of tiles instead, the Add tile is the way in.
  if goto "Add M3U" pl; then
   stage dialog_m3u_focused
   adb shell input keyevent 23; sleep 5
   dump add1; shot add1
   stage add_open
  elif goto "Add" pl; then
   stage playlists_add_focused
   adb shell input keyevent 23; sleep 5
   dump dlg; shot dlg
   stage dialog_open
   if goto "Add M3U" dlg; then
    stage dialog_m3u_focused
    adb shell input keyevent 23; sleep 5
    dump add1; shot add1
    stage add_open
   fi
  fi
 fi
fi
if [ -f add1.png ]; then
 for i in 1 2 3 4; do adb shell input keyevent 20; sleep 0.8; done
 stage add_scroll1
 for i in 1 2 3 4; do adb shell input keyevent 20; sleep 0.8; done
 dump add2; shot add2
 stage add_scroll2
fi
adb shell wm size >> geometry.txt
stage done
exit 0
