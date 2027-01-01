#!/usr/bin/env bash
# Does Software video decode actually change the decoder? Set it, then play a channel and look at
# what the player does: the frame, the banner, and the log for decoder lines.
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
adb shell logcat -c
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 50
stage list_loaded
# Settings card -> Playback -> Video decode: Auto -> Hardware -> Software
adb shell input keyevent 21; sleep 1.5
dump probe
xy=$(uicenter "Settings" probe.xml); [ -n "$xy" ] && adb shell input tap $xy; sleep 4
dump card
xy=$(uicenter "Playback" card.xml); [ -n "$xy" ] && adb shell input tap $xy; sleep 4
dump p1
xy=$(uicenter "Video decode" p1.xml); [ -n "$xy" ] && adb shell input tap $xy; sleep 3
dump p2
xy=$(uicenter "Video decode" p2.xml); [ -n "$xy" ] && adb shell input tap $xy; sleep 3
dump p3; shot p3
grep -o 'text="[^"]*"' p3.xml | grep -iE "Software|Hardware|Auto" >> verdict.txt
stage decode_set
# Close the card and play a channel.
adb shell input keyevent 4; sleep 2
adb shell input keyevent 4; sleep 2
dump guide
xy=$(uicenter "Al Ittihad" guide.xml); [ -n "$xy" ] && adb shell input tap $xy
sleep 12
dump play1; shot play1
stage playing
adb shell dumpsys media.metrics > media_metrics.txt 2>/dev/null
adb shell logcat -d | grep -iE "MediaCodec|codec|decoder|ExoPlayer" | tail -40 > codec_log.txt
stage logged
exit 0
