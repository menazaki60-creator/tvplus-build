#!/usr/bin/env bash
# The add-playlist flow as a first-time user walks it with the remote: Settings, Playlists page,
# the Playlists row that opens Manage Playlists, Add M3U, a real public playlist filled field by
# field with the d-pad, then the same for Xtream with a wrong address. Every step dumps the
# screen and writes the focused node and the visible labels into stage.txt, and takes a frame.
set -x
set +e
STAGE_FILE="${GITHUB_WORKSPACE:-.}/stage.txt"
stage() { echo "$1" >> "$STAGE_FILE"; }
dump() {
 for i in 1 2 3 4 5; do
  adb shell uiautomator dump "/sdcard/$1.xml" > /dev/null 2>&1
  adb pull "/sdcard/$1.xml" "$1.xml" > /dev/null 2>&1
  sz=$(wc -c < "$1.xml" 2>/dev/null || echo 0)
  if [ "$sz" -gt 300 ]; then return 0; fi
  sleep 1
 done
 return 1
}
shot() { adb shell screencap -p "/sdcard/$1.png"; adb pull "/sdcard/$1.png" "$1.png" > /dev/null 2>&1; }
labels() { grep -o 'text="[^"]*"' "$1" 2>/dev/null | sed 's/text=//; s/"//g' | grep -v '^$' | head -60 | tr '\n' '|'; }
# Centre of a node whose text is exactly the given words (buttons, not titles that contain them).
exact_center() {
 label="$1"; f="$2"
 grep -o "text=\"$label\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$f" 2>/dev/null |
 grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' |
 sed 's/\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]/\1 \2 \3 \4/' |
 awk '$3>$1 && $4>$2 {print int(($1+$3)/2), int(($2+$4)/2); exit}'
}
center_of() {
 label="$1"; f="$2"
 grep -o "text=\"[^\"]*$label[^\"]*\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$f" 2>/dev/null |
 grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' |
 sed 's/\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]/\1 \2 \3 \4/' |
 awk '$3>$1 && $4>$2 {print int(($1+$3)/2), int(($2+$4)/2); exit}'
}
tap_label() {
 xy=$(exact_center "$1" "$2")
 if [ -z "$xy" ]; then xy=$(center_of "$1" "$2"); fi
 if [ -n "$xy" ]; then
  stage "tap:$1:$xy"
  adb shell input tap $xy
  return 0
 fi
 stage "tap:$1:notfound"
 return 1
}
# Which node holds focus: its class, its text, and the label beside it when it is a field.
focused_node() {
 python3 - "$1" <<'PY'
import sys,xml.etree.ElementTree as ET
try:
    t=ET.parse(sys.argv[1])
except Exception:
    print("none"); raise SystemExit
for n in t.iter('node'):
    if n.get('focused')=='true':
        cls=n.get('class','').split('.')[-1]
        txt=n.get('text','')
        desc=n.get('content-desc','')
        print(cls, repr(txt), repr(desc), n.get('bounds'))
        raise SystemExit
print("none")
PY
}
wait_label() {
 label="$1"; f="$2"; tries="${3:-6}"
 for i in $(seq 1 "$tries"); do
  dump "$f"
  if labels "$f.xml" | grep -q "$label"; then return 0; fi
  sleep 2
 done
 return 1
}
# Compose drops characters from a long adb input text; feed it in short chunks.
type_text() {
 s="$1"
 while [ -n "$s" ]; do
  chunk="${s:0:4}"
  adb shell input text "$chunk"
  s="${s:4}"
  sleep 0.5
 done
 sleep 1
}
PUBLIC_M3U="https://iptv-org.github.io/iptv/categories/news.m3u"
WRONG_XTREAM="http://127.0.0.1:9"

adb wait-for-device
stage booted
adb install -r app/build/outputs/apk/debug/app-debug.apk
stage installed
# The TV emulator brings Gboard, whose window covers the lower half of the form and swallows
# taps meant for Add M3U. A TV has no soft keyboard; turn every IME off so keys land as they do
# on the device. adb input text still types (it injects key events).
adb shell ime list -s > ime_list.txt
for id in $(adb shell ime list -s | tr -d '\r'); do adb shell ime disable "$id"; done
adb shell settings put secure show_ime_with_hard_keyboard 0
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
 tap_label "Playlists" page.xml
fi
if wait_label "M3U URL" dlg 6; then opened=1; fi
stage "dialog_open=$opened:$(labels dlg.xml)"
shot 03_dialog

# --- M3U form: d-pad from Playlist Name to URL to EPG to Add ----------------------------------
if [ "$opened" = "1" ]; then
 tap_label "M3U URL" dlg.xml
 sleep 4
 dump m3u; shot 04_m3u_field1_name
 stage "m3u_field1:$(focused_node m3u.xml | tr '\n' ' ')"
 type_text "PublicNews"
 adb shell input keyevent 20; sleep 1
 dump m3u_f2; shot 05_m3u_field2_url
 stage "m3u_field2:$(focused_node m3u_f2.xml | tr '\n' ' ')"
 type_text "$PUBLIC_M3U"
 adb shell input keyevent 20; sleep 1
 dump m3u_f3; shot 06_m3u_field3_epg
 stage "m3u_field3:$(focused_node m3u_f3.xml | tr '\n' ' ')"
 adb shell input keyevent 20; sleep 1
 dump m3u_f4; shot 07_m3u_add_focused
 stage "m3u_add_focus:$(focused_node m3u_f4.xml | tr '\n' ' ')"
 adb shell input keyevent 23
 sleep 15
 dump after_add; shot 08_after_add
 stage "after_add:$(labels after_add.xml)"
 adb logcat -d | grep -i "TVPERF\|Failed\|Loaded\|playlist" | tail -20 > logcat_add.txt
fi

# --- Back to the guide (up to 6 BACKs, stop as soon as the guide is showing) -------------------
for i in 1 2 3 4 5 6; do
 adb shell input keyevent 4; sleep 2
 dump after_back
 if labels after_back.xml | grep -q "All Channels"; then break; fi
done
shot 09_after_back
stage "after_back:$(labels after_back.xml)"
adb shell am force-stop com.tvplus.player
sleep 2
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 45
dump restarted; shot 10_restarted
stage "restarted:$(labels restarted.xml)"
adb logcat -d | grep -i "TVPERF" | tail -10 > logcat_restart.txt

# --- Xtream with a wrong address, field by field with the d-pad ---------------------------------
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
 dump xt; shot 11_xt_field1_name
 stage "xt_field1:$(focused_node xt.xml | tr '\n' ' ')"
 type_text "WrongXtream"
 adb shell input keyevent 20; sleep 1
 dump xt_f2; shot 12_xt_field2_server
 stage "xt_field2:$(focused_node xt_f2.xml | tr '\n' ' ')"
 type_text "$WRONG_XTREAM"
 adb shell input keyevent 20; sleep 1
 dump xt_f3; shot 13_xt_field3_user
 stage "xt_field3:$(focused_node xt_f3.xml | tr '\n' ' ')"
 type_text "nobody"
 adb shell input keyevent 20; sleep 1
 dump xt_f4; shot 14_xt_field4_pass
 stage "xt_field4:$(focused_node xt_f4.xml | tr '\n' ' ')"
 type_text "nothing"
 adb shell input keyevent 20; sleep 1
 dump xt_f5; shot 15_xt_add_focused
 stage "xt_add_focus:$(focused_node xt_f5.xml | tr '\n' ' ')"
 adb shell input keyevent 23
 sleep 2
 shot 16_xt_result_2s; dump xt_result
 stage "xt_result_2s:$(labels xt_result.xml)"
 sleep 4
 shot 17_xt_result_6s; dump xt_result2
 stage "xt_result_6s:$(labels xt_result2.xml)"
 sleep 10
 shot 18_xt_result_16s; dump xt_result3
 stage "xt_result_16s:$(labels xt_result3.xml)"
 for i in 1 2 3 4 5 6; do
  adb shell input keyevent 4; sleep 2
  dump xt_back
  if labels xt_back.xml | grep -q "All Channels"; then break; fi
 done
 shot 19_xt_after_back
 stage "xt_after_back:$(labels xt_back.xml)"
 adb logcat -d | grep -i "TVPERF\|xtream\|Failed" | grep -iv "picker\|chrome\|launcher" | tail -20 > logcat_xtream.txt
else
 stage "dialog2:notopened:$(labels dlg2.xml)"
fi
adb shell wm size >> geometry.txt
stage done
exit 0
