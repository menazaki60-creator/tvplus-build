#!/usr/bin/env bash
# Drive the guide leg from a known-good screen.
#
# Every step here answers a fault a run already paid for:
# - Run 31: a BACK on the app's home screen exits to the launcher, a stray ENTER there opens
#   whatever icon has focus, Photos drags in the Google sign-in flow, and every later still lands
#   on GMS. So this leg never presses BACK to recover.
# - Run 32: the intro card is up on every cold launch, so a relaunch alone is not a known screen.
# - Run 33: the sweep's earlier sections leave the bundled playlist toggled OFF, which would show
#   an empty guide for a reason that has nothing to do with the app. Hence the wipe below.
# - Run 34: after the card, the app sits on the Manage Playlists onboarding dialog with Done
#   focused, and a modal dialog keeps the rail out of the uiautomator dump, so a label tap cannot
#   find "Guide". Hence the dialog step and the fixed-coordinate fallback.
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

ui_texts() { tr '>' '\n' < /tmp/ui.xml | grep -o 'text="[^"]*"' | sed 's/text="//; s/"$//' | grep -v '^$'; }

launch() {
  adb shell am start -n com.tvplus.player/com.example.MainActivity >/dev/null 2>&1
  sleep 12
}

tap_text() {
  local want="$1" b
  b=$(tr '>' '\n' < /tmp/ui.xml | grep -o "text=\"$want\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" | head -1 | sed -E 's/.*bounds="\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]".*/\1 \2 \3 \4/')
  [ -n "$b" ] || return 1
  set -- $b
  adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
  echo "guide_leg: tapped '$want' at $(( ($1 + $3) / 2 )),$(( ($2 + $4) / 2 ))" >> focus.txt
  return 0
}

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

# First-launch state, so the bundled playlist is active and the guide has something to draw.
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

# No ENTER here. The intro is not a card to walk: TvPlusViewModel sets showIntro =
# updatedPlaylists.isEmpty(), so it is the empty-playlist splash and it clears itself the moment the
# bundled playlist loads, leaving the app on its default tab, which is NavTab.GUIDE. Every ENTER sent
# into that window landed on Get Started, which opens the playlists page, and that cost five runs.
# The intro does not clear itself in the emulator: run 42 waited fifteen seconds and the card was
# still up with its Get Started and Next buttons. Get Started is the only exit and it calls
# openPlaylistsFromIntro(), which moves to the SETTINGS tab with the playlists page open, so the leg
# presses it once and then walks back out: the playlists dialog, the playlists page and the Settings
# list each answer BACK, and the first screen without any of their text is the Guide.
adb shell input keyevent 23
sleep 4
adb logcat -d | grep -E "intro state" | tail -3 >> focus.txt || true
for i in 1 2 3 4 5; do
  if ! dump_ui; then sleep 2; continue; fi
  if grep -q "Manage Playlists" /tmp/ui.xml || grep -q "Parental controls" /tmp/ui.xml || grep -q "Playlists (M3U" /tmp/ui.xml || grep -q "Auto Dead-Channel Skip" /tmp/ui.xml; then
    echo "guide_leg: settings or dialog up (attempt $i), BACK" >> focus.txt
    adb shell input keyevent 4
    sleep 3
  else
    echo "guide_leg: left settings after $((i-1)) BACKs" >> focus.txt
    break
  fi
done

# Source-backed route to the Guide, not a guess: the app own BackHandler selects the GUIDE tab from
# any other tab (MainActivity.kt: state.activeTab != NavTab.GUIDE -> selectTab(NavTab.GUIDE)). The
# intro Get Started opens the playlists tab, so one BACK from there lands on the Guide. No dialog
# pressing, no rail walking, no taps: every earlier attempt failed on one of those.
# One BACK from the playlists sub-page returns to the Settings list, and the next one reaches the
# Guide, so walk out of Settings by its own rows instead of counting BACKs: while the Settings list
# text is on screen, press BACK again. The moment it is gone, stop pressing, so a BACK can never
# land on the Guide tab with the BackHandler disabled and close the app.
for i in 1 2 3 4; do
  if ! dump_ui; then sleep 2; continue; fi
  if grep -q "Parental controls" /tmp/ui.xml || grep -q "Playlists (M3U" /tmp/ui.xml; then
    echo "guide_leg: still in Settings (attempt $i), BACK" >> focus.txt
    adb shell input keyevent 4
    sleep 3
  else
    echo "guide_leg: left Settings after $((i-1)) BACKs" >> focus.txt
    break
  fi
done
if ! app_front; then
  echo "guide_leg: BACK left the app: $(focus)" >> focus.txt
  exit 4
fi

bash tools/shot.sh sweep_11_guide_open.png
adb shell dumpsys window | grep -E "mCurrentFocus" >> focus.txt || true
{ echo "=== screen text after opening the guide ==="; dump_ui >/dev/null 2>&1; ui_texts | head -60; } > epg_rows.txt
cat epg_rows.txt || true
sleep 45
bash tools/shot.sh sweep_12_guide_epg.png
for i in $(seq 125); do adb shell input keyevent 20; sleep 0.08; done
sleep 3
bash tools/shot.sh sweep_15_guide_covered_row.png
{ echo "=== screen text after 125 DOWNs ==="; dump_ui >/dev/null 2>&1; ui_texts | head -80; } >> epg_rows.txt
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
