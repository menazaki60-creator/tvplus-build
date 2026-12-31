#!/usr/bin/env bash
# One question, on a real emulator: when a channel's stream is dead, does the player stay on that
# channel and show "not available", or does it hop to the next channel?
#
# The dead stream is made by cutting the emulator's network after the playlist has loaded: the
# guide is cached, so the app can still list channels, and every stream it opens then fails.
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
texts() { grep -o 'text="[^"]*"' "$1.xml" 2>/dev/null | sed 's/text="//; s/"$//' | grep -v '^$'; }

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
shot d0
stage list_loaded

# A channel row on the right of the guide, found by name and tapped. The d-pad walk to it drifted
# in earlier runs, and a tap on the row is the same press the remote makes.
uifind() {
  frag="$1"; dump="$2"
  b=$(grep -o "text=\"[^\"]*$frag[^\"]*\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$dump" 2>/dev/null | head -1 | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]')
  [ -z "$b" ] && { echo ""; return 0; }
  echo "$b" | sed 's/\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]/\1 \2 \3 \4/' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}'
}
target=$(uifind "Al Ittihad" ui0.xml)
echo "channel row at: $target" > verdict.txt
if [ -z "$target" ]; then stage no_channel_row; exit 0; fi
stage focused

# Cut the network: the playlist is already cached, so the list still works and the streams do not.
adb shell cmd connectivity airplane-mode enable > /dev/null 2>&1
adb shell svc wifi disable > /dev/null 2>&1
adb shell svc data disable > /dev/null 2>&1
sleep 4
stage network_off

# Tap the channel row: this is the moment a dead stream is opened.
adb shell input tap $target
sleep 3
dump ui1
# A tap that only selected the row leaves the guide on screen; the remote's OK then opens it.
if grep -q 'text="Al Mayadeen TV"' ui1.xml; then
  echo "tap did not open, pressing OK" >> verdict.txt
  adb shell input keyevent 23
  sleep 2
  dump ui1b
fi
sleep 14
dump ui2
shot d2
stage tuned

# Fourteen seconds is long enough for the player to fail and for a hop to have happened.
if has "not available" ui2; then echo "card: yes" >> verdict.txt; else echo "card: no" >> verdict.txt; fi

# Then wait again: a hopping player would be on a different channel by now, with no card.
sleep 18
dump ui3
shot d3
if has "not available" ui3; then echo "card_after_32s: yes" >> verdict.txt; else echo "card_after_32s: no" >> verdict.txt; fi
texts ui3 | head -12 >> verdict.txt
stage waited

# The channel name in the card is the one it stayed on; the banner name is what it is playing.
adb shell dumpsys window | grep -E "mCurrentFocus" > d_focus.txt
adb logcat -d | grep -A 15 "FATAL EXCEPTION" > d_crash.txt
adb logcat -d | grep -i -E "hop|dead|stream error|Player error" | tail -20 > d_log.txt 2>&1
stage done
exit 0
