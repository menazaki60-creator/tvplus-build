#!/usr/bin/env bash
# Update-install check, run inside the emulator action.
#
# Everything that can go wrong here is my script, not the app, so it is a file in the repo that can
# be syntax-checked and read, and it writes a stage marker after every step: stage.txt names the
# last thing that happened, so a failure names itself without a token to read the runner's log.
set -x
set +e

STAGE_FILE="${GITHUB_WORKSPACE:-.}/stage.txt"
stage() { echo "$1" >> "$STAGE_FILE"; }
stage start

# Centre of the first node whose text or content-desc matches, from a uiautomator dump.
uicenter() {
  label="$1"; dump="$2"
  b=""
  b=$(grep -o "text=\"$label\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$dump" 2>/dev/null | head -1 | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]')
  if [ -z "$b" ]; then
    b=$(grep -o "content-desc=\"$label\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$dump" 2>/dev/null | head -1 | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]')
  fi
  if [ -z "$b" ]; then
    echo ""
    return 0
  fi
  echo "$b" | sed 's/\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]/\1 \2 \3 \4/' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'
  return 0
}

open_settings() {
  # LEFT into the rail, then press the Settings item by name: the d-pad walk to the bottom escapes
  # into the channel list on builds without the rail clamp.
  adb shell input keyevent 21; sleep 1.5
  adb shell uiautomator dump /sdcard/rail.xml > /dev/null 2>&1
  adb pull /sdcard/rail.xml rail.xml > /dev/null 2>&1
  xy=$(uicenter "Settings" rail.xml)
  echo "rail settings at: $xy"
  if [ -n "$xy" ]; then adb shell input tap $xy; fi
  sleep 5
  adb shell input keyevent 22; sleep 1.5
}

press_update_row() {
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  adb pull /sdcard/ui.xml ui.xml > /dev/null 2>&1
  xy=$(uicenter "Check for Updates" ui.xml)
  if [ -z "$xy" ]; then
    # Settings lists a "Updates" row; the check itself is on the page behind it. Without this
    # step the tap never happened and the run still went green, which is worse than a failure.
    xy=$(uicenter "Updates" ui.xml)
    echo "updates row at: $xy"
    if [ -n "$xy" ]; then adb shell input tap $xy; fi
    sleep 5
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
    adb pull /sdcard/ui.xml ui.xml > /dev/null 2>&1
    xy=$(uicenter "Check for Updates" ui.xml)
  fi
  echo "update row at: $xy"
  if [ -n "$xy" ]; then adb shell input tap $xy; fi
  sleep 6
}

press_install() {
  adb shell uiautomator dump /sdcard/ui_install.xml > /dev/null 2>&1
  adb pull /sdcard/ui_install.xml ui_install.xml > /dev/null 2>&1
  xy=$(uicenter "Install update" ui_install.xml)
  echo "install button at: $xy"
  if [ -n "$xy" ]; then adb shell input tap $xy; fi
  sleep 6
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
adb shell appops get com.tvplus.player REQUEST_INSTALL_PACKAGES > u_perm_before.txt 2>&1
cat u_perm_before.txt
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 50
adb shell screencap -p /sdcard/u0.png; adb pull /sdcard/u0.png u0.png > /dev/null 2>&1
stage list_loaded

open_settings
adb shell screencap -p /sdcard/u1.png; adb pull /sdcard/u1.png u1.png > /dev/null 2>&1
stage settings_open

press_update_row
adb shell screencap -p /sdcard/u2.png; adb pull /sdcard/u2.png u2.png > /dev/null 2>&1
stage checked

press_install
adb shell screencap -p /sdcard/u3.png; adb pull /sdcard/u3.png u3.png > /dev/null 2>&1
adb shell dumpsys window | grep -E "mCurrentFocus" > u_focus3.txt 2>&1
cat u_focus3.txt
adb shell uiautomator dump /sdcard/ui3.xml > /dev/null 2>&1
adb pull /sdcard/ui3.xml ui3.xml > /dev/null 2>&1
stage pressed_install_before_grant

# Grant it the way the system screen would, then press again.
adb shell appops set com.tvplus.player REQUEST_INSTALL_PACKAGES allow
adb shell appops get com.tvplus.player REQUEST_INSTALL_PACKAGES > u_perm_after.txt 2>&1
cat u_perm_after.txt
stage granted

adb shell am force-stop com.tvplus.player
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 15
open_settings
press_update_row
adb shell screencap -p /sdcard/u4.png; adb pull /sdcard/u4.png u4.png > /dev/null 2>&1
press_install
sleep 25
adb shell screencap -p /sdcard/u5.png; adb pull /sdcard/u5.png u5.png > /dev/null 2>&1
adb shell dumpsys window | grep -E "mCurrentFocus" > u_focus4.txt 2>&1
cat u_focus4.txt
adb shell uiautomator dump /sdcard/ui5.xml > /dev/null 2>&1
adb pull /sdcard/ui5.xml ui5.xml > /dev/null 2>&1
stage pressed_install_after_grant

adb logcat -d | grep -A 15 "FATAL EXCEPTION" > u_crash.txt 2>&1
cat u_crash.txt
adb shell ls -l /data/data/com.tvplus.player/cache/updates > u_files.txt 2>&1
cat u_files.txt
stage done
exit 0
