#!/bin/sh
# Adds a playlist to the app on the emulator through the app's own Add M3U dialog, the same way a
# person would with a remote. The URL arrives in $PLAYLIST_URL from a repository secret; it is
# never written to a file, never echoed and never committed. The device receives it as keystrokes.
set -u
URL="${PLAYLIST_URL:-}"
shot() { adb shell screencap -p "/sdcard/$1.png" >/dev/null 2>&1; adb pull "/sdcard/$1.png" "$1.png" >/dev/null 2>&1; }
key() { adb shell input keyevent "$1"; sleep "${2:-0.4}"; }

if [ -z "$URL" ]; then
  echo "no playlist secret configured: recording the bundled free list only"
  exit 0
fi

# rail: Guide -> ... -> Settings, then open Settings
key 20 0.4; key 20 0.4; key 20 0.4; key 20 0.4; key 20 0.4
key 23 2.0; shot s10_settings
# first Settings row is Playlists
key 23 2.0; shot s11_playlists
# walk down to the Add M3U row
key 20 0.4; key 20 0.4; key 20 0.4; shot s12_addrow
key 23 2.0; shot s13_dialog
# name first, then the URL field
adb shell input text 'Trial' >/dev/null 2>&1
key 20 0.6; shot s13b_focus
adb shell "input text '$URL'" >/dev/null 2>&1
sleep 1; shot s14_typed
# confirm the dialog
key 61 0.6; key 23 25.0; shot s15_added
echo "source submitted through the dialog"
