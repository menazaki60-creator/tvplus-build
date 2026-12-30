#!/usr/bin/env bash
# Drive the guide leg from a known-good screen.
#
# Run 31 proved why this has to be its own script: a BACK on the app's home screen exits to the
# launcher, a stray ENTER on the launcher opens whatever icon has focus, Photos then drags in the
# Google sign-in flow, and every still after that lands on GMS (focus.txt and logcat in that run's
# evidence show Photos at 10:20:20 and MinuteMaid at 10:20:52). So this leg never presses BACK to
# recover, and it proves the app is in front before it sends a key.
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

card_up() {
  dump_ui || return 1
  grep -q "Get Started" /tmp/ui.xml
}

launch() {
  adb shell am force-stop com.tvplus.player >/dev/null 2>&1
  sleep 1
  adb shell am start -n com.tvplus.player/com.example.MainActivity >/dev/null 2>&1
  sleep 10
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

# 2. The intro card ignores DOWN and only ENTER walks it. Five ENTERs, then one BACK and one more
#    ENTER, then stop: a screen that ignores keys is a blocker, not something to keep hammering.
for i in 1 2 3 4 5; do
  if ! card_up; then
    echo "guide_leg: no intro card (check $i)" >> focus.txt
    break
  fi
  adb shell input keyevent 23
  sleep 2
  echo "guide_leg: intro ENTER $i" >> focus.txt
done
if card_up; then
  adb shell input keyevent 4
  sleep 2
  adb shell input keyevent 23
  sleep 3
  if card_up || ! app_front; then
    echo "guide_leg: intro card would not clear, focus: $(focus)" >> focus.txt
    exit 3
  fi
fi

# 3. Relaunch once so the guide leg starts where a launch starts: Live TV with the rail focused,
#    one DOWN from Guide. The card has just been walked, so this launch skips it.
launch
if ! app_front; then
  echo "guide_leg: relaunch lost the front: $(focus)" >> focus.txt
  exit 4
fi
sleep 2
if card_up; then
  echo "guide_leg: the card came back on the relaunch" >> focus.txt
  exit 3
fi

# 4. Open the Guide and walk to the first covered channel: 24 Hour Free Movies, playlist
#    position 123, so 125 DOWNs from the top puts a covered row on screen.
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
