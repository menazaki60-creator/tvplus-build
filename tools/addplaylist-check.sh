#!/usr/bin/env bash
# The add-playlist flow as a first-time user walks it: Settings, Playlists page, the Playlists
# row that opens Manage Playlists, Add M3U, a real public playlist, then the same for Xtream
# with a wrong address. Every step dumps the screen and writes the visible labels into
# stage.txt, so a step that misses says so instead of quietly photographing the wrong screen.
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
# Centre of the first node with real bounds whose text contains the given words.
center_of() {
 label="$1"; f="$2"
 grep -o "text=\"[^\"]*$label[^\"]*\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$f" 2>/dev/null |
 grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' |
 sed 's/\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]/\1 \2 \3 \4/' |
 awk '$3>$1 && $4>$2 {print int(($1+$3)/2), int(($2+$4)/2); exit}'
}
# Centre of a node whose text is exactly the given words (buttons, not titles that contain them).
exact_center() {
 label="$1"; f="$2"
 grep -o "text=\"$label\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$f" 2>/dev/null |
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
# Centre of the n-th EditText (1-based) in a dump.
field_center() {
 python3 - "$1" "$2" <<'PY'
import sys,xml.etree.ElementTree as ET
t=ET.parse(sys.argv[1]); want=int(sys.argv[2]); i=0
for n in t.iter('node'):
    if n.get('class','').endswith('EditText'):
        i+=1
        if i==want:
            b=n.get('bounds'); 
            import re
            m=re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', b)
            x1,y1,x2,y2=map(int,m.groups())
            print(int((x1+x2)/2), int((y1+y2)/2)); break
PY
}
tap_field() {
 xy=$(field_center "$1.xml" "$2")
 if [ -n "$xy" ]; then
  stage "tapfield:$2:$xy"
  adb shell input tap $xy
  sleep 1
  return 0
 fi
 stage "tapfield:$2:notfound"
 return 1
}
# Bring the n-th EditText into view: the form scrolls, so a field below the fold has to be
# swiped up into the dump before it can be tapped.
reveal_field() {
 want="$1"; f="$2"
 for i in 1 2 3 4; do
  dump "$f"
  if [ -n "$(field_center "$f.xml" "$want")" ]; then return 0; fi
  adb shell input swipe 960 950 960 500 400
  sleep 1
 done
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
# Which EditText holds focus (1-based), and what text it holds.
focused_field() {
 python3 - "$1" <<'PY'
import sys,xml.etree.ElementTree as ET
try:
    t=ET.parse(sys.argv[1])
except Exception:
    print("none"); raise SystemExit
i=0
for n in t.iter('node'):
    if n.get('class','').endswith('EditText'):
        i+=1
        if n.get('focused')=='true':
            print(i, n.get('text',''))
            raise SystemExit
print("none")
PY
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
# taps meant for Add M3U. A TV has no soft keyboard; turn every IME off so taps land as they do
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
 stage "m3u_focus0:$(focused_field m3u.xml | tr '\n' ' ')"
 type_text "PublicNews"
 dump m3u_name
 stage "m3u_name:$(focused_field m3u_name.xml | tr '\n' ' ')"
 adb shell input keyevent 20; sleep 1
 dump m3u_next
 stage "m3u_next:$(focused_field m3u_next.xml | tr '\n' ' ')"
 if [ "$(focused_field m3u_next.xml | cut -d' ' -f1)" != "2" ]; then
  stage "m3u_dpad_miss:$(focused_field m3u_next.xml | tr '\n' ' ')"
  tap_field m3u_next 2
  dump m3u_tap; stage "m3u_tap:$(focused_field m3u_tap.xml | tr '\n' ' ')"
 fi
 type_text "$PUBLIC_M3U"
 dump m3u_filled; shot 05_m3u_filled
 stage "m3u_filled:$(focused_field m3u_filled.xml | tr '\n' ' ')"
 stage "m3u_filled_labels:$(labels m3u_filled.xml)"
 tap_label "Add M3U" m3u_filled.xml
 sleep 15
 dump after_add; shot 06_after_add
 stage "after_add:$(labels after_add.xml)"
 adb logcat -d | grep -i "TVPERF\|Failed\|Loaded\|playlist" | tail -20 > logcat_add.txt
fi

# --- Back to the guide (up to 6 BACKs, stop as soon as the guide is showing) -------------------
for i in 1 2 3 4 5 6; do
 adb shell input keyevent 4; sleep 2
 dump after_back
 if labels after_back.xml | grep -q "All Channels"; then break; fi
done
shot 07_after_back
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
 stage "xt_focus0:$(focused_field xt.xml | tr '\n' ' ')"
 type_text "WrongXtream"
 dump xt_name; stage "xt_name:$(focused_field xt_name.xml | tr '\n' ' ')"
 adb shell input keyevent 20; sleep 1
 dump xt_next1; stage "xt_next1:$(focused_field xt_next1.xml | tr '\n' ' ')"
 if [ "$(focused_field xt_next1.xml | cut -d' ' -f1)" != "2" ]; then
  stage "xt_dpad_miss:$(focused_field xt_next1.xml | tr '\n' ' ')"
  tap_field xt_next1 2
 fi
 type_text "$WRONG_XTREAM"
 dump xt_next2; stage "xt_next2:$(focused_field xt_next2.xml | tr '\n' ' ')"
 reveal_field 3 xt_next2
 tap_field xt_next2 3
 type_text "nobody"
 dump xt_next3; stage "xt_next3:$(focused_field xt_next3.xml | tr '\n' ' ')"
 reveal_field 4 xt_next3
 tap_field xt_next3 4
 type_text "nothing"
 # Bring the Add button back into view after the scroll.
 adb shell input swipe 960 500 960 1000 400
 sleep 1
 dump xt_filled; shot 10_xtream_filled
 stage "xtream_filled:$(labels xt_filled.xml)"
 stage "xt_filled:$(focused_field xt_filled.xml | tr '\n' ' ')"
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
