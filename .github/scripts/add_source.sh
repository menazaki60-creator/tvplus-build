#!/bin/sh
# Adds a playlist on the emulator through the app's own dialog, the way a person would with a
# remote. The URL arrives in $PLAYLIST_URL from a repository secret: it is never written to a
# file, never echoed and never committed, and the device receives it as keystrokes.
# Rows are found by their on-screen text through a UI dump rather than by counting key presses,
# so a layout change moves the tap instead of breaking it.
set -u
URL="${PLAYLIST_URL:-}"
shot() { adb shell screencap -p "/sdcard/$1.png" >/dev/null 2>&1; adb pull "/sdcard/$1.png" "$1.png" >/dev/null 2>&1; }
key() { adb shell input keyevent "$1"; sleep "${2:-0.5}"; }
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml ui.xml >/dev/null 2>&1; }

# find_node <substring> [skip]: prints "x y" centre of the first node whose text contains it
find_node() {
  python3 - "$1" "${2:-}" <<'PY'
import re, sys, xml.etree.ElementTree as ET
want = sys.argv[1].lower()
skip = (sys.argv[2] if len(sys.argv) > 2 else "").lower()
try:
    root = ET.parse("ui.xml").getroot()
except Exception:
    sys.exit(0)
for node in root.iter("node"):
    text = (node.get("text") or "") + " " + (node.get("content-desc") or "")
    low = text.lower()
    if want in low and (not skip or skip not in low):
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            print((x1 + x2) // 2, (y1 + y2) // 2)
            sys.exit(0)
PY
}

tap_text() {
  coords=$(find_node "$1" "${2:-}")
  if [ -z "$coords" ]; then echo "not found on screen: $1"; return 1; fi
  adb shell input tap $coords
  return 0
}

if [ -z "$URL" ]; then
  echo "no playlist secret configured: recording the bundled free list only"
  exit 0
fi

# rail -> Settings (the rail is the leftmost column; Settings is its last row)
key 20 0.5; key 20 0.5; key 20 0.5; key 20 0.5; key 20 0.5
key 23 2.0; shot s10_settings
# Settings -> Playlists
tap_text "Playlists" || exit 1
sleep 2; shot s11_playlists
# Playlists -> the add-M3U row
tap_text "M3U" "xtream" || exit 1
sleep 2; shot s12_dialog
# the dialog's fields, found by their labels
tap_text "Name" || tap_text "URL"
sleep 0.5
adb shell input text 'Trial' >/dev/null 2>&1
sleep 0.5; shot s13_name
tap_text "http" || tap_text "URL"
sleep 0.5
adb shell "input text '$URL'" >/dev/null 2>&1
sleep 1; shot s14_typed
tap_text "Add" || tap_text "Save"
sleep 25; shot s15_added
echo "source submitted through the dialog"
