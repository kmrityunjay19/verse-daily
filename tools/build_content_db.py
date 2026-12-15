#!/usr/bin/env python3
"""Build the bundled, read-only Bible content database for Verse Daily.

The catalogue covers English and Indian languages only:
  * English: KJV, ASV, WEB (public domain)
  * Indian languages: Indian Revised Version (IRV) in 11 languages and the
    Urdu Open Contemporary Version (OUCV), all CC BY-SA 4.0 via eBible.org.

Usage:
    python3 tools/build_content_db.py [--cache DIR] [--out PATH]

Downloads (or reuses cached copies of):
  * getBible v2 JSON       https://api.getbible.net/v2/<code>.json
  * eBible.org VPL zip     https://eBible.org/Scriptures/<id>_vpl.zip
  * eBible.org USFX zip    https://eBible.org/Scriptures/<id>_usfx.zip
    (only its BookNames.xml is used, for localized book names)
"""
import argparse
import json
import os
import re
import sqlite3
import sys
import time
import urllib.request
import xml.etree.ElementTree as ET
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT_OUT = os.path.join(ROOT, "app", "src", "main", "assets", "databases", "bible.db")
DAILY_REFS = os.path.join(ROOT, "tools", "daily_verses.json")
DEFAULT_CACHE = os.path.join(ROOT, "tools", ".cache")

# Canonical 66-book table (Protestant canon, ids 1..66).
BOOKS = [
    ("Genesis", "Gen", "OT"), ("Exodus", "Exod", "OT"), ("Leviticus", "Lev", "OT"),
    ("Numbers", "Num", "OT"), ("Deuteronomy", "Deut", "OT"), ("Joshua", "Josh", "OT"),
    ("Judges", "Judg", "OT"), ("Ruth", "Ruth", "OT"), ("1 Samuel", "1Sam", "OT"),
    ("2 Samuel", "2Sam", "OT"), ("1 Kings", "1Kgs", "OT"), ("2 Kings", "2Kgs", "OT"),
    ("1 Chronicles", "1Chr", "OT"), ("2 Chronicles", "2Chr", "OT"), ("Ezra", "Ezra", "OT"),
    ("Nehemiah", "Neh", "OT"), ("Esther", "Esth", "OT"), ("Job", "Job", "OT"),
    ("Psalms", "Ps", "OT"), ("Proverbs", "Prov", "OT"), ("Ecclesiastes", "Eccl", "OT"),
    ("Song of Solomon", "Song", "OT"), ("Isaiah", "Isa", "OT"), ("Jeremiah", "Jer", "OT"),
    ("Lamentations", "Lam", "OT"), ("Ezekiel", "Ezek", "OT"), ("Daniel", "Dan", "OT"),
    ("Hosea", "Hos", "OT"), ("Joel", "Joel", "OT"), ("Amos", "Amos", "OT"),
    ("Obadiah", "Obad", "OT"), ("Jonah", "Jonah", "OT"), ("Micah", "Mic", "OT"),
    ("Nahum", "Nah", "OT"), ("Habakkuk", "Hab", "OT"), ("Zephaniah", "Zeph", "OT"),
    ("Haggai", "Hag", "OT"), ("Zechariah", "Zech", "OT"), ("Malachi", "Mal", "OT"),
    ("Matthew", "Matt", "NT"), ("Mark", "Mark", "NT"), ("Luke", "Luke", "NT"),
    ("John", "John", "NT"), ("Acts", "Acts", "NT"), ("Romans", "Rom", "NT"),
    ("1 Corinthians", "1Cor", "NT"), ("2 Corinthians", "2Cor", "NT"), ("Galatians", "Gal", "NT"),
    ("Ephesians", "Eph", "NT"), ("Philippians", "Phil", "NT"), ("Colossians", "Col", "NT"),
    ("1 Thessalonians", "1Thess", "NT"), ("2 Thessalonians", "2Thess", "NT"),
    ("1 Timothy", "1Tim", "NT"), ("2 Timothy", "2Tim", "NT"), ("Titus", "Titus", "NT"),
    ("Philemon", "Phlm", "NT"), ("Hebrews", "Heb", "NT"), ("James", "Jas", "NT"),
    ("1 Peter", "1Pet", "NT"), ("2 Peter", "2Pet", "NT"), ("1 John", "1John", "NT"),
    ("2 John", "2John", "NT"), ("3 John", "3John", "NT"), ("Jude", "Jude", "NT"),
    ("Revelation", "Rev", "NT"),
]

# USFM 3-letter book codes used by eBible.org VPL/USFX files.
USFM_CODES = {
    1: ["GEN"], 2: ["EXO"], 3: ["LEV"], 4: ["NUM"], 5: ["DEU"], 6: ["JOS"], 7: ["JDG"],
    8: ["RUT"], 9: ["1SA"], 10: ["2SA"], 11: ["1KI"], 12: ["2KI"], 13: ["1CH"],
    14: ["2CH"], 15: ["EZR"], 16: ["NEH"], 17: ["EST"], 18: ["JOB"], 19: ["PSA"],
    20: ["PRO"], 21: ["ECC"], 22: ["SOL", "SNG"], 23: ["ISA"], 24: ["JER"], 25: ["LAM"],
    26: ["EZE", "EZK"], 27: ["DAN"], 28: ["HOS"], 29: ["JOE", "JOL"], 30: ["AMO"],
    31: ["OBA"], 32: ["JON"], 33: ["MIC"], 34: ["NAH", "NAM"], 35: ["HAB"],
    36: ["ZEP"], 37: ["HAG"], 38: ["ZEC"], 39: ["MAL"], 40: ["MAT"], 41: ["MAR", "MRK"],
    42: ["LUK"], 43: ["JOH", "JHN"], 44: ["ACT"], 45: ["ROM"], 46: ["1CO"], 47: ["2CO"],
    48: ["GAL"], 49: ["EPH"], 50: ["PHI", "PHP"], 51: ["COL"], 52: ["1TH"], 53: ["2TH"],
    54: ["1TI"], 55: ["2TI"], 56: ["TIT"], 57: ["PHM"], 58: ["HEB"], 59: ["JAM", "JAS"],
    60: ["1PE"], 61: ["2PE"], 62: ["1JO", "1JN"], 63: ["2JO", "2JN"], 64: ["3JO", "3JN"],
    65: ["JUD"], 66: ["REV"],
}
CODE_TO_BOOK = {code: bid for bid, codes in USFM_CODES.items() for code in codes}

VPL_LINE = re.compile(r"^([A-Z0-9]{3})\s+(\d+):(\d+)[\s\u200e\u200f\u202a-\u202e]*(.*)$")

CC_BY_SA = "Creative Commons Attribution-ShareAlike 4.0 International (CC BY-SA 4.0)"
CC_BY_SA_URL = "https://creativecommons.org/licenses/by-sa/4.0/"


def irv(eid, code, book_id, lang, language, native, name, short, years, holder):
    """One Indian Revised Version (eBible.org) catalogue entry."""
    return dict(
        id=book_id, code=code, lang=lang, language=language, native_language=native,
        name=name, short=short,
        license=CC_BY_SA, license_url=CC_BY_SA_URL,
        source=f"eBible.org ({eid}); VPL text + USFX BookNames",
        attribution=(f"Indian Revised Version ({name.split(' (')[0]}) © {years} {holder}, "
                     f"CC BY-SA 4.0, via eBible.org."),
        default=1, fmt="ebible",
        vpl_url=f"https://eBible.org/Scriptures/{eid}_vpl.zip",
        vpl_file=f"{eid}_vpl.zip",
        usfx_url=f"https://eBible.org/Scriptures/{eid}_usfx.zip",
        usfx_file=f"{eid}_usfx.zip",
    )


# Translation catalogue: English + Indian regional languages only.
TRANSLATIONS = [
    # --- English ---
    dict(id=1, code="kjv", lang="en", language="English", native_language="English",
         name="King James Version", short="KJV",
         license="Public domain (US and most countries); Crown patent in the UK",
         license_url="https://en.wikipedia.org/wiki/King_James_Version",
         source="getBible v2 (kjv); text is public domain",
         attribution="King James Version (1611/1769).", default=1, fmt="json",
         url="https://api.getbible.net/v2/kjv.json", file="kjv.json"),
    dict(id=2, code="asv", lang="en", language="English", native_language="English",
         name="American Standard Version", short="ASV",
         license="Public Domain", license_url="https://ebible.org/Scriptures/",
         source="getBible v2 (asv)", attribution="American Standard Version (1901).",
         default=0, fmt="json",
         url="https://api.getbible.net/v2/asv.json", file="asv.json"),
    dict(id=3, code="web", lang="en", language="English", native_language="English",
         name="World English Bible", short="WEB",
         license="Public Domain (the name 'World English Bible' is a trademark)",
         license_url="https://ebible.org/engwebp/",
         source="getBible v2 (web)", attribution="World English Bible (public domain).",
         default=0, fmt="json",
         url="https://api.getbible.net/v2/web.json", file="web.json"),

    # --- Indian regional languages (CC BY-SA 4.0, eBible.org) ---
    irv("hin2017", "hinirv", 4, "hi", "Hindi", "हिन्दी",
        "Hindi Indian Revised Version (2019)", "HINIRV", "2017, 2018, 2019", "Bridge Connectivity Solutions"),
    irv("tam2017", "tamirv", 5, "ta", "Tamil", "தமிழ்",
        "Tamil Indian Revised Version (2019)", "TAMIRV", "2017, 2019", "Bridge Connectivity Solutions"),
    irv("tel2017", "telirv", 6, "te", "Telugu", "తెలుగు",
        "Telugu Indian Revised Version (2019)", "TELIRV", "2017, 2019", "Bridge Connectivity Solutions"),
    irv("kanirv", "kanirv", 7, "kn", "Kannada", "ಕನ್ನಡ",
        "Kannada Indian Revised Version (2019)", "KANIRV", "2017, 2019", "Bridge Connectivity Solutions"),
    irv("mal", "malirv", 8, "ml", "Malayalam", "മലയാളം",
        "Malayalam Indian Revised Version (2019)", "MALIRV", "2017, 2019", "Bridge Communication Systems"),
    irv("mar", "marirv", 9, "mr", "Marathi", "मराठी",
        "Marathi Indian Revised Version (2019)", "MARIRV", "2017, 2019", "Bridge Connectivity Solutions"),
    irv("guj2017", "gujirv", 10, "gu", "Gujarati", "ગુજરાતી",
        "Gujarati Indian Revised Version (2019)", "GUJIRV", "2019", "Bridge Connectivity Solutions"),
    irv("pan", "panirv", 11, "pa", "Punjabi", "ਪੰਜਾਬੀ",
        "Punjabi Indian Revised Version (2019)", "PANIRV", "2017, 2019", "Bridge Connectivity Solutions"),
    irv("ory", "oryirv", 12, "or", "Odia", "ଓଡ଼ିଆ",
        "Odia Indian Revised Version (2019)", "ORYIRV", "2017, 2019, 2021", "Bridge Connectivity Solutions"),
    irv("benirv", "benirv", 13, "bn", "Bengali", "বাংলা",
        "Bengali Indian Revised Version (2019)", "BENIRV", "2018, 2019", "Bridge Connectivity Solutions Pvt. Ltd."),
    irv("asmfb", "asmirv", 14, "as", "Assamese", "অসমীয়া",
        "Assamese Indian Revised Version (2019)", "ASMIRV", "2017, 2018", "Bridge Connectivity Solutions"),
    # Urdu in Perso-Arabic script (the IRV "urd" module is in Devanagari script).
    dict(id=15, code="urducv", lang="ur", language="Urdu", native_language="اردو",
         name="Urdu Open Contemporary Version", short="OUCV",
         license=CC_BY_SA, license_url=CC_BY_SA_URL,
         source="eBible.org (urdoucv); VPL text + USFX BookNames",
         attribution="Urdu Open Contemporary Version (OUCV) © 1999, 2005, 2022, 2024 Biblica, Inc., CC BY-SA 4.0, via eBible.org.",
         default=1, fmt="ebible",
         vpl_url="https://eBible.org/Scriptures/urdoucv_vpl.zip",
         vpl_file="urdoucv_vpl.zip",
         usfx_url="https://eBible.org/Scriptures/urdoucv_usfx.zip",
         usfx_file="urdoucv_usfx.zip"),
]


def fetch(url, dest):
    if os.path.exists(dest) and os.path.getsize(dest) > 10000:
        return dest
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    print("  downloading", url)
    req = urllib.request.Request(url, headers={"User-Agent": "VerseDailyImporter/1.0"})
    with urllib.request.urlopen(req, timeout=180) as r, open(dest + ".part", "wb") as f:
        while True:
            chunk = r.read(1 << 16)
            if not chunk:
                break
            f.write(chunk)
    os.replace(dest + ".part", dest)
    return dest


def clean_text(value):
    value = (value or "").replace("\ufeff", "").replace("\u200b", "").replace("\n", " ")
    return re.sub(r"\s+", " ", value).strip()


def parse_json_bible(path):
    """getBible / scrollmapper JSON -> (book_names {id: name}, chapters {id: {ch: {v: text}}})."""
    with open(path, encoding="utf-8") as f:
        data = json.load(f)
    books = data["books"]
    names, chapters = {}, {}
    for idx, book in enumerate(books):
        nr = book.get("nr")
        book_id = nr if isinstance(nr, int) and 1 <= nr <= 66 else idx + 1
        if book_id < 1 or book_id > 66 or book_id in chapters:
            continue
        names[book_id] = clean_text(book.get("name")) or BOOKS[book_id - 1][0]
        ch_map = {}
        for chapter in book.get("chapters", []):
            try:
                ch_no = int(chapter.get("chapter"))
            except (TypeError, ValueError):
                continue
            verses = {}
            for verse in chapter.get("verses", []):
                try:
                    v_no = int(verse.get("verse"))
                except (TypeError, ValueError):
                    continue
                text = clean_text(verse.get("text"))
                if text:
                    verses[v_no] = text
            if verses:
                ch_map[ch_no] = verses
        chapters[book_id] = ch_map
    if len(chapters) != 66:
        raise SystemExit(f"{path}: expected 66 books, got {len(chapters)}")
    return names, chapters


def parse_ebible(vpl_path, usfx_path):
    """eBible.org VPL zip + USFX zip -> (book_names, chapters)."""
    names = {}
    with zipfile.ZipFile(usfx_path) as z:
        bn = [n for n in z.namelist() if n.lower() == "booknames.xml"]
        if bn:
            root = ET.fromstring(z.read(bn[0]))
            for b in root.iter("book"):
                bid = CODE_TO_BOOK.get(b.attrib.get("code", ""))
                if not bid:
                    continue
                nm = (b.attrib.get("long") or b.attrib.get("short") or b.attrib.get("abbr") or "").strip()
                if nm:
                    names[bid] = nm
        else:
            print(f"  warning: no BookNames.xml in {usfx_path}")

    with zipfile.ZipFile(vpl_path) as z:
        txts = [n for n in z.namelist() if n.endswith("_vpl.txt")]
        if not txts:
            raise SystemExit(f"{vpl_path}: no *_vpl.txt found")
        raw = z.read(txts[0]).decode("utf-8-sig")

    chapters = {}
    skipped = 0
    for line in raw.splitlines():
        if not line.strip():
            continue
        m = VPL_LINE.match(line)
        if not m:
            skipped += 1
            continue
        code, ch, vs, text = m.groups()
        bid = CODE_TO_BOOK.get(code)
        if not bid:
            skipped += 1
            continue
        text = clean_text(text)
        if not text:
            continue
        chapters.setdefault(bid, {}).setdefault(int(ch), {})[int(vs)] = text
    if len(chapters) != 66:
        raise SystemExit(f"{vpl_path}: expected 66 books, got {len(chapters)}")
    if skipped:
        print(f"  note: skipped {skipped} unrecognised VPL line(s)")
    return names, chapters


def build(cache_dir, out_path):
    os.makedirs(cache_dir, exist_ok=True)
    parsed = {}
    for t in TRANSLATIONS:
        print(f"[{t['id']}] {t['code']} ({t['name']})")
        if t["fmt"] == "ebible":
            vpl = fetch(t["vpl_url"], os.path.join(cache_dir, t["vpl_file"]))
            usfx = fetch(t["usfx_url"], os.path.join(cache_dir, t["usfx_file"]))
            parsed[t["code"]] = parse_ebible(vpl, usfx)
        else:
            path = fetch(t["url"], os.path.join(cache_dir, t["file"]))
            parsed[t["code"]] = parse_json_bible(path)

    # Daily verse references, validated against KJV.
    with open(DAILY_REFS, encoding="utf-8") as f:
        refs = json.load(f)
    kjv = parsed["kjv"][1]
    for ref in refs:
        b, c, v = ref
        if b not in kjv or c not in kjv[b] or v not in kjv[b][c]:
            raise SystemExit(f"Daily reference not in KJV: {b}:{c}:{v}")
    print(f"daily references: {len(refs)} (all valid in KJV)")

    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    if os.path.exists(out_path):
        os.remove(out_path)
    conn = sqlite3.connect(out_path)
    cur = conn.cursor()
    cur.executescript(
        """
        PRAGMA journal_mode=OFF;
        CREATE TABLE translations(
            id INTEGER PRIMARY KEY,
            code TEXT NOT NULL UNIQUE,
            language_code TEXT NOT NULL,
            language_name TEXT NOT NULL,
            native_language_name TEXT NOT NULL,
            name TEXT NOT NULL,
            short_name TEXT NOT NULL,
            license TEXT NOT NULL,
            license_url TEXT,
            source TEXT NOT NULL,
            attribution TEXT,
            is_default INTEGER NOT NULL DEFAULT 0
        );
        CREATE TABLE books(
            book_id INTEGER PRIMARY KEY,
            name TEXT NOT NULL,
            short_name TEXT NOT NULL,
            testament TEXT NOT NULL,
            ord INTEGER NOT NULL
        );
        CREATE TABLE book_names(
            translation_id INTEGER NOT NULL,
            book_id INTEGER NOT NULL,
            name TEXT NOT NULL,
            PRIMARY KEY(translation_id, book_id)
        );
        CREATE TABLE verses(
            translation_id INTEGER NOT NULL,
            book_id INTEGER NOT NULL,
            chapter INTEGER NOT NULL,
            verse INTEGER NOT NULL,
            text TEXT NOT NULL,
            PRIMARY KEY(translation_id, book_id, chapter, verse)
        ) WITHOUT ROWID;
        CREATE INDEX idx_verses_ref ON verses(book_id, chapter, verse);
        CREATE TABLE daily_verses(
            day_of_year INTEGER PRIMARY KEY,
            book_id INTEGER NOT NULL,
            chapter INTEGER NOT NULL,
            verse INTEGER NOT NULL
        );
        CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT NOT NULL);
        """
    )
    for i, (name, short, testament) in enumerate(BOOKS, start=1):
        cur.execute("INSERT INTO books VALUES (?,?,?,?,?)", (i, name, short, testament, i))

    total_verses = 0
    stats = []
    for t in TRANSLATIONS:
        names, chapters = parsed[t["code"]]
        cur.execute(
            "INSERT INTO translations VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
            (t["id"], t["code"], t["lang"], t["language"], t["native_language"], t["name"],
             t["short"], t["license"], t["license_url"], t["source"], t["attribution"], t["default"]),
        )
        rows = []
        for book_id in range(1, 67):
            cur.execute("INSERT INTO book_names VALUES (?,?,?)",
                        (t["id"], book_id, names.get(book_id, BOOKS[book_id - 1][0])))
            for chapter_no, verses in chapters.get(book_id, {}).items():
                for verse_no, text in verses.items():
                    rows.append((t["id"], book_id, chapter_no, verse_no, text))
        cur.executemany("INSERT INTO verses VALUES (?,?,?,?,?)", rows)
        total_verses += len(rows)
        stats.append((t["code"], len(rows)))
        print(f"   {len(rows)} verses")

    for day in range(1, 367):
        b, c, v = refs[(day - 1) % len(refs)]
        cur.execute("INSERT INTO daily_verses VALUES (?,?,?,?)", (day, b, c, v))

    cur.executemany("INSERT INTO meta VALUES (?,?)", [
        ("schema_version", "1"),
        ("built_at", time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime())),
        ("daily_reference_count", str(len(refs))),
        ("translation_count", str(len(TRANSLATIONS))),
        ("language_count", str(len({t["lang"] for t in TRANSLATIONS}))),
        ("verse_total", str(total_verses)),
    ])
    conn.commit()
    cur.execute("VACUUM")
    conn.commit()
    cur.execute("PRAGMA integrity_check")
    assert cur.fetchone()[0] == "ok"
    cur.execute("SELECT COUNT(*) FROM verses")
    assert cur.fetchone()[0] == total_verses
    conn.close()
    print(f"wrote {out_path} ({os.path.getsize(out_path) / 1048576:.1f} MB), {total_verses} verses")
    print("stats:", stats)


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--cache", default=DEFAULT_CACHE)
    ap.add_argument("--out", default=DEFAULT_OUT)
    args = ap.parse_args()
    build(args.cache, args.out)
