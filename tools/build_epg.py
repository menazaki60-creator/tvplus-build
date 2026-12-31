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
SOURCE_FETCH_POLICIES = {
    "xmltv": {"timeout": 20, "attempts": 2},
    "mena": {"timeout": 25, "attempts": 2},
    "almanar": {"timeout": 20, "attempts": 2},
}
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


def fetch_source_bytes(name: str, source: str):
    policy = SOURCE_FETCH_POLICIES[name]
    errors = []
    for attempt in range(1, policy["attempts"] + 1):
        try:
            return fetch_bytes(source, timeout=policy["timeout"]), attempt, None
        except Exception as exc:
            reason = clean(str(exc)) or exc.__class__.__name__
            errors.append(f"attempt {attempt}: {reason[:180]}")
    return None, policy["attempts"], "; ".join(errors)


def load_previous_bundle(docs_dir: Path):
    manifest_path = docs_dir / "epg.json"
    if not manifest_path.exists():
        return None, []
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    guide_name = manifest.get("guide", "")
    if not guide_name or Path(guide_name).name != guide_name:
        raise RuntimeError("previous EPG manifest has an unsafe guide path")
    guide_path = docs_dir / guide_name
    compressed = guide_path.read_bytes()
    body = gzip.decompress(compressed)
    digest = hashlib.sha256(body).hexdigest()[:12]
    if digest != manifest.get("hash") or len(body) != manifest.get("guideBytes"):
        raise RuntimeError("previous EPG bundle does not match its manifest")
    lines = body.decode("utf-8").splitlines()
    if len(lines) != manifest.get("lines"):
        raise RuntimeError("previous EPG line count does not match its manifest")
    records = []
    for lineno, line in enumerate(lines, 1):
        fields = line.split("\t")
        if len(fields) != 6:
            raise RuntimeError(f"previous EPG line {lineno} has {len(fields)} fields, expected six")
        channel_id, start_text, stop_text, display, title, description = fields
        try:
            start_ms, stop_ms = int(start_text), int(stop_text)
        except ValueError as exc:
            raise RuntimeError(f"previous EPG line {lineno} has a non-integer time") from exc
        records.append({
            "id": channel_id,
            "start": dt.datetime.fromtimestamp(start_ms / 1000, dt.timezone.utc),
            "stop": dt.datetime.fromtimestamp(stop_ms / 1000, dt.timezone.utc),
            "display": display,
            "title": title,
            "description": description,
            "source": "previous",
        })
    if len({record["id"] for record in records}) != manifest.get("channels"):
        raise RuntimeError("previous EPG channel count does not match its manifest")
    return manifest, records


def source_playlist_ids(name: str, mapping: dict) -> set[str]:
    if name == "xmltv":
        return {item["playlistId"] for item in mapping.get("xmltv", [])}
    if name == "mena":
        return {item["playlistId"] for item in mapping.get("mena", [])}
    if name == "almanar":
        return {mapping["almanar"]["playlistId"]}
    return set()


def carry_forward_rows(previous_rows, source_names, mapping, current_records, now):
    source_ids = set().union(*(source_playlist_ids(name, mapping) for name in source_names)) if source_names else set()
    if not source_ids:
        return [], {name: 0 for name in source_names}
    current_by_id = {}
    for record in current_records:
        current_by_id.setdefault(record["id"], []).append((record["start"], record["stop"]))
    upper = now + dt.timedelta(days=DAYS_AHEAD)
    carried = []
    counts = {name: 0 for name in source_names}
    for record in previous_rows:
        if record["id"] not in source_ids or record["stop"] <= now or record["start"] >= upper:
            continue
        if record["start"] < lower and record["stop"] <= now:
            continue
        if any(record["start"] < stop and record["stop"] > start
               for start, stop in current_by_id.get(record["id"], [])):
            continue
        owners = [name for name in source_names if record["id"] in source_playlist_ids(name, mapping)]
        if not owners:
            continue
        carried.append({**record, "source": owners[0]})
        counts[owners[0]] += 1
    return carried, counts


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



def validate_and_write(records, playlist, mapping, docs_dir: Path, built: dt.datetime,
                        previous_rows: list[dict] | None = None):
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
    if previous_rows is not None:
        previous_channels = {record["id"] for record in previous_rows}
        current_channels = {row[0] for row in rows}
        missing_channels = previous_channels - current_channels
        still_scheduled = {
            record["id"] for record in previous_rows if record["stop"] > built
        }
        unexplained = sorted(missing_channels & still_scheduled)
        if unexplained:
            raise RuntimeError(
                "channel-coverage safety guard refused missing channels with unexpired prior programmes: "
                + ", ".join(unexplained)
            )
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
    docs_dir = Path(args.docs_dir)
    previous_manifest, previous_rows = load_previous_bundle(docs_dir)

    source_status = {}
    source_errors = {}
    source_bytes = {}
    source_records = {"xmltv": [], "mena": [], "almanar": []}
    source_success = set()
    source_failures = set()
    source_attempts = {}
    mena_used_ids = set()

    if mapping.get("xmltv"):
        if not args.guide:
            source_failures.add("xmltv")
            source_status["xmltv"] = "skipped"
            source_errors["xmltv"] = "XMLTV mappings are active but no --guide source was supplied"
            source_attempts["xmltv"] = 0
        else:
            raw, attempts, fetch_error = fetch_source_bytes("xmltv", args.guide)
            source_attempts["xmltv"] = attempts
            if fetch_error:
                source_failures.add("xmltv")
                source_status["xmltv"] = "skipped"
                source_errors["xmltv"] = f"fetch failed after {attempts} attempts: {fetch_error}"
            else:
                source_bytes["xmltv"] = raw
                try:
                    records, _channel_names = parse_xml_guide(raw, playlist, mapping, now)
                    if not records:
                        raise RuntimeError("no usable current/future mapped programmes")
                    source_records["xmltv"] = records
                    source_success.add("xmltv")
                    source_status["xmltv"] = "ok"
                except Exception as exc:
                    source_failures.add("xmltv")
                    source_status["xmltv"] = "skipped"
                    source_errors["xmltv"] = f"parse failed: {clean(str(exc)) or exc.__class__.__name__}"
    else:
        source_status["xmltv"] = "skipped"
        source_errors["xmltv"] = "no XMLTV mappings are configured"
        source_attempts["xmltv"] = 0

    mena_raw, attempts, fetch_error = fetch_source_bytes("mena", args.mena)
    source_attempts["mena"] = attempts
    if fetch_error:
        source_failures.add("mena")
        source_status["mena"] = "skipped"
        source_errors["mena"] = f"fetch failed after {attempts} attempts: {fetch_error}"
    else:
        source_bytes["mena"] = mena_raw
        try:
            records, used_ids = map_mena_slots(mena_raw, playlist, mapping, now)
            if not records:
                raise RuntimeError("no usable current/future mapped programmes")
            source_records["mena"] = records
            mena_used_ids = used_ids
            source_success.add("mena")
            source_status["mena"] = "ok"
        except Exception as exc:
            source_failures.add("mena")
            source_status["mena"] = "skipped"
            source_errors["mena"] = f"parse failed: {clean(str(exc)) or exc.__class__.__name__}"

    almanar_raw, attempts, fetch_error = fetch_source_bytes("almanar", args.almanar)
    source_attempts["almanar"] = attempts
    if fetch_error:
        source_failures.add("almanar")
        source_status["almanar"] = "skipped"
        source_errors["almanar"] = f"fetch failed after {attempts} attempts: {fetch_error}"
    else:
        source_bytes["almanar"] = almanar_raw
        try:
            records = parse_almanar(almanar_raw, playlist, mapping, now)
            if not records:
                raise RuntimeError("no usable current/future mapped programmes")
            source_records["almanar"] = records
            source_success.add("almanar")
            source_status["almanar"] = "ok"
        except Exception as exc:
            source_failures.add("almanar")
            source_status["almanar"] = "skipped"
            source_errors["almanar"] = f"parse failed: {clean(str(exc)) or exc.__class__.__name__}"

    carried_counts = {name: 0 for name in ("xmltv", "mena", "almanar")}
    if not source_success:
        for name in ("xmltv", "mena", "almanar"):
            print(f"SOURCE {name}: skipped ({source_errors.get(name, 'not configured')})", flush=True)
        raise RuntimeError("all configured EPG sources failed; previous guide was left unchanged")

    xml_records = source_records["xmltv"]
    mena_records = source_records["mena"]
    almanar_records = source_records["almanar"]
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

    carried_rows, carried_counts = carry_forward_rows(previous_rows, sorted(source_failures), mapping, merged, now)
    merged.extend(carried_rows)

    prior_channels = {record["id"] for record in previous_rows}
    candidate_channels = {record["id"] for record in merged if real_title(record.get("title", ""), record.get("display", ""))}
    missing_channels = prior_channels - candidate_channels
    expired_missing = sorted(
        channel_id for channel_id in missing_channels
        if not any(record["id"] == channel_id and record["stop"] > now for record in previous_rows)
    )
    if missing_channels:
        print(
            f"SOURCE COVERAGE: previous={len(prior_channels)} current={len(candidate_channels)}; "
            f"no current rows for {len(missing_channels)} channel(s), prior schedules expired={expired_missing}",
            flush=True,
        )

    for name in ("xmltv", "mena", "almanar"):
        status = source_status[name]
        if status == "ok":
            line = f"SOURCE {name}: ok (attempt {source_attempts[name]}, parsed rows {len(source_records[name])})"
        else:
            line = f"SOURCE {name}: skipped ({source_errors[name]})"
        kept = carried_counts.get(name, 0)
        if kept:
            line += f"; retained {kept} non-overlapping previous rows"
        print(line, flush=True)

    manifest, rows = validate_and_write(
        merged, playlist, mapping, docs_dir, dt.datetime.now(dt.timezone.utc),
        previous_rows=previous_rows if previous_manifest else None,
    )
    by_channel = {}
    for row in rows:
        by_channel.setdefault(row[0], []).append(row[1])
    min_start = min(r[1] for r in rows)
    max_start = max(r[1] for r in rows)
    report = {
        "manifest": manifest,
        "sources": {
            "xmltv_sha256": hashlib.sha256(source_bytes["xmltv"]).hexdigest() if "xmltv" in source_bytes else None,
            "mena_sha256": hashlib.sha256(source_bytes["mena"]).hexdigest() if "mena" in source_bytes else None,
            "almanar_sha256": hashlib.sha256(source_bytes["almanar"]).hexdigest() if "almanar" in source_bytes else None,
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
