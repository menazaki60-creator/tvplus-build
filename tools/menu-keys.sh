#!/usr/bin/env bash
# Which key does what inside the fullscreen channel overlay. One key per step, with the dump and a
# frame after each, and the focused node's bounds written out so the movement is unambiguous.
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
stage list_loaded
target=$(uicenter "Al Ittihad" ui0.xml)
echo "channel row at: $target" > verdict.txt
[ -z "$target" ] && { stage no_channel_row; exit 0; }
adb shell input tap $target
sleep 8
dump ui1
stage player_open

# Open the overlay and record the starting focus.
adb shell input keyevent 23
sleep 3
dump k0
shot k0
focused k0
stage drawer_open
hasdesc "Movies" k0 && echo "pill_present: yes" >> verdict.txt || echo "pill_present: no" >> verdict.txt

for step in 21 21 22 20 19 23; do
  adb shell input keyevent $step
  sleep 2
  dump "k_$step"
  shot "k_$step"
  focused "k_$step"
  echo "key $step done" >> verdict.txt
done
stage keys_done
adb shell dumpsys window | grep -E "mCurrentFocus" > d_focus.txt
adb logcat -d | grep -A 15 "FATAL EXCEPTION" > d_crash.txt
stage done
exit 0
