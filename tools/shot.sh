#!/usr/bin/env bash
# Take a screenshot, but only while the app is the focused window.
#
# A still of the wrong window is worse than no still: it looks like evidence. If the app is not
# in front, the file is written with "SKIPPED: wrong window" in it instead of a picture, so the
# evidence set says so plainly rather than showing a sign-in page labelled as the app.
set -u
name="$1"
focus="$(adb shell dumpsys window 2>/dev/null | grep -E 'mCurrentFocus' | tail -1)"
if echo "$focus" | grep -q "com.tvplus.player"; then
  adb shell screencap -p "/sdcard/$name" && adb pull "/sdcard/$name" "$name" || echo "SKIPPED: screencap failed" > "$name"
else
  echo "SKIPPED: wrong window - $focus" > "$name"
fi
