#!/usr/bin/env bash
# The last three acceptance checks, on a clean launch each time so no earlier state can leak in:
#   5 OK on a tab opens that tab
#   6 Right from the pill returns to the groups column, and Right again to the channels column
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
focused() {
  python3 - "$1.xml" <<'PY' >> focus.txt 2>/dev/null
import re,sys
t=open(sys.argv[1]).read()
out=[]
for m in re.finditer(r'<node[^>]*focused="true"[^>]*>',t):
    s=m.group(0)
    b=re.search(r'bounds="([^"]*)"',s); d=re.search(r'content-desc="([^"]*)"',s); x=re.search(r'text="([^"]*)"',s)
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
adb shell am force-stop com.tvplus.player
sleep 2
adb logcat -c
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 50
stage list_loaded

# 5. OK on the Movies row of the pill.
fresh
if ! open_drawer; then stage no_drawer_check5; shot d5; dump d5; exit 0; fi
adb shell input keyevent 21; sleep 1
adb shell input keyevent 20; sleep 1
adb shell input keyevent 20; sleep 1
dump d5pre
shot d5pre
adb shell input keyevent 23
sleep 6
dump d5
shot d5
grep -o 'text="[^"]*"' d5.xml > after_tab.txt 2>/dev/null || true
if has "Movies" d5 && ! has "All Channels" d5; then echo "check5_tab_opened: Movies" >> verdict.txt; stage check5_tab_opened; else echo "check5_tab_opened: no" >> verdict.txt; stage check5_tab_not_opened; fi

# 6. Right from the pill to the groups column, then Right again to the channels column.
fresh
if ! open_drawer; then stage no_drawer_check6; shot d6; dump d6; exit 0; fi
adb shell input keyevent 21; sleep 1
adb shell input keyevent 22; sleep 1.5
dump d6a
shot d6a
focused d6a
adb shell input keyevent 20; sleep 1
dump d6b
shot d6b
focused d6b
adb shell input keyevent 22; sleep 1.5
dump d6c
shot d6c
focused d6c
stage check6_right

# 7. Back closes the overlay.
adb shell input keyevent 4
sleep 2
dump d7
shot d7
if hasdesc "Movies" d7; then echo "check7_back_closed: no" >> verdict.txt; stage check7_back_did_not_close; else echo "check7_back_closed: yes" >> verdict.txt; stage check7_back_closed; fi
adb shell dumpsys window | grep -E "mCurrentFocus" > d_focus.txt
adb logcat -d | grep -A 15 "FATAL EXCEPTION" > d_crash.txt
stage done
exit 0
