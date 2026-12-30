#!/usr/bin/env sh
# Entry point for the scheduled or manual GitHub Actions run. It only builds and self-verifies local output.
set -eu
cd "$(dirname "$0")/.."
python3 tools/build_epg.py
