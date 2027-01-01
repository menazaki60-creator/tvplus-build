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
 adb shell input tap $xy
 sleep 4
 dump search; shot search
 stage search_open
 # Focus the field so the keyboard appears, the way it does for him.
 adb shell input keyevent 23; sleep 4
 dump search_kb; shot search_kb
 stage search_keyboard
 adb shell input keyevent 4; sleep 2
 adb shell input keyevent 4; sleep 2
fi

# Compose rows carry no label on the focused node, so the walk is steered by comparing the
# focused row's vertical centre with the label's: this tells the script which way to move and
# lets it stop on the right row instead of guessing a number of key presses.
cat > /tmp/rowcheck.py <<'PYEOF'
import re, sys
dump, label = sys.argv[1], sys.argv[2]
t = open(dump).read()
nodes = re.findall(r'<node[^>]*>', t)
def attr(n, a):
    m = re.search(a + r'="([^"]*)"', n)
    return m.group(1) if m else ''
rows = []
for n in nodes:
    b = [int(x) for x in re.findall(r'\d+', attr(n, 'bounds'))]
    if len(b) != 4:
        continue
    rows.append({'t': (attr(n, 'text') + ' ' + attr(n, 'content-desc')).lower(),
                 'f': attr(n, 'focused') == 'true', 'b': b})
lab = [r for r in rows if label.lower() in r['t']]
foc = [r for r in rows if r['f']]
if not lab:
    print('nolabel'); sys.exit()
if not foc:
    print('nofocus'); sys.exit()
L, F = lab[0]['b'], foc[0]['b']
ly, fy = (L[1] + L[3]) // 2, (F[1] + F[3]) // 2
if F[1] <= ly <= F[3]:
    print('ok')
elif fy < ly:
    print('down')
else:
    print('up')
PYEOF
# Walk the focus onto a row by its label, then open it.
goto() {
 label="$1"; base="$2"
 for i in 1 2 3 4 5 6 7 8 9 10 11 12; do
  dump "$base"
  d=$(python3 /tmp/rowcheck.py "$base.xml" "$label")
  stage "goto:$label:$d"
  case "$d" in
   ok) return 0 ;;
   down) adb shell input keyevent 20; sleep 1 ;;
   up) adb shell input keyevent 19; sleep 1 ;;
   *) return 1 ;;
  esac
 done
 return 1
}

# The add-playlist dialog and its QR, before and after scrolling the fields.
adb shell input keyevent 21; sleep 1.5
dump probe2
b=$(grep -o 'content-desc="[^"]*[Ss]ettings[^"]*"[^>]*bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' probe2.xml | head -1 | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]')
[ -z "$b" ] && b=$(grep -o 'text="Settings"[^>]*bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' probe2.xml | head -1 | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]')
if [ -n "$b" ]; then
 xy=$(echo "$b" | sed 's/\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]/\1 \2 \3 \4/' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}')
 adb shell input tap $xy; sleep 5
 shot card
 stage settings_card
 if goto "Playlists" card; then
  stage settings_playlists_focused
  adb shell input keyevent 23; sleep 5
  shot pl
  stage playlists_page
  if goto "Add" pl; then
   stage playlists_add_focused
   adb shell input keyevent 23; sleep 5
   shot dlg
   stage dialog_open
   if goto "Add M3U" dlg; then
    stage dialog_m3u_focused
    adb shell input keyevent 23; sleep 5
    dump add1; shot add1
    stage add_open
    for i in 1 2 3 4; do adb shell input keyevent 20; sleep 0.8; done
    stage add_scroll1
    for i in 1 2 3 4; do adb shell input keyevent 20; sleep 0.8; done
    dump add2; shot add2
    stage add_scroll2
   fi
  fi
 fi
fi
adb shell wm size >> geometry.txt
stage done
exit 0
