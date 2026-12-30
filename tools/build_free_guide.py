#!/usr/bin/env python3
"""Build the compact guide that ships beside the bundled playlist.

The free playlist is ours, so the guide for its channels is ours to precompute. The provider's
guide is 39MB of XML covering a whole country, and walking it on a TV box takes 75 seconds. This
writes a line-based file instead: one programme per line, only the channels that exist in
docs/free.m3u, only a short window ahead, gzipped. Parsing it is a split per line, not an XML walk.

Format (tab separated, gzip):
    <channel id>\t<start epoch ms>\t<stop epoch ms>\t<channel display name>\t<title>\t<description>

The display name is carried because the app indexes a programme by its channel id and by the
channel's display name, exactly as it does for the provider's XML, so a playlist whose tvg-ids do
not line up still matches on the name.

Usage: python3 tools/build_free_guide.py [--guide URL] [--playlist PATH] [--out PATH]
"""
import argparse
import datetime as dt
import hashlib
import json
import gzip
import io
import os
import shutil
import sys
import time
import urllib.request
import xml.etree.ElementTree as ET

DEFAULT_GUIDE = "https://epg.kanya.io/us/guide.xml.gz"
DEFAULT_PLAYLIST = "docs/free.m3u"
DEFAULT_OUT = "docs/free-guide.tsv.gz"
DEFAULT_INDEX = "docs/free-guide.idx.gz"
# The provider's document is six days long. Keeping all of it costs almost nothing over keeping
# three days (the file is gzipped and the rows are short), and it keeps every channel that has
# any data covered, so the coverage line does not shrink. Only the past is trimmed.
HOURS_BACK = 2
HOURS_AHEAD = 24 * 7


def playlist_ids(path):
    ids = set()
    with open(path, encoding="utf-8", errors="replace") as handle:
        for line in handle:
            if not line.startswith("#EXTINF"):
                continue
            marker = 'tvg-id="'
            at = line.find(marker)
            if at < 0:
                continue
            end = line.find('"', at + len(marker))
            if end < 0:
                continue
            value = line[at + len(marker):end].strip().lower()
            if value:
                ids.add(value)
    return ids


def parse_xmltv_time(text):
    """XMLTV timestamps look like 20261230123000 +0200."""
    text = (text or "").strip()
    if len(text) < 14:
        return None
    try:
        stamp = dt.datetime.strptime(text[:14], "%Y%m%d%H%M%S")
    except ValueError:
        return None
    offset = text[14:].strip()
    if offset and (offset[0] in "+-") and len(offset) >= 5:
        sign = 1 if offset[0] == "+" else -1
        hours, minutes = int(offset[1:3]), int(offset[3:5])
        stamp = stamp - sign * dt.timedelta(hours=hours, minutes=minutes)
    return int(stamp.replace(tzinfo=dt.timezone.utc).timestamp() * 1000)


def clean(text):
    return " ".join((text or "").replace("\t", " ").replace("\n", " ").split())


def verify_index(body, index_entries):
    """Checks every index entry against the guide it describes. Returns the problems found."""
    problems = []
    cursor = 0
    for entry in index_entries:
        parts = entry.split("\t")
        if len(parts) < 4:
            problems.append("short entry: %s" % entry)
            continue
        channel_id, offset, length, count = parts[0], int(parts[1]), int(parts[2]), int(parts[3])
        if offset != cursor:
            problems.append("%s: offset %d, expected %d" % (channel_id, offset, cursor))
        if offset > 0 and body[offset - 1:offset] != b"\n":
            problems.append("%s: offset %d is not the start of a line" % (channel_id, offset))
        slice_bytes = body[offset:offset + length]
        lines = slice_bytes.split(b"\n")
        if lines and lines[-1] == b"":
            lines = lines[:-1]
        if len(lines) != count:
            problems.append("%s: says %d lines, slice holds %d" % (channel_id, count, len(lines)))
        for line in lines:
            if line.split(b"\t", 1)[0].decode("utf-8", "replace") != channel_id:
                problems.append("%s: slice holds a line for another channel" % channel_id)
                break
        cursor = offset + length
    if cursor != len(body):
        problems.append("index covers %d of %d bytes" % (cursor, len(body)))
    return problems

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--guide", default=DEFAULT_GUIDE)
    ap.add_argument("--playlist", default=DEFAULT_PLAYLIST)
    ap.add_argument("--out", default=DEFAULT_OUT)
    ap.add_argument("--index", default=DEFAULT_INDEX)
    ap.add_argument("--hours-back", type=int, default=HOURS_BACK)
    ap.add_argument("--hours-ahead", type=int, default=HOURS_AHEAD)
    args = ap.parse_args()

    wanted = playlist_ids(args.playlist)
    if not wanted:
        print("no tvg-id in %s" % args.playlist, file=sys.stderr)
        return 1

    started = time.time()
    request = urllib.request.Request(
        args.guide,
        headers={"User-Agent": "TVPlus/1.0 (Android TV)", "Accept-Encoding": "identity"},
    )
    with urllib.request.urlopen(request, timeout=120) as response:
        raw = response.read()
    downloaded = time.time() - started

    now = int(time.time() * 1000)
    earliest = now - args.hours_back * 3600 * 1000
    latest = now + args.hours_ahead * 3600 * 1000

    rows = []
    seen = 0
    names = {}
    channel_of = None
    title_of = ""
    desc_of = ""
    display_of = ""
    for event, element in ET.iterparse(io.BytesIO(gzip.decompress(raw)), events=("start", "end")):
        if event == "start":
            if element.tag == "programme":
                channel_of = (element.get("channel") or "").strip()
                title_of = ""
                desc_of = ""
            elif element.tag == "channel":
                display_of = ""
            continue
        if element.tag == "title":
            title_of = clean("".join(element.itertext()))
            continue
        if element.tag == "desc":
            if not desc_of:
                desc_of = clean("".join(element.itertext()))[:100]
            continue
        if element.tag == "display-name":
            if not display_of:
                display_of = clean("".join(element.itertext()))
            continue
        if element.tag == "channel":
            channel_id = (element.get("id") or "").strip()
            if channel_id and display_of:
                names[channel_id] = display_of
            element.clear()
            continue
        if element.tag != "programme":
            continue
        seen += 1
        if channel_of and channel_of.lower() in wanted:
            start = parse_xmltv_time(element.get("start"))
            stop = parse_xmltv_time(element.get("stop"))
            if start is not None and stop is not None and stop > earliest and start < latest:
                rows.append(
                    "%s\t%d\t%d\t%s\t%s\t%s"
                    % (
                        channel_of,
                        start,
                        stop,
                        names.get(channel_of, ""),
                        title_of or "Programme",
                        desc_of,
                    )
                )
        element.clear()

    rows.sort()
    # The index the app reads instead of the whole file: one line per channel, giving where that
    # channel's programmes start and how long they run in the decompressed file. Rows are sorted
    # by channel id, so each channel is one contiguous slice.
    index_lines = ["#tvg-free-guide 1"]
    offset = 0
    cursor = None
    cursor_offset = 0
    cursor_lines = 0
    cursor_name = ""
    for row in rows:
        channel = row.split("\t", 1)[0]
        name = row.split("\t")[3] if row.count("\t") >= 3 else ""
        if channel != cursor:
            if cursor is not None:
                index_lines.append("%s\t%d\t%d\t%d\t%s" % (cursor, cursor_offset, offset - cursor_offset, cursor_lines, cursor_name))
            cursor = channel
            cursor_offset = offset
            cursor_lines = 0
            cursor_name = name
        cursor_lines += 1
        offset += len(row.encode("utf-8")) + 1
    if cursor is not None:
        index_lines.append("%s\t%d\t%d\t%d\t%s" % (cursor, cursor_offset, offset - cursor_offset, cursor_lines, cursor_name))
    body = ("\n".join(rows) + "\n").encode("utf-8")
    os.makedirs(os.path.dirname(args.out) or ".", exist_ok=True)
    with open(args.out, "wb") as handle:
        with gzip.GzipFile(fileobj=handle, mode="wb", compresslevel=9, mtime=0) as gz:
            gz.write(body)

    index_path = args.index
    os.makedirs(os.path.dirname(index_path) or ".", exist_ok=True)
    index_body = ("\n".join(index_lines) + "\n").encode("utf-8")
    with open(index_path, "wb") as handle:
        with gzip.GzipFile(fileobj=handle, mode="wb", compresslevel=9, mtime=0) as gz:
            gz.write(index_body)
    index_size = os.path.getsize(index_path)
    size = os.path.getsize(args.out)
    # Prove the index against the guide before anything is published. An index that is off by one
    # line returns a slice that starts mid-line or belongs to the previous channel, and the error
    # compounds along the file: a published pair went out with 53,723 bytes unaccounted for and a
    # reader trusting it would have drawn the wrong programmes. Any failure aborts the build.
    problems = verify_index(body, index_lines[1:])
    if problems:
        for problem in problems[:10]:
            print("INDEX CHECK FAILED: %s" % problem, file=sys.stderr)
        print("refusing to publish: %d bad index entries" % len(problems), file=sys.stderr)
        return 2
    # Content-addressed copies plus a manifest, because a CDN caches two files independently: a
    # pair can be served from two different moments, which is exactly how a good index ended up
    # beside a newer guide. The names change when the content does, so a stale cache can only
    # ever serve the previous complete pair, never half of a new one.
    digest = hashlib.sha256(body).hexdigest()[:12]
    out_dir = os.path.dirname(args.out) or "."
    guide_name = "free-guide-%s.tsv.gz" % digest
    index_name = "free-guide-%s.idx.gz" % digest
    shutil.copyfile(args.out, os.path.join(out_dir, guide_name))
    shutil.copyfile(index_path, os.path.join(out_dir, index_name))
    manifest = {
        "hash": digest,
        "guide": guide_name,
        "index": index_name,
        "guideBytes": len(body),
        "guideGzBytes": size,
        "indexGzBytes": index_size,
        "channels": len(index_lines) - 1,
        "lines": len(rows),
        "built": dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
    }
    with open(os.path.join(out_dir, "guide.json"), "w", encoding="utf-8") as handle:
        json.dump(manifest, handle, indent=2, sort_keys=True)
        handle.write("\n")
    print("published %s + %s, manifest guide.json" % (guide_name, index_name))
    print("index check: %d entries, every offset on a line start, every slice one channel, "
          "counts and lengths agree, total %d bytes of %d" % (len(index_lines) - 1, sum(len(r.encode()) + 1 for r in rows), len(body)))
    channels = len({row.split("\t", 1)[0] for row in rows})
    print(
        "guide=%s downloaded=%.0fms xml=%d bytes programmes=%d kept=%d channels=%d "
        "raw=%d bytes out=%d bytes (%.0f%%) index=%d bytes indexLines=%d in %.1fs"
        % (
            args.guide,
            downloaded * 1000,
            len(raw),
            seen,
            len(rows),
            channels,
            len(body),
            size,
            100.0 * size / max(1, len(body)),
            index_size,
            len(index_lines) - 1,
            time.time() - started,
        )
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
