#!/usr/bin/env python3
"""Builds docs/logos/index.json from the iptv-org public catalogue.

Rules:
  - only https logos, only real image formats, only entries marked in_use
  - key = normalised channel name (and every alt name)
  - HD/FHD/UHD/4K/SD/backup suffixes and punctuation are stripped before matching
  - if the channels behind one key point at different logos, the key is dropped
    (a wrong logo is worse than the initials), except when exactly one of those
    channels is from an Arabic country, which wins
  - overrides.json wins over everything (hand corrections, keyed by the exact
    name as it appears in the playlist)
"""
import json, os, re, collections, sys, urllib.request

ARAB = {'LB','SA','AE','EG','QA','KW','BH','OM','JO','IQ','SY','PS','YE','MA','DZ',
        'TN','LY','SD','MR','DJ','SO','KM'}
FORMATS = {'PNG','JPEG','JPG','SVG','GIF','WEBP'}
BASE = 'https://iptv-org.github.io/api/'

def fetch(name):
    with urllib.request.urlopen(BASE + name, timeout=120) as r:
        return json.load(r)

def norm(s):
    s = (s or '').lower()
    s = re.sub(r'[\(\[\{].*?[\)\]\}]', '', s)
    s = re.sub(r'\b(hd|fhd|uhd|4k|sd|hevc|h265|h264|1080p|720p|576p|backup|alt|raw|vip|plus|\+|ar|en)\b', '', s)
    return re.sub(r'[^a-z0-9\u0600-\u06ff]+', '', s)

def main(out_path):
    ch, lg = fetch('channels.json'), fetch('logos.json')
    by_ch = collections.defaultdict(list)
    for l in lg:
        u = l.get('url', '')
        if l.get('in_use') and u.startswith('https://') and l.get('format') in FORMATS:
            by_ch[l['channel']].append(u)
    cand = collections.defaultdict(list)
    for c in ch:
        urls = by_ch.get(c['id'])
        if not urls:
            continue
        url = sorted(urls)[0]
        for nm in [c['name']] + list(c.get('alt_names') or []):
            k = norm(nm)
            if len(k) >= 3:
                cand[k].append((c.get('country') or '', url))
    logos, dropped = {}, 0
    for k, items in cand.items():
        urls = {u for _, u in items}
        if len(urls) == 1:
            logos[k] = next(iter(urls))
            continue
        arab = {u for c, u in items if c in ARAB}
        if len(arab) == 1:
            logos[k] = next(iter(arab))
        else:
            dropped += 1
    doc = {'v': 1,
           'source': 'https://github.com/iptv-org/api',
           'note': 'normalised channel name -> logo url; ambiguous names omitted on purpose',
           'logos': logos}
    with open(out_path, 'w', encoding='utf-8') as f:
        json.dump(doc, f, separators=(',', ':'), ensure_ascii=False)
    print(f'channels={len(ch)} with_logo={sum(1 for c in ch if c["id"] in by_ch)} '
          f'keys={len(logos)} dropped_ambiguous={dropped}')

def ensure_overrides(path):
    if not os.path.exists(path):
        with open(path, 'w', encoding='utf-8') as f:
            json.dump({"v": 1,
                       "note": "Hand corrections. Key = the channel name as it appears in the "
                               "playlist (case and spacing ignored). Value = logo URL. Checked "
                               "before the index, so one line here fixes a logo with no rebuild.",
                       "logos": {}}, f, indent=2, ensure_ascii=False)

if __name__ == '__main__':
    out = sys.argv[1] if len(sys.argv) > 1 else 'docs/logos/index.json'
    main(out)
    ensure_overrides(os.path.join(os.path.dirname(out) or '.', 'overrides.json'))
