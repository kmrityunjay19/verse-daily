#!/usr/bin/env python3
"""Import an additional Bible translation into an existing content database.

Supported input formats:
  * getBible v2 JSON  (https://api.getbible.net/v2/<code>.json) - detected by
    a top-level "translation" + "books" object with chapters/verses.
  * scrollmapper JSON (formats/json/<CODE>.json) - detected by {"translation":
    {"books": [{"name": ..., "chapters": [{"chapter": n, "verses": [...]}]}]}}.

Usage:
    python3 tools/import_translation.py \
        --input path/to/translation.json \
        --db app/src/main/assets/databases/bible.db \
        --id 13 --code nrsv-pd --lang en --language English \
        --native-language English --name "My Translation" --short MYTR \
        --license "Public Domain" --source "https://example.org/source" \
        --attribution "Author / publisher" \
        [--default] [--license-url URL]

Then bump BibleContentStore.CONTENT_VERSION and rebuild the APK.
The script validates the 66-book structure and reports verse counts and
verses that are missing compared with the KJV text (the app shows KJV for
those verses automatically).
"""
import argparse
import json
import os
import sqlite3
import sys

BOOKS = 66


def load_books(path, fmt):
    with open(path, encoding="utf-8") as f:
        data = json.load(f)
    if fmt == "getbible":
        books = data.get("books", [])
        if not books:
            raise SystemExit("No 'books' list found in getBible input.")
        result = []
        for idx, b in enumerate(books):
            nr = b.get("nr")
            book_id = nr if isinstance(nr, int) and 1 <= nr <= 66 else idx + 1
            if not (1 <= book_id <= 66):
                continue
            chapters = {}
            for ch in b.get("chapters", []):
                ch_no = ch.get("chapter")
                if ch_no is None:
                    continue
                verses = {}
                for v in ch.get("verses", []):
                    if v.get("verse") is None:
                        continue
                    text = (v.get("text") or "").replace("\ufeff", "").replace("\u200b", "").strip()
                    if text:
                        verses[int(v["verse"])] = text
                if verses:
                    chapters[int(ch_no)] = verses
            result.append((book_id, (b.get("name") or "").strip(), chapters))
        return result

    # scrollmapper
    books = data.get("books", []) if isinstance(data, dict) else []
    if not books:
        raise SystemExit("No 'books' list found in scrollmapper input.")
    result = []
    for idx, b in enumerate(books):
        book_id = idx + 1
        chapters = {}
        for ch in b.get("chapters", []):
            ch_no = int(ch["chapter"])
            verses = {}
            for v in ch.get("verses", []):
                text = (v.get("text") or "").replace("\ufeff", "").replace("\u200b", "").strip()
                if text:
                    verses[int(v["verse"])] = text
            if verses:
                chapters[ch_no] = verses
        result.append((book_id, (b.get("name") or "").strip(), chapters))
    return result


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--input", required=True)
    ap.add_argument("--db", default=os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                                                  "app", "src", "main", "assets", "databases", "bible.db"))
    ap.add_argument("--format", choices=["auto", "getbible", "scrollmapper"], default="auto")
    ap.add_argument("--id", type=int, required=True)
    ap.add_argument("--code", required=True)
    ap.add_argument("--lang", required=True, help="language code, e.g. en, hi, ta")
    ap.add_argument("--language", required=True, help="English language name")
    ap.add_argument("--native-language", required=True)
    ap.add_argument("--name", required=True)
    ap.add_argument("--short", required=True)
    ap.add_argument("--license", required=True)
    ap.add_argument("--license-url", default=None)
    ap.add_argument("--source", required=True)
    ap.add_argument("--attribution", default=None)
    ap.add_argument("--default", action="store_true")
    ap.add_argument("--force", action="store_true")
    args = ap.parse_args()

    fmt = args.format
    if fmt == "auto":
        with open(args.input, encoding="utf-8") as f:
            probe = json.load(f)
        fmt = "getbible" if isinstance(probe.get("books"), list) else "scrollmapper"
    books = load_books(args.input, fmt)
    if len(books) != BOOKS:
        raise SystemExit(f"Expected {BOOKS} books, got {len(books)}.")

    conn = sqlite3.connect(args.db)
    cur = conn.cursor()
    if cur.execute("SELECT 1 FROM translations WHERE id=? OR code=?", (args.id, args.code)).fetchone():
        if not args.force:
            raise SystemExit("Translation id or code already exists. Use --force to replace it.")
        cur.execute("DELETE FROM verses WHERE translation_id=?", (args.id,))
        cur.execute("DELETE FROM book_names WHERE translation_id=?", (args.id,))
        cur.execute("DELETE FROM translations WHERE id=?", (args.id,))

    cur.execute(
        "INSERT INTO translations VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
        (args.id, args.code, args.lang, args.language, args.native_language, args.name,
         args.short, args.license, args.license_url, args.source, args.attribution, 1 if args.default else 0),
    )
    rows = []
    for book_id, name, chapters in books:
        if book_id < 1 or book_id > 66:
            continue
        cur.execute(
            "INSERT OR REPLACE INTO book_names VALUES (?,?,?)",
            (args.id, book_id, name or None),
        )
        for ch_no, verses in chapters.items():
            for v_no, text in verses.items():
                rows.append((args.id, book_id, ch_no, v_no, text))
    cur.executemany("INSERT OR REPLACE INTO verses VALUES (?,?,?,?,?)", rows)
    conn.commit()

    missing = cur.execute(
        """SELECT COUNT(*) FROM verses k LEFT JOIN verses n
           ON n.translation_id=? AND n.book_id=k.book_id AND n.chapter=k.chapter AND n.verse=k.verse
           WHERE k.translation_id=(SELECT id FROM translations WHERE code='kjv') AND n.verse IS NULL""",
        (args.id,),
    ).fetchone()[0]
    conn.close()
    print(f"Imported {len(rows)} verses for {args.code} ({args.name}).")
    print(f"Verses missing versus KJV (automatic KJV fallback in the app): {missing}")
    print("Next: bump BibleContentStore.CONTENT_VERSION and rebuild the app.")


if __name__ == "__main__":
    main()
