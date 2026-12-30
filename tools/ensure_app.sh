#!/usr/bin/env bash
# Put the app in front, and leave it on a screen that accepts keys.
#
# A BACK pressed on the app's own home screen exits to the launcher, and from then on every
# key and every screenshot lands on the launcher. This launches the app when it is not the
# focused window, waits for the opening animation to hand over, and presses ENTER then BACK to
# dismiss the intro card, which otherwise eats the first keys.
set -u
focus="$(adb shell dumpsys window 2>/dev/null | grep -E 'mCurrentFocus' | tail -1)"
if echo "$focus" | grep -q "com.tvplus.player"; then
  exit 0
fi
echo "ensure_app: relaunching, focus was: $focus" >> focus.txt
adb shell am force-stop com.tvplus.player
sleep 1
adb shell am start -n com.tvplus.player/com.example.MainActivity
sleep 9
adb shell input keyevent 23
sleep 4
adb shell input keyevent 4
sleep 3
