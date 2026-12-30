#!/usr/bin/env python3
"""Refresh docs/free.m3u without losing the hand-built grouping.

The playlist in this repo is grouped by hand: Arabic countries first in Mena's
order, then MBC, OSN, News, Movies, and so on. iptv-org's index.m3u groups the
same channels into 193 upstream groups with thousands sitting in "General" and
"Undefined", so copying it over this file would silently undo that grouping.

This script never touches group-title, never reorders and never adds a channel.
It only:
  * updates a channel's stream URL when the same tvg-id has moved upstream, and
  * drops a channel whose tvg-id iptv-org no longer carries at all.

New upstream channels are left out on purpose: adding one would mean inventing
a group for it, which is a decision for a person, not a job.

Usage: refresh_free_playlist.py <current.m3u> <upstream.m3u> [--write]
Exit 2 when a guard refuses the change; the file is then left untouched.
"""
import re
import sys

MIN_UPSTREAM = 5000      # upstream sanity: fewer channels than this is a bad fetch
MIN_KEPT_RATIO = 0.90    # never drop more than a tenth of the file in one go

EXTINF = re.compile(r'^#EXTINF')
TVID = re.compile(r'tvg-id="([^"]*)"')


def split_entries(text):
    """Return (header_lines, entries). An entry is its EXTINF line, its #EXT*
    option lines and its stream URL, as raw lines."""
    lines = text.split('\n')
    header, entries, cur = [], [], None
    for line in lines:
        if EXTINF.match(line):
            if cur is not None:
                entries.append(cur)
            cur = [line]
        elif cur is None:
            header.append(line)
        else:
            cur.append(line)
    if cur is not None:
        entries.append(cur)
    return header, entries


def entry_id(entry):
    m = TVID.search(entry[0])
    return m.group(1) if m else ''


def entry_url_index(entry):
    for i, line in enumerate(entry):
        if i and line.strip() and not line.startswith('#'):
            return i
    return None


def upstream_map(text):
    """tvg-id -> stream URL (first occurrence wins), plus the set of every
    stream URL upstream carries."""
    _, entries = split_entries(text)
    out, urls = {}, set()
    for entry in entries:
        tid = entry_id(entry)
        idx = entry_url_index(entry)
        if idx is None:
            continue
        urls.add(entry[idx].strip())
        if tid and tid not in out:
            out[tid] = entry[idx].strip()
    return out, urls, len(entries)


def main(argv):
    if len(argv) < 3:
        print(__doc__)
        return 1
    cur_path, up_path = argv[1], argv[2]
    write = '--write' in argv

    with open(cur_path, encoding='utf-8', errors='replace') as f:
        cur_text = f.read()
    with open(up_path, encoding='utf-8', errors='replace') as f:
        up_text = f.read()

    up, up_urls, up_count = upstream_map(up_text)
    if up_count < MIN_UPSTREAM:
        print(f'refusing: upstream has only {up_count} channels')
        return 2

    header, entries = split_entries(cur_text)
    kept, moved, dropped, unknown = [], [], [], 0
    for entry in entries:
        tid = entry_id(entry)
        idx = entry_url_index(entry)
        if not tid or idx is None:
            unknown += 1
            kept.append(entry)
            continue
        if tid not in up:
            # The id is gone upstream. Keep the channel only if upstream still
            # carries this exact stream under some other id.
            if entry[idx].strip() in up_urls:
                kept.append(entry)
                continue
            dropped.append(tid)
            continue
        new_url = up[tid]
        if entry[idx].strip() != new_url:
            moved.append((tid, entry[idx].strip(), new_url))
            entry = list(entry)
            entry[idx] = new_url
        kept.append(entry)

    if len(kept) < int(len(entries) * MIN_KEPT_RATIO):
        print(f'refusing: would keep {len(kept)} of {len(entries)} channels')
        return 2

    out_lines = list(header)
    for entry in kept:
        out_lines.extend(entry)
    out = '\n'.join(out_lines)

    print(f'current entries={len(entries)} kept={len(kept)} '
          f'url-updated={len(moved)} dropped={len(dropped)} no-tvg-id={unknown}')
    for tid, old, new in moved:
        print(f'  moved {tid}: {old} -> {new}')
    for tid in dropped:
        print(f'  dropped {tid}')

    if out == cur_text:
        print('no change')
        return 0
    if write:
        with open(cur_path, 'w', encoding='utf-8') as f:
            f.write(out)
        print(f'wrote {cur_path}')
    else:
        print('dry run: pass --write to apply')
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv))
