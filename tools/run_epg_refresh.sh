#!/usr/bin/env sh
# Entry point for a future scheduled job. It only builds and self-verifies local output.
# The current assignment does not authorize commit, upload, or schedule activation.
set -eu
cd "$(dirname "$0")/.."
python3 tools/build_epg.py
