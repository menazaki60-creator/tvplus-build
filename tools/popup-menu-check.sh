#!/usr/bin/env bash
# The seven acceptance checks for the overlay d-pad, driven only by the remote, with a frame of
# every state:
#   1 Left from the channels column reaches Search on the pill
#   2 Left again does nothing
#   3 Up and Down walk all five rows of the pill
#   4 OK on Search opens the search screen
#   5 OK on a tab opens that tab
#   6 Right returns to the groups column, and Right again to the channels column
#   7 Back closes the overlay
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
focused() {
  python3 - "$1.xml" <<'PY' >> focus.txt 2>/dev/null
import re,sys
t=open(sys.argv[1]).read()
out=[]
for m in re.finditer(r'<node[^>]*focused="true"[^>]*>',t):
    s=m.group(0)
    b=re.search(r'bounds="([^"]*)"',s)
    d=re.search(r'content-desc="([^"]*)"',s)
    x=re.search(r'text="([^"]*)"',s)
    out.append("bounds=%s desc=%s text=%s" % (b.group(1) if b else '?', d.group(1) if d else '', x.group(1) if x else ''))
print(sys.argv[1], '|', ' ; '.join(out) if out else 'none')
PY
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
  for i in 1 2 3 4 5 6; do
    dump probe
    hasdesc "Movies" probe && return 0
    adb shell input keyevent 23
    sleep 1.5
  done
  return 1
}

play_channel() {
  dump guide
  local t
  t=$(uicenter "Al Ittihad" guide.xml)
  [ -n "$t" ] && adb shell input tap $t
  sleep 8
}

back_to_player() {
  adb shell input keyevent 4; sleep 1.5
  adb shell input keyevent 4; sleep 1.5
  dump rail
  local xy
  xy=$(uicenter "Live TV" rail.xml)
  [ -n "$xy" ] && adb shell input tap $xy
  sleep 6
  play_channel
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
play_channel
dump ui1
shot g1
has "Al Mayadeen TV" ui1 && { stage playback_never_opened; exit 0; }
stage player_open

if ! open_drawer; then stage drawer_never_opened; shot g2; dump ui2; exit 0; fi
dump ui2
shot g2
focused ui2
cp ui2.xml c0.xml 2>/dev/null || true
cp g2.png c0.png 2>/dev/null || true
stage drawer_open
grep -o 'content-desc="[^"]*"' ui2.xml > menu.txt 2>/dev/null || true

# Layout checks: no row may be cut by the bottom of either list, and the banner must not cover rows.
python3 - <<'ANALYSE' >> verdict.txt 2>/dev/null
import re
t=open('c0.xml').read()
nodes=[]
for m in re.finditer(r'<node[^>]*>',t):
    s=m.group(0)
    b=re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',s)
    if not b: continue
    nodes.append(dict(
        x1=int(b.group(1)),y1=int(b.group(2)),x2=int(b.group(3)),y2=int(b.group(4)),
        scrollable='scrollable="true"' in s,
        clickable='clickable="true"' in s,
        text=(re.search(r'text="([^"]*)"',s).group(1) if re.search(r'text="([^"]*)"',s) else ''),
    ))
cols=[n for n in nodes if n['scrollable']]
print('scrollable_lists:', len(cols))
for c in cols:
    rows=[n for n in nodes if n['clickable'] and not n['scrollable'] and n['x1']>=c['x1'] and n['x2']<=c['x2']+4 and n['y1']>=c['y1']-4]
    partial=[r for r in rows if r['y2']>c['y2']+1]
    print('list x=%d-%d y=%d-%d rows=%d partial_at_bottom=%d' % (c['x1'],c['x2'],c['y1'],c['y2'],len(rows),len(partial)))
    for r in partial:
        print('   partial row text=%r bounds=%d,%d-%d,%d' % (r['text'],r['x1'],r['y1'],r['x2'],r['y2']))
ANALYSE
stage layout_analysed

# Bottom of the channels list: walk the highlight to the end.
for i in $(seq 1 16); do adb shell input keyevent 20; sleep 0.35; done
dump c0b
shot c0b
stage channels_bottom
# Bottom of the groups list.
adb shell input keyevent 21; sleep 1
for i in $(seq 1 12); do adb shell input keyevent 20; sleep 0.35; done
dump c0c
shot c0c
stage groups_bottom
adb shell input keyevent 4; sleep 2
if ! open_drawer; then stage no_drawer_after_layout; shot c0d; dump c0d; exit 0; fi
dump c0d
shot c0d
stage drawer_reopened

# 1. Left from the channels column onto Search.
adb shell input keyevent 21; sleep 1.5
dump c1
shot c1
focused c1
stage check1_left_onto_search

# 2. Left again: nothing should move.
adb shell input keyevent 21; sleep 1.5
dump c2
shot c2
focused c2
stage check2_left_again

# 3. Down through the four tabs and back up.
adb shell input keyevent 20; sleep 1; dump c3a; shot c3a; focused c3a
adb shell input keyevent 20; sleep 1; dump c3b; shot c3b; focused c3b
adb shell input keyevent 20; sleep 1; dump c3c; shot c3c; focused c3c
adb shell input keyevent 20; sleep 1; dump c3d; shot c3d; focused c3d
adb shell input keyevent 19; sleep 1; dump c3e; shot c3e; focused c3e
stage check3_down_up

# 4. Back up to Search and open it.
adb shell input keyevent 19; sleep 1
adb shell input keyevent 19; sleep 1
adb shell input keyevent 19; sleep 1
dump c4pre
shot c4pre
adb shell input keyevent 23; sleep 3
dump c4
shot c4
grep -o 'text="[^"]*"' c4.xml > after_search.txt 2>/dev/null || true
if hastext "Search" c4; then echo "check4_search_opened: yes" >> verdict.txt; stage check4_search_opened; else echo "check4_search_opened: no" >> verdict.txt; stage check4_search_not_opened; fi

# 5. OK on a tab opens it: back to the player, to the pill, down to Movies, OK.
back_to_player
if ! open_drawer; then stage no_drawer_for_tab; shot c5; dump c5; exit 0; fi
adb shell input keyevent 21; sleep 1
adb shell input keyevent 20; sleep 1
adb shell input keyevent 20; sleep 1
dump c5pre
shot c5pre
adb shell input keyevent 23; sleep 5
dump c5
shot c5
grep -o 'text="[^"]*"' c5.xml > after_tab.txt 2>/dev/null || true
if has "Movies" c5 && ! has "All Channels" c5; then echo "check5_tab_opened: Movies" >> verdict.txt; stage check5_tab_opened; else echo "check5_tab_opened: no" >> verdict.txt; stage check5_tab_not_opened; fi

# 6. Right from the pill to the groups column, then Right again to the channels column.
back_to_player
if ! open_drawer; then stage no_drawer_for_right; shot c6; dump c6; exit 0; fi
adb shell input keyevent 21; sleep 1
adb shell input keyevent 22; sleep 1.5
dump c6a
shot c6a
focused c6a
adb shell input keyevent 20; sleep 1
dump c6b
shot c6b
focused c6b
adb shell input keyevent 22; sleep 1.5
dump c6c
shot c6c
focused c6c
stage check6_right

# 7. Back closes the overlay.
adb shell input keyevent 4; sleep 2
dump c7
shot c7
if hasdesc "Movies" c7; then echo "check7_back_closed: no" >> verdict.txt; stage check7_back_did_not_close; else echo "check7_back_closed: yes" >> verdict.txt; stage check7_back_closed; fi

adb shell dumpsys window | grep -E "mCurrentFocus" > d_focus.txt
adb logcat -d | grep -A 15 "FATAL EXCEPTION" > d_crash.txt
stage done
exit 0
