#!/usr/bin/env python3
"""Builds docs/logos/index.json: normalised channel name -> logo URL.

Quality rules, in the order they are applied. Every one of them exists because a
wrong logo is worse than the channel's initials:

  1. only https, only real image formats, only entries marked in_use
  2. a logo on a host known to block hotlinking or to remove images is dropped
     (imgur and friends): a logo that rots is a channel that silently loses its badge
  3. every channel behind one name must agree on the logo AND on the country,
     otherwise the name is dropped as ambiguous
  4. the logo file name must share a word with the channel name, unless the file name
     is generic; this is what rejects "MTV Lebanon -> Murr_tv.png"
  5. every URL must answer 200 with an image right now, so a dead link never ships
  6. a key on DENY is removed by hand after an audit proved it points at the wrong
     channel, and no source may put it back
  7. docs/logos/curated.json wins over all of it, and is never rewritten here

A second, gap-filling source (tv-logo/tv-logos) is merged after the catalogue: it only
adds names the catalogue does not have, it drops a name whose files disagree, it drops a
name whose country disagrees with the catalogue channel of the same name, and every URL
is probed like the rest.

Run: python3 docs/logos/build-index.py docs/logos/index.json
"""
import collections
import concurrent.futures
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

API = 'https://iptv-org.github.io/api/'
TVLOGOS_TREE = 'https://api.github.com/repos/tv-logo/tv-logos/git/trees/main?recursive=1'
TVLOGOS_RAW = 'https://raw.githubusercontent.com/tv-logo/tv-logos/main/'
UA = {'User-Agent': 'TVPlus/1.0 (+https://github.com/menazaki60-creator/tvplus-build)'}
FORMATS = {'PNG', 'JPEG', 'JPG', 'SVG', 'GIF', 'WEBP'}

# Keys the audit proved wrong. Each one is a channel name whose logo belonged to a
# different channel; add to this list as the audit finds more, never guess a key in.
DENY = {
    'osn',   # osnmedia.ru, a Russian channel: not OSN (Orbit Showtime Network)
}

# Hosts that block hotlinking, expire, or serve a placeholder.
BLOCKED_HOSTS = {
    'i.imgur.com', 'imgur.com', 'i.ibb.co', 'ibb.co', 'i.postimg.cc', 'postimg.cc',
    'encrypted-tbn0.gstatic.com', 'lh3.googleusercontent.com', 'yt3.googleusercontent.com',
    'blogger.googleusercontent.com', 'b1gchlogos.xyz', 'www.tvchinese.net',
}

GENERIC_WORDS = {'logo', 'logos', 'icon', 'tv', 'channel', 'image', 'img', 'default',
                 'new', 'final', 'png', 'svg', 'jpg', 'jpeg', 'webp'}


def fetch_json(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=120) as r:
        return json.load(r)


def norm(s):
    s = (s or '').lower()
    s = re.sub(r'[\(\[\{].*?[\)\]\}]', ' ', s)
    s = re.sub(r'\b(hd|fhd|uhd|4k|sd|hevc|h265|h264|1080p|720p|576p|backup|alt|raw|vip|plus)\b', ' ', s)
    return re.sub(r'[^a-z0-9\u0600-\u06ff]+', '', s)


def file_tokens(url):
    name = urllib.parse.urlparse(url).path.rsplit('/', 1)[-1]
    name = re.sub(r'\.[a-z]{2,4}$', '', name.lower())
    return {t for t in re.split(r'[^a-z0-9\u0600-\u06ff]+', name)
            if len(t) > 2 and t not in GENERIC_WORDS}


def probe(url, tries=3, pause=0.0):
    """True only when the URL really serves an image.

    A 429 means "slow down", never "dead": Wikimedia and the rest rate-limit a burst of
    requests, so a paced retry decides, and an unanswered URL is retried rather than
    thrown away. Losing a good logo to our own request rate is the same mistake as
    shipping a wrong one.
    """
    for attempt in range(tries):
        if pause:
            time.sleep(pause)
        try:
            req = urllib.request.Request(url, headers=UA)
            with urllib.request.urlopen(req, timeout=15) as r:
                ctype = r.headers.get('Content-Type', '')
                head = r.read(2048)
                if r.status == 200 and ctype.startswith('image/') and len(head) > 500:
                    return True
                return False
        except urllib.error.HTTPError as e:
            if e.code in (429, 503):
                time.sleep(2 + attempt * 3)
                continue
            return False
        except Exception:
            time.sleep(1 + attempt)
            continue
    return False


def confirm_alive(candidates, workers=16):
    """Every URL has to answer with an image right now; failures get a paced second pass."""
    items = list(candidates.items())
    with concurrent.futures.ThreadPoolExecutor(max_workers=workers) as pool:
        first = list(pool.map(lambda kv: probe(kv[1]), items))
    confirmed = {k: u for (k, u), ok in zip(items, first) if ok}
    retry = [kv for kv, ok in zip(items, first) if not ok]

    def paced(kv):
        return probe(kv[1], tries=3, pause=0.35)

    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
        second = list(pool.map(paced, retry))
    recovered = {k: u for (k, u), ok in zip(retry, second) if ok}
    confirmed.update(recovered)
    return confirmed, len(retry) - len(recovered), len(recovered)


def catalogue(channels, logos):
    """iptv-org: every channel behind a name must agree on logo and country."""
    by_channel = collections.defaultdict(list)
    for entry in logos:
        url = entry.get('url', '')
        if (entry.get('in_use') and url.startswith('https://')
                and entry.get('format') in FORMATS
                and urllib.parse.urlparse(url).netloc.lower() not in BLOCKED_HOSTS):
            by_channel[entry['channel']].append(url)

    candidates = collections.defaultdict(lambda: {'urls': set(), 'countries': set()})
    for channel in channels:
        urls = by_channel.get(channel['id'])
        if not urls:
            continue
        key = norm(channel['name'])
        if not key or key in DENY:
            continue
        candidates[key]['urls'].add(sorted(urls)[0])
        candidates[key]['countries'].add(channel.get('country') or '')

    kept, dropped = {}, collections.Counter()
    for key, info in candidates.items():
        if len(info['urls']) != 1:
            dropped['ambiguous logo'] += 1
            continue
        if len(info['countries']) != 1:
            dropped['country conflict'] += 1
            continue
        url = next(iter(info['urls']))
        words = file_tokens(url)
        if words and not any(word in key for word in words):
            dropped['name does not match the file'] += 1
            continue
        kept[key] = url

    confirmed, dead, recovered = confirm_alive(kept)
    dropped['dead or non-image'] += dead
    dropped['recovered on a paced retry'] += recovered
    return confirmed, dropped


def tvlogos(have, country_of_key):
    """tv-logo/tv-logos: fills the gaps the catalogue leaves.

    The file name is the channel name, so there is no name/file check to make; the
    guards that matter are that one name never has two different files, that the file's
    country code agrees with the catalogue channel of the same name, and that the image
    answers right now.
    """
    tree = fetch_json(TVLOGOS_TREE)
    groups = collections.defaultdict(lambda: {'urls': set(), 'ccs': set()})
    for node in tree.get('tree', []):
        path = node.get('path', '')
        if node.get('type') != 'blob' or not path.startswith('countries/'):
            continue
        if not path.lower().endswith(('.png', '.svg', '.jpg', '.jpeg', '.webp')):
            continue
        stem = path.rsplit('/', 1)[-1].rsplit('.', 1)[0]
        m = re.search(r'-([a-z]{2})$', stem)
        slug = stem[:m.start()] if m else stem
        key = norm(slug)
        if not key or key in DENY or key in have:
            continue
        groups[key]['urls'].add(TVLOGOS_RAW + urllib.parse.quote(path))
        if m:
            groups[key]['ccs'].add(m.group(1))

    kept, dropped = {}, collections.Counter()
    for key, info in groups.items():
        if len(info['urls']) != 1:
            dropped['ambiguous file name'] += 1
            continue
        known = country_of_key.get(key)
        if known and info['ccs'] and not (info['ccs'] & known):
            dropped['country conflict with the catalogue'] += 1
            continue
        kept[key] = next(iter(info['urls']))

    confirmed, dead, recovered = confirm_alive(kept, workers=8)
    dropped['dead or non-image'] += dead
    dropped['recovered on a paced retry'] += recovered
    return confirmed, dropped


def main(out_path):
    channels = fetch_json(API + 'channels.json')
    logos = fetch_json(API + 'logos.json')
    live, dropped = catalogue(channels, logos)

    curated_path = os.path.join(os.path.dirname(out_path) or '.', 'curated.json')
    curated = {}
    if os.path.exists(curated_path):
        with open(curated_path, encoding='utf-8') as f:
            curated = json.load(f).get('logos', {})

    country_of_key = collections.defaultdict(set)
    for channel in channels:
        key = norm(channel['name'])
        if key and channel.get('country'):
            country_of_key[key].add(channel['country'])

    extra, extra_dropped = tvlogos(set(live) | set(curated), country_of_key)

    merged = dict(extra)            # the gap filler, weakest
    merged.update(live)             # the audited catalogue wins over it
    merged.update(curated)          # hand-curated always wins
    for key in DENY:                # and nothing may bring a denied key back
        merged.pop(key, None)

    doc = {
        'v': 4,
        'source': 'https://github.com/iptv-org/api + https://github.com/tv-logo/tv-logos',
        'note': ('normalised channel name -> logo url. Ambiguous names, country conflicts, '
                 'hotlink-blocking hosts, name/file mismatches and dead links are dropped on '
                 'purpose: the initials are better than a wrong or broken logo.'),
        'logos': merged,
    }
    with open(out_path, 'w', encoding='utf-8') as f:
        json.dump(doc, f, separators=(',', ':'), ensure_ascii=False)

    overrides_path = os.path.join(os.path.dirname(out_path) or '.', 'overrides.json')
    if not os.path.exists(overrides_path):
        with open(overrides_path, 'w', encoding='utf-8') as f:
            json.dump({'v': 1,
                       'note': ('Hand corrections. Key = the channel name exactly as it appears '
                                'in the playlist (case and spacing ignored). Value = logo URL. '
                                'Checked before the index, so one line fixes a logo with no rebuild.'),
                       'logos': {}}, f, indent=2, ensure_ascii=False)

    print(f'catalogue={len(channels)} kept={len(live)} tv-logos={len(extra)} '
          f'curated={len(curated)} total={len(merged)} denied={sorted(DENY)}')
    print(f'dropped (catalogue)={dict(dropped)}')
    print(f'dropped (tv-logos)={dict(extra_dropped)}')


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else 'docs/logos/index.json')
