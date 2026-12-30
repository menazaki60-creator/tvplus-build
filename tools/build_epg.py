#!/usr/bin/env python3
"""Build an exact-ID local free-EPG bundle for TVPlus.

The active mapping uses the public MENA current/next/later guide and the official Al-Manar
schedule. XMLTV support is optional and requires an explicit --guide argument plus active
mappings. No stream URLs are read or fetched.
"""
from __future__ import annotations
import argparse
import datetime as dt
import gzip
import hashlib
import html.parser
import json
import os
from pathlib import Path
import re
import sys
import tempfile
import urllib.request
import xml.etree.ElementTree as ET
from zoneinfo import ZoneInfo

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_PLAYLIST = ROOT / "docs/free.m3u"
DEFAULT_MAPPING = ROOT / "tools/epg-mapping.json"
DEFAULT_GUIDE_URL = ""
MENA_URL = "https://menachannels.com/tv-guide/"
ALMANAR_URL = "https://www.almanar.com.lb/programs-schedule/"
LOCAL_TZ = ZoneInfo("Asia/Beirut")
HOURS_BACK = 2
DAYS_AHEAD = 7
GENERIC_TITLES = {
    "", "tba", "to be announced", "no information", "unknown", "program",
    "programme", "n/a", "none", "جدول البرامج غير متاح", "برنامج",
}
QUALITY_VARIANTS = {"SD", "HD", "FHD", "UHD", "4K"}


def clean(value: str | None) -> str:
    return " ".join((value or "").replace("\t", " ").replace("\r", " ").replace("\n", " ").split())


def real_title(title: str, display: str, duration_seconds: float | None = None) -> bool:
    value = clean(title).casefold()
    if not value or value in GENERIC_TITLES:
        return False
    if duration_seconds is not None and duration_seconds > 24 * 3600 and value in {
        clean(display).casefold(),
    }:
        return False
    return True


def parse_xmltv_time(value: str | None) -> dt.datetime | None:
    text = (value or "").strip()
    match = re.fullmatch(r"(\d{14})\s*([+-]\d{4})", text)
    if not match:
        return None
    try:
        return dt.datetime.strptime(match.group(1) + " " + match.group(2), "%Y%m%d%H%M%S %z").astimezone(dt.timezone.utc)
    except ValueError:
        return None


def load_playlist(path: Path) -> dict[str, dict[str, str]]:
    result: dict[str, dict[str, str]] = {}
    with path.open(encoding="utf-8", errors="replace") as handle:
        for line in handle:
            if not line.startswith("#EXTINF"):
                continue
            match = re.search(r'\btvg-id="([^"]+)"', line)
            if not match:
                continue
            playlist_id = clean(match.group(1))
            attrs = dict(re.findall(r'([\w-]+)="([^"]*)"', line))
            display = clean(line.split(",", 1)[1] if "," in line else playlist_id)
            tvg_name = clean(attrs.get("tvg-name", ""))
            if playlist_id in result and result[playlist_id]["display"] != display:
                raise ValueError(f"duplicate playlist id has inconsistent display names: {playlist_id}")
            result[playlist_id] = {"display": display, "tvg_name": tvg_name}
    if not result:
        raise ValueError(f"no nonempty playlist IDs in {path}")
    return result


def fetch_bytes(source: str, timeout: int = 45) -> bytes:
    if source.startswith("http://") or source.startswith("https://"):
        request = urllib.request.Request(source, headers={"User-Agent": "TVPlus-EPG-builder/1.0"})
        with urllib.request.urlopen(request, timeout=timeout) as response:
            data = response.read()
            if response.status != 200 or not data:
                raise RuntimeError(f"source fetch failed: HTTP {response.status}: {source}")
            return data
    return Path(source).read_bytes()


def parse_xml_guide(raw: bytes, playlist: dict[str, dict[str, str]], mapping: dict, now: dt.datetime):
    try:
        xml_data = gzip.decompress(raw) if raw[:2] == b"\x1f\x8b" else raw
        root = ET.fromstring(xml_data)
    except Exception as exc:
        raise RuntimeError(f"XMLTV source could not be parsed: {exc}") from exc
    channel_names = {}
    for channel in root.findall("channel"):
        cid = clean(channel.get("id"))
        names = [clean(node.text) for node in channel.findall("display-name") if clean(node.text)]
        if cid and names:
            channel_names[cid] = names[0]
    mapped = {item["playlistId"]: item["sourceId"] for item in mapping["xmltv"]}
    by_source: dict[str, list[str]] = {}
    for playlist_id, source_id in mapped.items():
        if playlist_id not in playlist:
            raise RuntimeError(f"mapping ID no longer appears in playlist: {playlist_id}")
        base, sep, variant = playlist_id.partition("@")
        if source_id != base or (sep and variant not in QUALITY_VARIANTS):
            raise RuntimeError(f"unsafe non-exact source mapping in manifest: {playlist_id} -> {source_id}")
        if source_id not in channel_names:
            continue
        by_source.setdefault(source_id, []).append(playlist_id)
    output = []
    lower = now - dt.timedelta(hours=HOURS_BACK)
    upper = now + dt.timedelta(days=DAYS_AHEAD)
    for programme in root.findall("programme"):
        source_id = clean(programme.get("channel"))
        targets = by_source.get(source_id)
        if not targets:
            continue
        start = parse_xmltv_time(programme.get("start"))
        stop = parse_xmltv_time(programme.get("stop"))
        if not start or not stop or stop <= start or start < lower or start >= upper:
            continue
        title = clean("".join(programme.find("title").itertext())) if programme.find("title") is not None else ""
        duration = (stop - start).total_seconds()
        if not real_title(title, channel_names.get(source_id, ""), duration):
            continue
        desc_node = programme.find("desc")
        description = clean("".join(desc_node.itertext())) if desc_node is not None else ""
        for target in targets:
            output.append({
                "id": target,
                "start": start,
                "stop": stop,
                "display": playlist[target]["display"],
                "title": title,
                "description": description[:119],
                "source": "xmltv",
            })
    return output, channel_names


class MenaParser(html.parser.HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.in_epg_table = False
        self.table_depth = 0
        self.row = None
        self.cell = None
        self.capture = None
        self.rows = []
        self.options = {}
        self.option = None
        self.in_option = False
        self.page_text = []

    @staticmethod
    def _classes(attrs):
        return set(dict(attrs).get("class", "").split())

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        classes = set(attrs.get("class", "").split())
        if tag == "table" and "epg-table" in classes:
            self.in_epg_table = True
            self.table_depth = 1
        elif self.in_epg_table and tag == "table":
            self.table_depth += 1
        if tag == "option":
            self.option = {"value": attrs.get("value", ""), "text": []}
            self.in_option = True
        if not self.in_epg_table:
            return
        if tag == "tr" and "epg-row" in classes:
            self.row = []
        elif tag == "td" and self.row is not None:
            self.cell = {"classes": classes, "name": [], "title": [], "time": []}
            self.capture = "name" if "epg-channel-col" in classes else None
        elif tag == "div" and self.cell is not None:
            if "epg-mark__name" in classes:
                self.capture = "name"
            elif "epg-title" in classes:
                self.capture = "title"
            elif "epg-time" in classes:
                self.capture = "time"

    def handle_endtag(self, tag):
        if tag == "option" and self.option is not None:
            self.options[self.option["value"]] = clean("".join(self.option["text"]))
            self.option = None
            self.in_option = False
        if not self.in_epg_table:
            return
        if tag == "div":
            self.capture = None
        elif tag == "td" and self.cell is not None:
            self.row.append({key: clean("".join(value)) for key, value in self.cell.items() if key != "classes"})
            self.cell = None
            self.capture = None
        elif tag == "tr" and self.row is not None:
            self.rows.append(self.row)
            self.row = None
        elif tag == "table":
            self.table_depth -= 1
            if self.table_depth <= 0:
                self.in_epg_table = False

    def handle_data(self, data):
        text = clean(data)
        if text:
            self.page_text.append(text)
        if self.option is not None:
            self.option["text"].append(data)
        if self.cell is not None and self.capture in {"name", "title", "time"}:
            self.cell[self.capture].append(data)


def parse_24h_range(text: str) -> tuple[dt.time, dt.time] | None:
    value = clean(text).replace("−", "-").replace("–", "-").replace("—", "-")
    match = re.fullmatch(r"(\d{1,2}):(\d{2})\s*-\s*(\d{1,2}):(\d{2})", value)
    if not match:
        return None
    h1, m1, h2, m2 = map(int, match.groups())
    if h1 > 23 or h2 > 23 or m1 > 59 or m2 > 59:
        return None
    return dt.time(h1, m1), dt.time(h2, m2)


def map_mena_slots(raw: bytes, playlist, mapping, now: dt.datetime):
    parser = MenaParser()
    parser.feed(raw.decode("utf-8", "replace"))
    page_text = " ".join(parser.page_text)
    if "beirut time" not in page_text.casefold() and "توقيت بيروت" not in page_text:
        raise RuntimeError("MENA guide no longer confirms Beirut time; refusing to infer timezone")
    row_by_name = {}
    for row in parser.rows:
        if not row:
            continue
        channel_name = clean(row[0].get("name", ""))
        if channel_name:
            row_by_name[channel_name.casefold()] = row[1:]
    current_day = now.astimezone(LOCAL_TZ).date()
    output = []
    usable_ids = set()
    for item in mapping["mena"]:
        playlist_id = item["playlistId"]
        if playlist_id not in playlist:
            raise RuntimeError(f"MENA mapping ID no longer appears in playlist: {playlist_id}")
        # Verify the current site selector's edition key and its human-readable channel label.
        if parser.options.get(item["sourceKey"], "").casefold() != item["optionLabel"].casefold():
            continue
        cells = row_by_name.get(item["rowLabel"].casefold())
        if not cells:
            continue
        parsed_slots = []
        for cell in cells:
            title = clean(cell.get("title", ""))
            times = parse_24h_range(cell.get("time", ""))
            if not title or not times or not real_title(title, playlist[playlist_id]["display"]):
                parsed_slots.append(None)
                continue
            start_clock, stop_clock = times
            parsed_slots.append((title, start_clock, stop_clock))
        if not any(parsed_slots):
            continue
        first = next(slot for slot in parsed_slots if slot is not None)
        first_day = current_day
        now_local = now.astimezone(LOCAL_TZ)
        if (first[1].hour * 60 + first[1].minute) > (now_local.hour * 60 + now_local.minute + 12 * 60):
            first_day -= dt.timedelta(days=1)
        prev_start = None
        slots_for_id = []
        for slot in parsed_slots:
            if slot is None:
                continue
            title, start_clock, stop_clock = slot
            day = first_day
            if prev_start is not None:
                while dt.datetime.combine(day, start_clock, LOCAL_TZ) < prev_start:
                    day += dt.timedelta(days=1)
            start = dt.datetime.combine(day, start_clock, LOCAL_TZ)
            stop_day = day + (dt.timedelta(days=1) if stop_clock <= start_clock else dt.timedelta())
            stop = dt.datetime.combine(stop_day, stop_clock, LOCAL_TZ)
            prev_start = start
            if start >= now_local + dt.timedelta(days=1):
                continue
            if stop <= now_local:
                continue
            slots_for_id.append({
                "id": playlist_id,
                "start": start.astimezone(dt.timezone.utc),
                "stop": stop.astimezone(dt.timezone.utc),
                "display": playlist[playlist_id]["display"],
                "title": title,
                "description": "",
                "source": "mena",
                "local_day": day.isoformat(),
            })
        # A live Now/Next/Later row is accepted only if at least one timed programme is live now
        # or begins soon. This prevents old cached timetable text from replacing the XMLTV day.
        has_live_or_soon = any(
            (slot["start"] <= now < slot["stop"])
            or (now < slot["start"] <= now + dt.timedelta(hours=6))
            for slot in slots_for_id
        )
        if not has_live_or_soon or not slots_for_id:
            continue
        output.extend(slots_for_id)
        usable_ids.add(playlist_id)
    return output, usable_ids


class AlmanarParser(html.parser.HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.date_text = []
        self.in_date = False
        self.block_depth = 0
        self.in_block = False
        self.current_field = None
        self.fields = {"title": [], "episode": [], "time": []}
        self.records = []
        self.page_text = []

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        classes = set(attrs.get("class", "").split())
        if tag == "div" and "schedule-date" in classes:
            self.in_date = True
        if tag == "div" and "mnr-schedule-details" in classes:
            self.in_block = True
            self.block_depth = 1
            self.fields = {"title": [], "episode": [], "time": []}
            self.current_field = None
        elif self.in_block and tag == "div":
            self.block_depth += 1
        if self.in_block and tag == "h3":
            self.current_field = "title"
        elif self.in_block and tag == "h4":
            self.current_field = "episode"
        elif self.in_block and tag == "time":
            self.current_field = "time"

    def handle_endtag(self, tag):
        if tag == "h3" and self.current_field == "title":
            self.current_field = None
        elif tag == "h4" and self.current_field == "episode":
            self.current_field = None
        elif tag == "time" and self.current_field == "time":
            self.current_field = None
        elif tag == "div" and self.in_date:
            self.in_date = False
        elif tag == "div" and self.in_block:
            self.block_depth -= 1
            if self.block_depth <= 0:
                self.records.append({key: clean("".join(value)) for key, value in self.fields.items()})
                self.in_block = False
                self.current_field = None

    def handle_data(self, data):
        if self.in_date:
            self.date_text.append(data)
        text = clean(data)
        if text:
            self.page_text.append(text)
        if self.in_block and self.current_field:
            self.fields[self.current_field].append(data)


def parse_arabic_range(text: str) -> tuple[dt.time, dt.time] | None:
    value = clean(text).replace("\u0640", "")
    # The official page labels morning/afternoon with Arabic ص / م.
    matches = re.findall(r"(\d{1,2}):(\d{2})\s*([صم])", value)
    if len(matches) < 2:
        return None
    parsed = []
    for hour_s, minute_s, marker in matches[:2]:
        hour, minute = int(hour_s), int(minute_s)
        if not 1 <= hour <= 12 or minute > 59:
            return None
        hour = hour % 12 + (12 if marker == "م" else 0)
        parsed.append(dt.time(hour, minute))
    return parsed[0], parsed[1]


def parse_almanar(raw: bytes, playlist, mapping, now: dt.datetime):
    parser = AlmanarParser()
    parser.feed(raw.decode("utf-8", "replace"))
    date_match = re.search(r"\b(\d{4}-\d{2}-\d{2})\b", clean("".join(parser.date_text)))
    if not date_match:
        raise RuntimeError("official Al-Manar schedule date was not found")
    schedule_day = dt.date.fromisoformat(date_match.group(1))
    today = now.astimezone(LOCAL_TZ).date()
    if schedule_day != today:
        raise RuntimeError(f"official Al-Manar schedule is dated {schedule_day}, expected local date {today}")
    playlist_id = mapping["almanar"]["playlistId"]
    if playlist_id not in playlist:
        raise RuntimeError(f"Al-Manar exact ID no longer appears in playlist: {playlist_id}")
    output = []
    now_local = now.astimezone(LOCAL_TZ)
    for record in parser.records:
        title = clean(record["title"])
        ranged = parse_arabic_range(record["time"])
        if not title or not ranged or not real_title(title, playlist[playlist_id]["display"]):
            continue
        start_clock, stop_clock = ranged
        start = dt.datetime.combine(schedule_day, start_clock, LOCAL_TZ)
        stop_day = schedule_day + (dt.timedelta(days=1) if stop_clock <= start_clock else dt.timedelta())
        stop = dt.datetime.combine(stop_day, stop_clock, LOCAL_TZ)
        if start >= now_local + dt.timedelta(days=1) or stop <= now_local:
            continue
        output.append({
            "id": playlist_id,
            "start": start.astimezone(dt.timezone.utc),
            "stop": stop.astimezone(dt.timezone.utc),
            "display": playlist[playlist_id]["display"],
            "title": title,
            "description": clean(record["episode"])[:119],
            "source": "almanar",
            "local_day": schedule_day.isoformat(),
        })
    if not output:
        raise RuntimeError("official Al-Manar schedule parsed but had no current/future titled programmes")
    return output


def compress_deterministic(path: Path, body: bytes):
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("wb") as raw:
        with gzip.GzipFile(filename="", fileobj=raw, mode="wb", compresslevel=9, mtime=0) as gz:
            gz.write(body)



def validate_and_write(records, playlist, mapping, docs_dir: Path, built: dt.datetime):
    accepted_ids = set(playlist)
    xml_ids = {item["playlistId"] for item in mapping["xmltv"]}
    mena_ids = {item["playlistId"] for item in mapping["mena"]}
    almanar_id = mapping["almanar"]["playlistId"]
    allowed = xml_ids | mena_ids | {almanar_id}
    grouped = {}
    for record in records:
        channel_id = record["id"]
        if channel_id not in accepted_ids or channel_id not in allowed:
            raise RuntimeError(f"record contains an unmapped or absent exact playlist ID: {channel_id}")
        title = clean(record["title"])
        if not real_title(title, record["display"]):
            continue
        description = clean(record.get("description", ""))[:119]
        key = (channel_id, int(record["start"].timestamp() * 1000))
        row = (
            channel_id,
            key[1],
            int(record["stop"].timestamp() * 1000),
            clean(record["display"]),
            title,
            description,
        )
        prior = grouped.get(key)
        if prior and prior != row:
            raise RuntimeError(f"conflicting titled programmes at same ID/start: {channel_id} {key[1]}")
        grouped[key] = row
    rows = [grouped[key] for key in sorted(grouped)]
    if not rows:
        raise RuntimeError("no validated guide rows survived source, time, and title checks")
    body = ("".join("\t".join(map(str, row)) + "\n" for row in rows)).encode("utf-8")
    parsed = []
    for lineno, line in enumerate(body.decode("utf-8").splitlines(), 1):
        fields = line.split("\t")
        if len(fields) != 6:
            raise RuntimeError(f"line {lineno} has {len(fields)} fields, expected exactly six")
        channel_id, start_text, stop_text, display, title, description = fields
        if channel_id not in accepted_ids or channel_id not in allowed:
            raise RuntimeError(f"line {lineno}: unknown or unmapped tvg-id {channel_id}")
        try:
            start_ms, stop_ms = int(start_text), int(stop_text)
        except ValueError as exc:
            raise RuntimeError(f"line {lineno}: start/stop is not an integer epoch-ms value") from exc
        if stop_ms <= start_ms or not display or not real_title(title, display) or len(description) >= 120:
            raise RuntimeError(f"line {lineno}: invalid time interval, display, title, or description length")
        parsed.append((channel_id, start_ms))
    if parsed != sorted(parsed) or len(set(parsed)) != len(parsed):
        raise RuntimeError("row ordering or uniqueness check failed")
    digest = hashlib.sha256(body).hexdigest()[:12]
    if digest != hashlib.sha256(body).hexdigest()[:12]:
        raise RuntimeError("SHA-256 check failed")
    guide_name = f"free-epg-{digest}.tsv.gz"
    guide_path = docs_dir / guide_name
    gz_bytes = gzip.compress(body, compresslevel=9, mtime=0)
    if guide_path.exists():
        if guide_path.read_bytes() != gz_bytes:
            raise RuntimeError(f"content-addressed path already exists with different bytes: {guide_path}")
    else:
        guide_path.parent.mkdir(parents=True, exist_ok=True)
        guide_path.write_bytes(gz_bytes)
    # Verify the compressed artifact against the uncompressed content before writing the manifest.
    if gzip.decompress(guide_path.read_bytes()) != body:
        raise RuntimeError("gzip round-trip mismatch")
    verified_digest = hashlib.sha256(gzip.decompress(guide_path.read_bytes())).hexdigest()[:12]
    if verified_digest != digest:
        raise RuntimeError("manifest digest does not match decompressed guide bytes")
    channels = len({row[0] for row in rows})
    manifest = {
        "version": 1,
        "hash": digest,
        "guide": guide_name,
        "guideBytes": len(body),
        "guideGzBytes": len(guide_path.read_bytes()),
        "channels": channels,
        "lines": len(rows),
        "built": built.astimezone(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
    }
    manifest_path = docs_dir / "epg.json"
    manifest_text = json.dumps(manifest, ensure_ascii=False, indent=2, sort_keys=True) + "\n"
    fd, temporary = tempfile.mkstemp(prefix="epg.", suffix=".tmp", dir=docs_dir)
    try:
        with os.fdopen(fd, "w", encoding="utf-8") as handle:
            handle.write(manifest_text)
        os.replace(temporary, manifest_path)
    finally:
        if os.path.exists(temporary):
            os.unlink(temporary)
    # Verify the manifest fields and named artifact after the atomic write.
    stored = json.loads(manifest_path.read_text(encoding="utf-8"))
    if stored != manifest or stored["guide"] != guide_name or stored["hash"] != digest:
        raise RuntimeError("epg.json read-back check failed")
    if len(gzip.decompress(guide_path.read_bytes())) != stored["guideBytes"]:
        raise RuntimeError("manifest guideBytes read-back check failed")
    return manifest, rows


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--playlist", default=str(DEFAULT_PLAYLIST))
    parser.add_argument("--mapping", default=str(DEFAULT_MAPPING))
    parser.add_argument("--guide", default=DEFAULT_GUIDE_URL, help="XMLTV path or source URL")
    parser.add_argument("--mena", default=MENA_URL, help="MENA Channels page path or URL")
    parser.add_argument("--almanar", default=ALMANAR_URL, help="official Al-Manar schedule path or URL")
    parser.add_argument("--docs-dir", default=str(ROOT / "docs"))
    args = parser.parse_args()
    playlist = load_playlist(Path(args.playlist))
    mapping = json.loads(Path(args.mapping).read_text(encoding="utf-8"))
    now = dt.datetime.now(dt.timezone.utc)
    xml_bytes = b""
    xml_records = []
    channel_names = {}
    if mapping.get("xmltv"):
        if not args.guide:
            raise RuntimeError("XMLTV mappings require an explicit --guide path or URL")
        xml_bytes = fetch_bytes(args.guide)
        xml_records, channel_names = parse_xml_guide(xml_bytes, playlist, mapping, now)
    mena_bytes = fetch_bytes(args.mena)
    almanar_bytes = fetch_bytes(args.almanar)
    mena_records, mena_used_ids = map_mena_slots(mena_bytes, playlist, mapping, now)
    almanar_records = parse_almanar(almanar_bytes, playlist, mapping, now)
    today_local = now.astimezone(LOCAL_TZ).date().isoformat()
    # For channels with usable live Now/Next/Later records, MENA replaces that day's XMLTV rows.
    # XMLTV remains the later-horizon fallback for the same exact edition.
    merged = [
        record for record in xml_records
        if not (record["id"] in mena_used_ids and record["start"].astimezone(LOCAL_TZ).date().isoformat() == today_local)
    ]
    merged.extend(mena_records)
    # Official daily Al-Manar data replaces any XMLTV row for Al-Manar on the date it covers.
    manar_id = mapping["almanar"]["playlistId"]
    merged = [
        record for record in merged
        if not (record["id"] == manar_id and record["start"].astimezone(LOCAL_TZ).date().isoformat() == today_local)
    ]
    merged.extend(almanar_records)
    docs_dir = Path(args.docs_dir)
    manifest, rows = validate_and_write(merged, playlist, mapping, docs_dir, dt.datetime.now(dt.timezone.utc))
    by_channel = {}
    for row in rows:
        by_channel.setdefault(row[0], []).append(row[1])
    min_start = min(r[1] for r in rows)
    max_start = max(r[1] for r in rows)
    report = {
        "manifest": manifest,
        "sources": {
            "xmltv_sha256": hashlib.sha256(xml_bytes).hexdigest() if xml_bytes else None,
            "mena_sha256": hashlib.sha256(mena_bytes).hexdigest(),
            "almanar_sha256": hashlib.sha256(almanar_bytes).hexdigest(),
        },
        "rows_by_source": {
            "xmltv": sum(1 for r in merged if r.get("source") == "xmltv"),
            "mena": sum(1 for r in merged if r.get("source") == "mena"),
            "almanar": sum(1 for r in merged if r.get("source") == "almanar"),
        },
        "tvg_ids": sorted(by_channel),
        "horizon": {
            "first_start_utc": dt.datetime.fromtimestamp(min_start / 1000, dt.timezone.utc).isoformat(),
            "last_start_utc": dt.datetime.fromtimestamp(max_start / 1000, dt.timezone.utc).isoformat(),
            "covered_channels_with_rows": len(by_channel),
        },
        "mena_ids_used": sorted(mena_used_ids),
        "almanar_date_local": today_local,
    }
    print(json.dumps(report, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        print(f"EPG BUILD FAILED: {exc}", file=sys.stderr)
        sys.exit(1)
