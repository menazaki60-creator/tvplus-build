#!/usr/bin/env bash
# Drive the guide leg from a known-good screen.
#
# Run 31 proved why this is its own script: a BACK on the app's home screen exits to the launcher,
# a stray ENTER on the launcher opens whatever icon has focus, Photos then drags in the Google
# sign-in flow, and every later still lands on GMS. Run 32 proved the intro card is up on every
# cold launch, so a relaunch alone does not give a known screen.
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
  adb shell am force-stop com.tvplus.player >/dev/null 2>&1
  sleep 1
  adb shell am start -n com.tvplus.player/com.example.MainActivity >/dev/null 2>&1
  sleep 10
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

# 1. Get the app in front. Clear whatever stole the screen first: the launcher cannot be
#    force-stopped, so go home, then kill the apps that pull the Google sign-in flow.
for attempt in 1 2 3; do
  if app_front; then break; fi
  f="$(focus)"
  echo "guide_leg: not focused (attempt $attempt): $f" >> focus.txt
  for pkg in com.google.android.apps.photos com.google.android.dialer com.android.vending com.google.android.gms com.google.android.gsf; do
    echo "$f" | grep -q "$pkg" && adb shell am force-stop "$pkg" >/dev/null 2>&1
  done
  adb shell input keyevent 3
  sleep 2
  launch
done
if ! app_front; then
  echo "guide_leg: app never came to the front: $(focus)" >> focus.txt
  exit 4
fi

# 2. Clear the card, then relaunch for a launch-shaped screen and clear it again if it returns.
clear_card || exit 3
launch
if ! app_front; then
  echo "guide_leg: relaunch lost the front: $(focus)" >> focus.txt
  exit 4
fi
sleep 2
clear_card || exit 3

# 3. A launch lands on Live TV with the rail focused. Rather than trust where the card walk left
#    focus, go left into the rail and up to its top: Live TV is first and Guide is one DOWN.
for i in 1 2 3 4 5 6; do adb shell input keyevent 21; sleep 0.4; done
for i in 1 2 3 4 5 6; do adb shell input keyevent 19; sleep 0.4; done
adb shell input keyevent 20
sleep 1
adb shell input keyevent 23
sleep 8
bash tools/shot.sh sweep_11_guide_open.png
adb shell dumpsys window | grep -E "mCurrentFocus" >> focus.txt || true
sleep 45
bash tools/shot.sh sweep_12_guide_epg.png
for i in $(seq 125); do adb shell input keyevent 20; sleep 0.08; done
sleep 3
bash tools/shot.sh sweep_15_guide_covered_row.png
adb logcat -d | grep -E "guide page start|epg title|epg hit" | tail -20 > epg_rows.txt || true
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
