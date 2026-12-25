#!/usr/bin/env python3
"""Builds the KFGQPC 1441 Hafs page index from an audited ayah-to-page mapping.

The King Fahd Complex artwork ships as outligned Illustrator vectors: the .ai pages carry no
extractable text and no fonts, so a page's ayah identities cannot be read from the archive without
OCR. This tool therefore consumes an *audited* per-page ayah mapping of that exact artwork
(quran-ws/quran-svg, `mushafs/hafs/kfqc/json`, CC BY 4.0, attribution waived in products), and
refuses to write anything unless the mapping satisfies every invariant below. It never invents an
ayah: a broken input exits non-zero and writes nothing.

The output is the deterministic page index that ships in
`app/src/main/assets/mushaf/kfgqpc-1441-hafs-pages.json`. It is a partition of the corpus by
"which page does this ayah begin on", which is exactly what a page-image reader needs, and it is
kept strictly separate from the Tanzil metadata page numbering (see QuranContent).

Usage:
  tools/mushaf/build_kfgqpc_page_index.py \
      --quran-svg-json <dir with 001.json..604.json from mushafs/hafs/kfqc/json> \
      --metadata app/src/main/assets/quran/quran-data.xml \
      --out app/src/main/assets/mushaf/kfgqpc-1441-hafs-pages.json

Requires: Python 3 only (no third-party packages).
"""
import argparse
import hashlib
import json
import os
import re
import sys

EDITIONS = "kfgqpc:1441:hafs"
PAGE_COUNT = 604
AYAH_COUNT = 6236
SURAH_COUNT = 114

# Verified facts about the two containers of the official archive (see
# tools/mushaf/KFGQPC_1441_HAFS.md). The official direct download and the quran.ws / quran-svg
# mirror hold byte-identical 604 pages; only the container differs (folder name and compression),
# so the archive-level hashes differ while the artwork is the same.
OFFICIAL_ARCHIVE = "1441-mushaf-hafs-ai.zip"
OFFICIAL_ARCHIVE_BYTES = 443825492
OFFICIAL_ARCHIVE_SHA256 = "c2fa8d93a7c4f689b58eb32756e1ae56cd1b7ce4826f63e09723be8b092224fb"
MIRROR_ARCHIVE = "1441-AI-hafs.zip"
MIRROR_ARCHIVE_BYTES = 466430736
MIRROR_ARCHIVE_SHA256 = "280c5d71ca16aaeeb3a343be1b92c76fa6df71d0671e202c026fde12402d9eef"
PAGE_FILES_IDENTICAL = True
SOURCE_PUBLISHER = "King Fahd Glorious Qur'an Printing Complex (KFGQPC)"
SOURCE_URL = "https://qurancomplex.gov.sa/mushaf-printing"

# The mapping layer this index is derived from, pinned to a commit for reproducibility.
MAPPING_REPO = "quran-ws/quran-svg"
MAPPING_COMMIT = "ad3dfc17a2853635e3ed566ebce9f6d3cad8d478"
MAPPING_PATH = "mushafs/hafs/kfqc/json"
MAPPING_LICENSE = "CC BY 4.0 (attribution waived when used inside a product)"

# Boundaries the printed edition is expected to break differently from Tanzil. They are asserted
# here as a guard on the input mapping, not used to patch it.
EXPECTED_PAGE_145_FIRST = (6, 131)
EXPECTED_PAGE_591_FIRST = (86, 1)
EXPECTED_PAGE_591_LAST = (87, 10)


def load_surah_ayah_counts(metadata_path):
    text = open(metadata_path, encoding="utf-8").read()
    counts = [(int(i), int(a)) for i, a in re.findall(r'<sura index="(\d+)" ayas="(\d+)"', text)]
    if len(counts) != SURAH_COUNT:
        fail("expected %d surahs in %s, found %d" % (SURAH_COUNT, metadata_path, len(counts)))
    if [i for i, _ in counts] != list(range(1, SURAH_COUNT + 1)):
        fail("surah indices in the metadata are not 1..%d" % SURAH_COUNT)
    if sum(a for _, a in counts) != AYAH_COUNT:
        fail("metadata ayah total is %d, expected %d" % (sum(a for _, a in counts), AYAH_COUNT))
    return counts


def canonical_order(surah_counts):
    order = []
    for surah, count in surah_counts:
        order.extend((surah, ayah) for ayah in range(1, count + 1))
    return order


def fail(message):
    print("ERROR: " + message, file=sys.stderr)
    sys.exit(2)


def read_pages(json_dir):
    pages = {}
    for page in range(1, PAGE_COUNT + 1):
        path = os.path.join(json_dir, "%03d.json" % page)
        if not os.path.isfile(path):
            fail("missing page file %s" % path)
        entries = json.load(open(path, encoding="utf-8"))
        refs = [(int(e["surahNumber"]), int(e["ayahNumber"])) for e in entries]
        if not refs:
            fail("page %d has no ayahs" % page)
        if refs != sorted(refs):
            fail("page %d ayahs are not in canonical order" % page)
        pages[page] = refs
    return pages


def build_index(pages, canonical):
    """Derives the per-page partition and refuses any inconsistency."""
    canonical_set = set(canonical)

    # Each page's owned ayahs are those that begin on it, i.e. that did not appear on the page
    # before. For this edition that is every ayah listed, but the definition is general.
    starts_by_page = {}
    continues = {}
    for page in range(1, PAGE_COUNT + 1):
        refs = pages[page]
        previous = set(pages[page - 1]) if page > 1 else set()
        continuing = [ref for ref in refs if ref in previous]
        starts = [ref for ref in refs if ref not in previous]
        if not starts:
            fail("page %d has no ayah that begins on it" % page)
        if len(continuing) > 1:
            fail("page %d continues more than one ayah from the previous page" % page)
        starts_by_page[page] = starts
        continues[page] = bool(continuing)

    # The start sets, concatenated, must equal the whole corpus exactly and once.
    concatenated = [ref for page in range(1, PAGE_COUNT + 1) for ref in starts_by_page[page]]
    if len(concatenated) != AYAH_COUNT:
        fail("start ayahs total %d, expected %d" % (len(concatenated), AYAH_COUNT))
    if len(set(concatenated)) != AYAH_COUNT:
        fail("the page index repeats an ayah")
    missing = [ref for ref in canonical if ref not in set(concatenated)]
    if missing:
        fail("the page index is missing ayahs, first: %s" % (missing[:5],))
    if concatenated != canonical:
        for position, (got, want) in enumerate(zip(concatenated, canonical)):
            if got != want:
                fail("page order diverges from the corpus at #%d: %s != %s" % (position, got, want))
        fail("the page index is not in canonical order")

    confirmed = set()
    pages_out = []
    for page in range(1, PAGE_COUNT + 1):
        starts = starts_by_page[page]
        first, last = starts[0], starts[-1]
        surah_starts = [ref for ref in starts if ref[1] == 1 and ref != first]
        for ref in starts:
            confirmed.add(ref)
        pages_out.append({
            "page": page,
            "first": [first[0], first[1]],
            "last": [last[0], last[1]],
            "count": len(starts),
            "continuesFromPreviousPage": continues[page],
            "surahTransitions": [[s[0], s[1]] for s in surah_starts],
        })

    if confirmed != canonical_set:
        fail("internal error: confirmed set != corpus")
    return pages_out


def assert_known_boundaries(pages_out):
    by_page = {p["page"]: p for p in pages_out}
    checks = [
        ("page 1 begins at 1:1", by_page[1]["first"], [1, 1]),
        ("page 2 begins at 2:1", by_page[2]["first"], [2, 1]),
        ("page 3 begins at 2:6", by_page[3]["first"], [2, 6]),
        ("page 145 begins at 6:131", by_page[145]["first"], list(EXPECTED_PAGE_145_FIRST)),
        ("page 591 begins at 86:1", by_page[591]["first"], list(EXPECTED_PAGE_591_FIRST)),
        ("page 591 ends at 87:10", by_page[591]["last"], list(EXPECTED_PAGE_591_LAST)),
        ("page 591 crosses 86->87", [s for s in by_page[591]["surahTransitions"]], [[87, 1]]),
        ("page 604 begins at 112:1", by_page[604]["first"], [112, 1]),
        ("page 604 ends at 114:6", by_page[604]["last"], [114, 6]),
    ]
    for label, got, want in checks:
        if got != want:
            fail("%s: got %s, expected %s" % (label, got, want))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--quran-svg-json", required=True)
    parser.add_argument("--metadata", required=True)
    parser.add_argument("--out", required=True)
    parser.add_argument("--check", action="store_true",
                        help="fail if the file on disk differs from what would be written")
    args = parser.parse_args()

    surah_counts = load_surah_ayah_counts(args.metadata)
    pages = read_pages(args.quran_svg_json)
    pages_out = build_index(pages, canonical_order(surah_counts))
    assert_known_boundaries(pages_out)

    document = {
        "edition": EDITIONS,
        "riwayah": "Hafs 'an Asim",
        "publisher": SOURCE_PUBLISHER,
        "sourceUrl": SOURCE_URL,
        "pageCount": PAGE_COUNT,
        "ayahCount": AYAH_COUNT,
        "source": {
            "official": {
                "archive": OFFICIAL_ARCHIVE,
                "bytes": OFFICIAL_ARCHIVE_BYTES,
                "sha256": OFFICIAL_ARCHIVE_SHA256,
            },
            "mirror": {
                "archive": MIRROR_ARCHIVE,
                "bytes": MIRROR_ARCHIVE_BYTES,
                "sha256": MIRROR_ARCHIVE_SHA256,
            },
            "pageFilesIdentical": PAGE_FILES_IDENTICAL,
            "note": (
                "Two containers of the same 604 pages; all 604 .ai files are byte-identical "
                "(verified). assets/quran/SOURCE.txt's C2FA8D93 is the official direct download."
            ),
            "mappingRepo": MAPPING_REPO,
            "mappingCommit": MAPPING_COMMIT,
            "mappingPath": MAPPING_PATH,
            "mappingLicense": MAPPING_LICENSE,
        },
        "pages": pages_out,
    }
    text = json.dumps(document, ensure_ascii=False, indent=1, sort_keys=False) + "\n"

    if args.check:
        existing = open(args.out, encoding="utf-8").read() if os.path.isfile(args.out) else ""
        if existing != text:
            fail("%s is out of date; re-run without --check" % args.out)
        print("index is up to date: %s" % args.out)
        return

    os.makedirs(os.path.dirname(args.out), exist_ok=True)
    with open(args.out, "w", encoding="utf-8", newline="\n") as handle:
        handle.write(text)
    digest = hashlib.sha256(text.encode("utf-8")).hexdigest()
    print("wrote %s (%d pages, %d ayahs, sha256 %s)" % (args.out, PAGE_COUNT, AYAH_COUNT, digest))


if __name__ == "__main__":
    main()
