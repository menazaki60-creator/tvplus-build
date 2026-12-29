#!/bin/sh
# Adds a playlist on the emulator through the app's own dialog, by tapping the rows where they
# actually sit on a 1920x1080 TV canvas. The URL arrives in $PLAYLIST_URL from a repository
# secret: it is never written to a file, never echoed, never committed. Every step takes a
# screenshot so the run can be read afterwards instead of guessed at.
set -u
URL="${PLAYLIST_URL:-}"
shot() { adb shell screencap -p "/sdcard/$1.png" >/dev/null 2>&1; adb pull "/sdcard/$1.png" "$1.png" >/dev/null 2>&1; }
# A tap on this TV UI only moves focus the first time; the second tap on the same row
# activates it. Tapping twice is what a person does with a mouse and it is what works here.
tap() { adb shell input tap "$1" "$2"; sleep 0.7; adb shell input tap "$1" "$2"; sleep "${3:-1.8}"; }
key() { adb shell input keyevent "$1"; sleep "${2:-0.6}"; }

if [ -z "$URL" ]; then
  echo "no playlist secret configured: recording the bundled free list only"
  exit 0
fi

shot p00_start
tap 235 1030 2.5          # rail: Settings (last row, left column)
shot p01_settings
tap 1209 427 2.5          # Settings: Playlists (first row of the card)
shot p02_playlists
tap 1209 427 2.5          # Playlists page: first row (Add M3U)
shot p03_add
adb shell input text 'Trial' >/dev/null 2>&1
sleep 1; shot p04_name
key 61 0.8                # tab to the next field
adb shell "input text '$URL'" >/dev/null 2>&1
sleep 1.5; shot p05_typed
key 61 0.8
adb shell input keyevent 66 >/dev/null 2>&1
sleep 2; shot p06_confirm
echo "dialog driven; see the p0*.png screenshots"
