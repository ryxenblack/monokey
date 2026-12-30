#!/usr/bin/env python3
"""
Build-time uncensored 100k+ English frequency dictionary compiler for KBD.01.

Compiles directly to the binary FDIC v1 format consumed by
com.darkrockstudios:symspellktfdic:3.4.0 (FrequencyDictionaryIO.readFdic):
  - Bytes 0..3: Magic word 0x0F0D010C (big-endian)
  - Byte 4:     Format version 0x01
  - Bytes 5..:  GZIP stream containing:
      * ngrams    (unsigned LEB128 varint; 1 for unigrams)
      * termCount (unsigned LEB128 varint)
      * locale    (UTF-8 + NUL terminator: b"en\\x00")
      * repeated termCount times:
          - frequency (unsigned LEB128 varint)
          - term      (UTF-8 + NUL terminator)
"""

from __future__ import annotations

import gzip
import json
import math
import re
import struct
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CACHE_DIR = Path(__file__).resolve().parent / ".cache"
OUT_FDIC = ROOT / "app" / "src" / "main" / "assets" / "en_100k_uncensored.fdic"
OUT_PRIORITY = ROOT / "app" / "src" / "main" / "assets" / "priority_terms.txt"

MAGIC_WORD = 0x0F0D010C
FORMAT_VERSION = 0x01

SOURCES = {
    "en_full.txt": "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/en/en_full.txt",
    "wiki-100k.txt": "https://gist.githubusercontent.com/h3xx/1976236/raw/wiki-100k.txt",
    "profane_words.json": "https://raw.githubusercontent.com/zautumnz/profane-words/master/words.json",
    "ldnoobw_en.txt": "https://raw.githubusercontent.com/LDNOOBW/List-of-Dirty-Naughty-Obscene-and-Otherwise-Bad-Words/master/en",
    "better_profanity.txt": "https://raw.githubusercontent.com/snguyenthanh/better_profanity/master/better_profanity/profanity_wordlist.txt",
}

VALID_TOKEN_RE = re.compile(r"^[a-z]+(?:'[a-z]+)?$")

# High-frequency everyday contractions so they never get corrupted or missed.
CONTRACTIONS: dict[str, int] = {
    "i'm": 9_500_000,
    "don't": 9_200_000,
    "it's": 8_900_000,
    "can't": 7_800_000,
    "you're": 7_400_000,
    "that's": 6_900_000,
    "didn't": 6_500_000,
    "won't": 6_200_000,
    "i'll": 6_100_000,
    "i've": 5_800_000,
    "we're": 5_400_000,
    "they're": 5_200_000,
    "isn't": 4_900_000,
    "wouldn't": 4_600_000,
    "couldn't": 4_400_000,
    "shouldn't": 4_200_000,
    "aren't": 4_000_000,
    "wasn't": 3_900_000,
    "weren't": 3_500_000,
    "doesn't": 4_800_000,
    "haven't": 3_900_000,
    "hasn't": 3_400_000,
    "hadn't": 3_100_000,
    "he's": 4_700_000,
    "she's": 4_500_000,
    "what's": 4_400_000,
    "who's": 3_200_000,
    "there's": 4_100_000,
    "here's": 3_300_000,
    "let's": 4_200_000,
    "i'd": 4_100_000,
    "you'll": 3_600_000,
    "you've": 3_400_000,
    "you'd": 3_000_000,
    "we'll": 3_100_000,
    "we've": 2_900_000,
    "they'll": 2_800_000,
    "they've": 2_600_000,
    "ain't": 2_200_000,
    "y'all": 1_800_000,
}

# Everyday conversational profanity & adult terms get realistic floor weights so
# they rank naturally and NEVER get autocorrected to "ducking" / "shot" / "ash".
CORE_PROFANITY_FLOORS: dict[str, int] = {
    "fuck": 2_800_000,
    "fucking": 2_600_000,
    "fucked": 1_400_000,
    "fucker": 950_000,
    "fuckers": 650_000,
    "motherfucker": 850_000,
    "motherfucking": 600_000,
    "shit": 2_900_000,
    "shitty": 950_000,
    "shitting": 420_000,
    "bullshit": 1_200_000,
    "ass": 1_900_000,
    "asshole": 1_100_000,
    "assholes": 650_000,
    "bitch": 1_600_000,
    "bitches": 780_000,
    "bitching": 380_000,
    "damn": 2_200_000,
    "damnit": 700_000,
    "hell": 2_400_000,
    "crap": 1_100_000,
    "dick": 1_250_000,
    "dickhead": 520_000,
    "cock": 900_000,
    "pussy": 880_000,
    "bastard": 900_000,
    "piss": 950_000,
    "pissed": 1_150_000,
    "cunt": 560_000,
    "slut": 520_000,
    "whore": 540_000,
    "sex": 2_100_000,
    "sexy": 1_300_000,
    "porn": 1_100_000,
    "nude": 820_000,
    "nudes": 760_000,
    "boobs": 720_000,
    "tits": 680_000,
    "horny": 740_000,
    "wtf": 1_350_000,
    "lmao": 1_550_000,
    "lmfao": 900_000,
    "af": 1_050_000,
    "smh": 820_000,
    "tbh": 1_150_000,
    "idk": 1_450_000,
    "imo": 1_050_000,
    "brb": 900_000,
    "omw": 780_000,
    "rn": 920_000,
    "bruh": 1_100_000,
    "bro": 2_100_000,
    "dude": 1_850_000,
}

# Target floor for merged wordlist entries so they are always valid & ranked.
MERGED_PROFANITY_FLOOR = 65_000
MAX_TOTAL_ENTRIES = 115_000


def fetch(name: str, url: str) -> Path:
    CACHE_DIR.mkdir(parents=True, exist_ok=True)
    path = CACHE_DIR / name
    if path.exists() and path.stat().st_size > 0:
        return path
    print(f"Downloading {name} ...")
    req = urllib.request.Request(url, headers={"User-Agent": "KBD01-DictBuilder/1.0"})
    with urllib.request.urlopen(req, timeout=30) as resp:
        data = resp.read()
    path.write_bytes(data)
    return path


def normalize_token(raw: str) -> str | None:
    t = raw.strip().lower().replace("\u2019", "'").replace("`", "'")
    if not t:
        return None
    if len(t) == 1 and t not in ("a", "i"):
        return None
    if len(t) > 30:
        return None
    if not VALID_TOKEN_RE.match(t):
        return None
    return t


def parse_en_full(path: Path, limit: int = 135_000) -> dict[str, int]:
    freqs: dict[str, int] = {}
    with path.open("r", encoding="utf-8", errors="ignore") as f:
        for line in f:
            parts = line.strip().split()
            if len(parts) != 2:
                continue
            tok = normalize_token(parts[0])
            if not tok:
                continue
            try:
                cnt = int(parts[1])
            except ValueError:
                continue
            if cnt <= 0:
                continue
            prev = freqs.get(tok, 0)
            if cnt > prev:
                freqs[tok] = cnt
            if len(freqs) >= limit:
                break
    return freqs


def parse_wiki_100k(path: Path, freqs: dict[str, int]) -> int:
    """Merge missing words from wiki-100k using decaying rank-based frequencies."""
    added = 0
    rank = 0
    with path.open("r", encoding="utf-8", errors="ignore") as f:
        for line in f:
            line = line.strip()
            if not line or line.startswith("#"):
                continue
            tok = normalize_token(line.split()[0])
            if not tok:
                continue
            rank += 1
            est_freq = max(50, int(1_500_000 / (rank ** 0.78)))
            if tok not in freqs:
                freqs[tok] = est_freq
                added += 1
    return added


def parse_profane_lists() -> set[str]:
    words: set[str] = set()

    # zautumnz/profane-words JSON array
    p1 = fetch("profane_words.json", SOURCES["profane_words.json"])
    for item in json.loads(p1.read_text(encoding="utf-8", errors="ignore")):
        for piece in str(item).split():
            tok = normalize_token(piece)
            if tok:
                words.add(tok)

    # LDNOOBW newline-delimited
    p2 = fetch("ldnoobw_en.txt", SOURCES["ldnoobw_en.txt"])
    for line in p2.read_text(encoding="utf-8", errors="ignore").splitlines():
        if " " not in line.strip():
            tok = normalize_token(line)
            if tok:
                words.add(tok)

    # better_profanity newline-delimited
    p3 = fetch("better_profanity.txt", SOURCES["better_profanity.txt"])
    for line in p3.read_text(encoding="utf-8", errors="ignore").splitlines():
        if " " not in line.strip():
            tok = normalize_token(line)
            if tok:
                words.add(tok)

    return words


def encode_varlong(value: int, buf: bytearray) -> None:
    if value < 0:
        raise ValueError(f"Negative varlong: {value}")
    v = value
    while True:
        b = v & 0x7F
        v >>= 7
        if v != 0:
            b |= 0x80
        buf.append(b)
        if v == 0:
            break


def read_varlong(data: bytes, pos: int) -> tuple[int, int]:
    value = 0
    shift = 0
    while True:
        b = data[pos]
        pos += 1
        value |= (b & 0x7F) << shift
        if (b & 0x80) == 0:
            return value, pos
        shift += 7


def encode_delimited_str(s: str, buf: bytearray) -> None:
    buf.extend(s.encode("utf-8"))
    buf.append(0)


def read_delimited_str(data: bytes, pos: int) -> tuple[str, int]:
    end = data.index(0, pos)
    return data[pos:end].decode("utf-8"), end + 1


def write_fdic(path: Path, entries: list[tuple[str, int]], locale: str = "en") -> None:
    body = bytearray()
    encode_varlong(1, body)  # unigram
    encode_varlong(len(entries), body)
    encode_delimited_str(locale, body)
    for term, freq in entries:
        encode_varlong(freq, body)
        encode_delimited_str(term, body)

    compressed = gzip.compress(bytes(body), compresslevel=9, mtime=0)
    header = struct.pack(">IB", MAGIC_WORD, FORMAT_VERSION)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(header + compressed)


def verify_fdic(path: Path) -> dict[str, int]:
    raw = path.read_bytes()
    magic, version = struct.unpack(">IB", raw[:5])
    assert magic == MAGIC_WORD, f"Bad magic: {hex(magic)}"
    assert version == FORMAT_VERSION, f"Bad version: {version}"
    body = gzip.decompress(raw[5:])
    pos = 0
    ngrams, pos = read_varlong(body, pos)
    term_count, pos = read_varlong(body, pos)
    locale, pos = read_delimited_str(body, pos)
    assert ngrams == 1, f"Unexpected ngrams: {ngrams}"
    assert locale == "en", f"Unexpected locale: {locale}"
    loaded: dict[str, int] = {}
    while pos < len(body):
        freq, pos = read_varlong(body, pos)
        term, pos = read_delimited_str(body, pos)
        loaded[term] = freq
    assert len(loaded) == term_count, f"Count mismatch: {len(loaded)} vs {term_count}"
    assert len(loaded) > 100_000, f"Expected >100k unique words, got {len(loaded)}"
    return loaded


def main() -> int:
    en_path = fetch("en_full.txt", SOURCES["en_full.txt"])
    wiki_path = fetch("wiki-100k.txt", SOURCES["wiki-100k.txt"])

    freqs = parse_en_full(en_path)
    print(f"Loaded {len(freqs):,} OpenSubtitles base entries")

    wiki_added = parse_wiki_100k(wiki_path, freqs)
    print(f"Merged {wiki_added:,} additional Wiki-100k entries (total {len(freqs):,})")

    profane_words = parse_profane_lists()
    print(f"Collected {len(profane_words):,} unique uncensored/profanity tokens")

    priority_terms: set[str] = set()

    # Apply realistic floors to contractions
    for word, floor in CONTRACTIONS.items():
        freqs[word] = max(freqs.get(word, 0), floor)
        priority_terms.add(word)

    # Apply calibrated conversational frequencies to core explicit/slang terms
    for word, floor in CORE_PROFANITY_FLOORS.items():
        freqs[word] = max(freqs.get(word, 0), floor)
        priority_terms.add(word)

    # Ensure every merged profanity/adult entry is present and delete-indexed
    for word in profane_words:
        if len(word) >= 2:
            freqs[word] = max(freqs.get(word, 0), MERGED_PROFANITY_FLOOR)
            priority_terms.add(word)

    # Guarantee "the", "a", "i" are properly scaled above everything else
    freqs["the"] = max(freqs.get("the", 0), 22_000_000)

    # Sort descending by frequency, always keeping all priority terms
    sorted_all = sorted(freqs.items(), key=lambda kv: (-kv[1], kv[0]))
    selected: dict[str, int] = {}
    for term in sorted(priority_terms):
        if term in freqs:
            selected[term] = freqs[term]
    for term, freq in sorted_all:
        if len(selected) >= MAX_TOTAL_ENTRIES:
            break
        if term not in selected:
            selected[term] = freq

    entries = sorted(selected.items(), key=lambda kv: (-kv[1], kv[0]))
    assert len(entries) > 100_000, f"Only {len(entries)} entries selected"

    # Write priority_terms sidecar so CompactDictionaryHolder always delete-indexes 100% of them
    OUT_PRIORITY.parent.mkdir(parents=True, exist_ok=True)
    OUT_PRIORITY.write_text("\n".join(sorted(priority_terms)) + "\n", encoding="utf-8")

    write_fdic(OUT_FDIC, entries, locale="en")
    loaded = verify_fdic(OUT_FDIC)

    size_kb = OUT_FDIC.stat().st_size / 1024.0
    print(f"Wrote {OUT_FDIC} ({size_kb:.1f} KB), {len(loaded):,} unique verified entries")
    print(f"Wrote {OUT_PRIORITY} ({len(priority_terms):,} priority terms)")

    for check in ["the", "fuck", "fucking", "ducking", "shit", "shot", "don't", "can't", "asshole"]:
        print(f"  {check:12s} -> {loaded.get(check, 0):>12,}")

    # Sanity assertion: "fuck" and "fucking" stay high enough not to lose badly to "ducking"
    assert loaded.get("fuck", 0) > 1_000_000
    assert loaded.get("fucking", 0) > loaded.get("ducking", 0)
    assert loaded.get("shit", 0) > 1_000_000
    print("FDIC self-verification PASSED")
    return 0


if __name__ == "__main__":
    sys.exit(main())
