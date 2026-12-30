#!/usr/bin/env bash
# Drive the guide leg from a known-good screen.
#
# History, because each of these cost a run:
# - Run 31: a BACK on the app's home screen exits to the launcher, a stray ENTER there opens
#   whatever icon has focus, Photos drags in the Google sign-in flow, and every later still lands
#   on GMS. So this leg never presses BACK to recover.
# - Run 32: the intro card is up on every cold launch, so a relaunch alone is not a known screen.
# - Run 33: the sweep's earlier sections leave the bundled playlist toggled OFF ("0 active
#   playlist(s)"), and blind d-pad navigation from the cleared card lands on Settings and opens
#   Manage Playlists instead of the Guide. So this leg wipes the app to its first-launch state and
#   taps the rail's own Guide label rather than guessing where focus sits.
#
# Exit codes: 0 walked the guide, 3 the intro card would not clear, 4 the app never came to front.
set -u

focus() { adb shell dumpsys window 2>/dev/null | grep -E 'mCurrentFocus' | tail -1; }
app_front() { focus | grep -q "com.tvplus.player"; }

dump_ui() {
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb shell cat /sdcard/ui.xml 2>/dev/null > /tmp/ui.xml
  grep -q "com.tvplus.player" /tmp/ui.xml
}

launch() {
  adb shell am start -n com.tvplus.player/com.example.MainActivity >/dev/null 2>&1
  sleep 12
}

# Tap the centre of a node's bounds. On this Compose TV UI a tap moves focus; the caller then
# presses ENTER to activate.
tap_text() {
  local want="$1" b
  dump_ui || return 1
  b=$(tr '>' '\n' < /tmp/ui.xml | grep -o "text=\"$want\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" | head -1 | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/')
  if [ -z "$b" ]; then
    b=$(tr '>' '\n' < /tmp/ui.xml | grep -o "content-desc=\"$want\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" | head -1 | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/')
  fi
  [ -n "$b" ] || return 1
  set -- $b
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
  echo "guide_leg: tapped '$want' at $(( ($1 + $3) / 2 )),$(( ($2 + $4) / 2 ))" >> focus.txt
  return 0
}

# The card ignores DOWN and only ENTER walks it: five ENTERs, then one BACK and one more ENTER,
# then stop. A screen that ignores keys is a blocker, not something to keep hammering.
clear_card() {
  local i
  for i in 1 2 3 4 5; do
    if ! dump_ui; then sleep 2; continue; fi
    if ! grep -q "Get Started" /tmp/ui.xml; then
      echo "guide_leg: no intro card (check $i)" >> focus.txt
      return 0
    fi
    adb shell input keyevent 23
    sleep 2
    echo "guide_leg: intro ENTER $i" >> focus.txt
  done
  if dump_ui && grep -q "Get Started" /tmp/ui.xml; then
    echo "guide_leg: five ENTERs did not clear it, one BACK and one ENTER" >> focus.txt
    adb shell input keyevent 4
    sleep 2
    adb shell input keyevent 23
    sleep 3
    if dump_ui && grep -q "Get Started" /tmp/ui.xml; then
      echo "guide_leg: intro card would not clear, focus: $(focus)" >> focus.txt
      return 3
    fi
  fi
  return 0
}

# 1. First-launch state: the earlier sections leave the bundled playlist switched off, and a
#    disabled playlist means an empty guide that has nothing to do with the app's EPG code.
adb shell pm clear com.tvplus.player >/dev/null 2>&1
sleep 2
launch
if ! app_front; then
  echo "guide_leg: app not in front after the wipe, relaunching" >> focus.txt
  adb shell am force-stop com.tvplus.player >/dev/null 2>&1
  sleep 1
  launch
fi
if ! app_front; then
  echo "guide_leg: app never came to the front: $(focus)" >> focus.txt
  exit 4
fi

# 2. Walk the card, then relaunch and walk it again if it returns.
clear_card || exit 3
adb shell am force-stop com.tvplus.player >/dev/null 2>&1
sleep 1
launch
if ! app_front; then
  echo "guide_leg: relaunch lost the front: $(focus)" >> focus.txt
  exit 4
fi
sleep 2
clear_card || exit 3

# 3. Open the Guide by tapping the rail's own Guide label, not by guessing at focus.
opened=0
for attempt in 1 2 3; do
  if tap_text "Guide"; then
    sleep 2
    adb shell input keyevent 23
    sleep 8
    opened=1
    break
  fi
  echo "guide_leg: no Guide label in the dump (attempt $attempt)" >> focus.txt
  adb shell input keyevent 21
  sleep 1
done
echo "guide_leg: opened=$opened" >> focus.txt

bash tools/shot.sh sweep_11_guide_open.png
adb shell dumpsys window | grep -E "mCurrentFocus" >> focus.txt || true
{ echo "=== guide screen text after opening ==="; tr '>' '\n' < /tmp/ui.xml | grep -o 'text="[^"]*"' | sed 's/text="//; s/"$//' | grep -v '^$' | head -60; } > epg_rows.txt
cat epg_rows.txt || true
sleep 45
bash tools/shot.sh sweep_12_guide_epg.png
for i in $(seq 125); do adb shell input keyevent 20; sleep 0.08; done
sleep 3
bash tools/shot.sh sweep_15_guide_covered_row.png
{ echo "=== guide text after 125 DOWNs ==="; dump_ui >/dev/null 2>&1; tr '>' '\n' < /tmp/ui.xml | grep -o 'text="[^"]*"' | sed 's/text="//; s/"$//' | grep -v '^$' | head -80; } >> epg_rows.txt
adb logcat -d | grep -E "guide page start|epg title|epg hit" | tail -20 >> epg_rows.txt || true
cat epg_rows.txt || true
sleep 55
bash tools/shot.sh sweep_13_guide_epg_late.png
sleep 60
bash tools/shot.sh sweep_14_guide_epg_final.png
adb shell dumpsys meminfo com.tvplus.player > meminfo_guide.txt || true
adb shell dumpsys window | grep -E "mCurrentFocus" >> focus.txt || true
adb logcat -d | grep -E "epg url=|epg coverage|epg fail|guide page start" > epg.txt || true
cat epg.txt || true
exit 0
