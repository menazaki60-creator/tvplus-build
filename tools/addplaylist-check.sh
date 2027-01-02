#!/usr/bin/env bash
# The add-playlist flow as a first-time user walks it: Settings, Playlists page, the Playlists
# row that opens Manage Playlists, Add M3U, a real public playlist, then the same for Xtream
# with a wrong address. Every step dumps the screen and writes the visible labels into
# stage.txt, so a step that misses says so instead of quietly photographing the wrong screen.
set -x
set +e
STAGE_FILE="${GITHUB_WORKSPACE:-.}/stage.txt"
stage() { echo "$1" >> "$STAGE_FILE"; }
dump() { adb shell uiautomator dump "/sdcard/$1.xml" > /dev/null 2>&1; adb pull "/sdcard/$1.xml" "$1.xml" > /dev/null 2>&1; }
shot() { adb shell screencap -p "/sdcard/$1.png"; adb pull "/sdcard/$1.png" "$1.png" > /dev/null 2>&1; }
labels() { grep -o 'text="[^"]*"' "$1" 2>/dev/null | sed 's/text=//; s/"//g' | grep -v '^$' | head -60 | tr '\n' '|'; }
# Centre of the first node whose text contains the given words.
center_of() {
 label="$1"; f="$2"
 grep -o "text=\"[^\"]*$label[^\"]*\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$f" 2>/dev/null | head -1 |
 grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' |
 sed 's/\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]/\1 \2 \3 \4/' |
 awk '{print int(($1+$3)/2), int(($2+$4)/2)}'
}
tap_label() {
 xy=$(center_of "$1" "$2")
 if [ -n "$xy" ]; then
  stage "tap:$1:$xy"
  adb shell input tap $xy
  return 0
 fi
 stage "tap:$1:notfound"
 return 1
}
# Dump repeatedly until the named label shows up (or give up after $3 tries).
wait_label() {
 label="$1"; f="$2"; tries="${3:-6}"
 for i in $(seq 1 "$tries"); do
  dump "$f"
  if labels "$f.xml" | grep -q "$label"; then return 0; fi
  sleep 2
 done
 return 1
}
PUBLIC_M3U="https://iptv-org.github.io/iptv/categories/news.m3u"
WRONG_XTREAM="http://127.0.0.1:9"

adb wait-for-device
stage booted
adb install -r app/build/outputs/apk/debug/app-debug.apk
stage installed
adb shell am force-stop com.tvplus.player
sleep 2
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 55
dump base; shot 01_guide
stage "guide:$(labels base.xml)"
adb logcat -c

# --- Settings, then the Playlists page, then the Playlists row that opens the dialog ---------
adb shell input keyevent 21; sleep 2
dump rail
tap_label "Settings" rail.xml
sleep 5
dump card; shot 02_settings_card
stage "card:$(labels card.xml)"

opened=0
if tap_label "Playlists" card.xml; then
 sleep 4; dump page
 stage "page:$(labels page.xml)"
 # The page carries Back and a single "Playlists (M3U & Xtream)" row that opens the dialog.
 tap_label "Playlists" page.xml
fi
if wait_label "M3U URL" dlg 6; then opened=1; fi
if [ "$opened" = "0" ]; then
 stage retry_dpad
 adb shell input keyevent 20; sleep 1
 adb shell input keyevent 23; sleep 4
 if wait_label "M3U URL" dlg 6; then opened=1; fi
fi
stage "dialog_open=$opened:$(labels dlg.xml)"
shot 03_dialog

# --- M3U form --------------------------------------------------------------------------------
if [ "$opened" = "1" ]; then
 tap_label "M3U URL" dlg.xml
 sleep 4
 dump m3u; shot 04_m3u_form
 stage "m3u_form:$(labels m3u.xml)"
 tap_label "Playlist Name" m3u.xml
 sleep 1
 adb shell input text "PublicNews"
 sleep 1
 tap_label "M3U / M3U8 URL" m3u.xml
 sleep 1
 adb shell input text "$PUBLIC_M3U"
 sleep 2
 dump m3u_filled; shot 05_m3u_filled
 stage "m3u_filled:$(labels m3u_filled.xml)"
 tap_label "Add M3U" m3u_filled.xml
 sleep 15
 dump after_add; shot 06_after_add
 stage "after_add:$(labels after_add.xml)"
 adb logcat -d | grep -i "TVPERF\|Failed\|Loaded\|playlist" | tail -20 > logcat_add.txt
fi

# --- Does it show up in the list and the guide, and does it survive a restart -----------------
adb shell input keyevent 4; sleep 2
adb shell input keyevent 4; sleep 2
adb shell input keyevent 4; sleep 2
dump after_back; shot 07_after_back
stage "after_back:$(labels after_back.xml)"
adb shell am force-stop com.tvplus.player
sleep 2
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 45
dump restarted; shot 08_restarted
stage "restarted:$(labels restarted.xml)"
adb logcat -d | grep -i "TVPERF" | tail -10 > logcat_restart.txt

# --- Xtream with a wrong address ---------------------------------------------------------------
adb shell input keyevent 21; sleep 2
dump rail2
tap_label "Settings" rail2.xml
sleep 5
dump card2
tap_label "Playlists" card2.xml
sleep 4
dump page2
tap_label "Playlists" page2.xml
if wait_label "Xtream" dlg2 6; then
 stage "dialog2:$(labels dlg2.xml)"
 tap_label "Xtream" dlg2.xml
 sleep 4
 dump xt; shot 09_xtream_form
 stage "xtream_form:$(labels xt.xml)"
 tap_label "Playlist Name" xt.xml
 sleep 1
 adb shell input text "WrongXtream"
 tap_label "Server URL" xt.xml
 sleep 1
 adb shell input text "$WRONG_XTREAM"
 tap_label "Username" xt.xml
 sleep 1
 adb shell input text "nobody"
 tap_label "Password" xt.xml
 sleep 1
 adb shell input text "nothing"
 sleep 1
 dump xt_filled; shot 10_xtream_filled
 stage "xtream_filled:$(labels xt_filled.xml)"
 tap_label "Add Xtream" xt_filled.xml
 sleep 20
 dump xt_result; shot 11_xtream_result
 stage "xtream_result:$(labels xt_result.xml)"
 adb logcat -d | grep -i "TVPERF\|Failed\|xtream" | tail -20 > logcat_xtream.txt
else
 stage "dialog2:notopened:$(labels dlg2.xml)"
fi
adb shell wm size >> geometry.txt
stage done
exit 0
