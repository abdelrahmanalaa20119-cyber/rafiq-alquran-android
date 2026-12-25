#!/usr/bin/env python3
"""Validates the generated KFGQPC 1441 Hafs page index against rendered page images.

For every one of the 604 pages it counts the green ayah-end medallions drawn in the rendered
artwork of the *same* edition the index describes, and compares that count with the page's ayah
count from the KFGQPC index (not the Tanzil metadata — that is the separate, non-reproducible check
`validate_pages.py` performs).

What this proves, and what it does not:
  - It proves the printed page carries exactly as many ayah-end marks as the index claims ayahs on
    that page, for all 604 pages. A mismatch means the index or the artwork disagree.
  - It does NOT identify verse text. A count match corroborates the page's ayah count; it is not
    proof that a given ayah sits on a given page. Identity comes from the audited per-page mapping
    and the Kotlin `KfgqpcPageIndexTest`, never from this count.

It is fail-closed: a missing page image, an unreadable image or a detection error is reported as a
failure and makes the process exit non-zero. A missing page is never treated as a pass.

Requires: pillow, numpy, scipy.
Usage:
  tools/mushaf/validate_kfgqpc_pages.py \
      --index app/src/main/assets/mushaf/kfgqpc-1441-hafs-pages.json \
      --pages-dir /tmp/kfqc/pages \
      --report /tmp/kfqc/medallion-report.json \
      [--archive /tmp/kfqc/official.zip]
"""
import argparse
import datetime
import hashlib
import json
import os
import sys

import numpy as np
from PIL import Image
from scipy import ndimage

# Detection is calibrated on the KFGQPC 1441 artwork rendered at 200 DPI (~1063 px wide). Area
# thresholds scale with (width / REFERENCE_WIDTH)**2 so the same configuration validates any DPI,
# while the green-dominance and shape tests are resolution independent.
REFERENCE_WIDTH = 1063
GREEN_MIN = 140           # green channel lower bound
GREEN_MAX = 250           # green channel upper bound
GREEN_DOMINANCE = 18      # green must exceed red and blue by this much
REF_MIN_AREA = 150        # medallion area at the reference width, in square pixels
REF_MAX_AREA = 6000
MIN_FILL = 0.42           # area / bounding-box area; a medallion is roughly disc shaped
MAX_ASPECT = 2.3          # bounding-box long/short side

IMAGE_CANDIDATES = ("page-%03d.webp", "page-%03d.png", "%03d.webp", "%03d.png", "%03d.jpg", "%03d.jpeg")


def sha256_file(path):
    digest = hashlib.sha256()
    with open(path, "rb") as handle:
        for chunk in iter(lambda: handle.read(1 << 20), b""):
            digest.update(chunk)
    return digest.hexdigest()


def load_expected_counts(index_path):
    document = json.load(open(index_path, encoding="utf-8"))
    edition = document.get("edition")
    pages = document.get("pages")
    if not isinstance(pages, list) or not pages:
        raise SystemExit("index has no pages: %s" % index_path)
    expected = {}
    for entry in pages:
        expected[int(entry["page"])] = int(entry["count"])
    return edition, expected


def find_image(pages_dir, page):
    for template in IMAGE_CANDIDATES:
        path = os.path.join(pages_dir, template % page)
        if os.path.isfile(path):
            return path
    return None


def count_medallions(path):
    image = Image.open(path).convert("RGB")
    pixels = np.asarray(image).astype(np.int16)
    height, width = pixels.shape[0], pixels.shape[1]
    scale = (width / float(REFERENCE_WIDTH)) ** 2
    min_area = REF_MIN_AREA * scale
    max_area = REF_MAX_AREA * scale

    red, green, blue = pixels[..., 0], pixels[..., 1], pixels[..., 2]
    mask = (
        (green > GREEN_MIN) & (green < GREEN_MAX)
        & (green - red > GREEN_DOMINANCE) & (green - blue > GREEN_DOMINANCE)
    )
    labels, components = ndimage.label(mask)
    medallions = 0
    rejected = 0
    for index, box in enumerate(ndimage.find_objects(labels), start=1):
        if box is None:
            continue
        box_height = box[0].stop - box[0].start
        box_width = box[1].stop - box[1].start
        area = int((labels[box] == index).sum())
        if area < min_area or area > max_area:
            rejected += 1
            continue
        fill = area / float(box_width * box_height)
        aspect = max(box_width, box_height) / float(min(box_width, box_height))
        if fill < MIN_FILL or aspect > MAX_ASPECT:
            rejected += 1
            continue
        medallions += 1
    return medallions, components, rejected, (width, height)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--index", required=True, help="generated KFGQPC page index JSON")
    parser.add_argument("--pages-dir", required=True, help="directory of rendered page images")
    parser.add_argument("--report", default=None, help="write the machine-readable report here")
    parser.add_argument("--archive", default=None, help="optional source archive to hash and record")
    args = parser.parse_args()

    edition, expected_by_page = load_expected_counts(args.index)
    expected_pages = sorted(expected_by_page)
    if expected_pages != list(range(1, len(expected_pages) + 1)):
        raise SystemExit("index pages are not 1..N: %s" % expected_pages[:3])

    index_sha = sha256_file(args.index)
    archive_info = None
    if args.archive:
        if not os.path.isfile(args.archive):
            raise SystemExit("archive not found: %s" % args.archive)
        archive_info = {
            "path": os.path.abspath(args.archive),
            "bytes": os.path.getsize(args.archive),
            "sha256": sha256_file(args.archive),
        }

    results = []
    matched = mismatched = missing = errors = 0
    problems = []
    for page in expected_pages:
        expected = expected_by_page[page]
        path = find_image(args.pages_dir, page)
        if path is None:
            missing += 1
            results.append({"page": page, "expected": expected, "detected": None, "status": "missing"})
            problems.append({"page": page, "reason": "missing image"})
            continue
        try:
            detected, components, rejected, size = count_medallions(path)
        except Exception as error:  # unreadable / decode failure must not pass silently
            errors += 1
            results.append({"page": page, "expected": expected, "detected": None, "status": "error",
                            "error": str(error)})
            problems.append({"page": page, "reason": "detection error: %s" % error})
            continue
        status = "ok" if detected == expected else "mismatch"
        if status == "ok":
            matched += 1
        else:
            mismatched += 1
            problems.append({"page": page, "reason": "expected %d, detected %d" % (expected, detected)})
        results.append({
            "page": page,
            "expected": expected,
            "detected": detected,
            "status": status,
            "green_components": components,
            "rejected_components": rejected,
            "image": {"path": os.path.abspath(path), "sha256": sha256_file(path), "width": size[0], "height": size[1]},
        })

    summary = {
        "pages_expected": len(expected_pages),
        "present": matched + mismatched,
        "matched": matched,
        "mismatched": mismatched,
        "missing": missing,
        "errors": errors,
        "expected_ayah_total": sum(expected_by_page.values()),
        "detected_ayah_total": sum(r["detected"] for r in results if r["detected"] is not None),
    }
    report = {
        "generated_utc": datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "edition": edition,
        "disclaimer": (
            "Medallion counts corroborate per-page ayah counts of the KFGQPC 1441 edition; "
            "they do not identify verse text. Identity is asserted by KfgqpcPageIndexTest."
        ),
        "index": {"path": os.path.abspath(args.index), "sha256": index_sha, "pages": len(expected_pages)},
        "archive": archive_info,
        "thresholds": {
            "reference_width": REFERENCE_WIDTH,
            "green_min": GREEN_MIN, "green_max": GREEN_MAX, "green_dominance": GREEN_DOMINANCE,
            "ref_min_area": REF_MIN_AREA, "ref_max_area": REF_MAX_AREA,
            "min_fill": MIN_FILL, "max_aspect": MAX_ASPECT,
        },
        "summary": summary,
        "problems": problems,
        "pages": results,
    }

    if args.report:
        with open(args.report, "w", encoding="utf-8") as handle:
            json.dump(report, handle, ensure_ascii=False, indent=1)

    print("edition:        %s" % edition)
    print("index sha256:   %s" % index_sha)
    if archive_info:
        print("archive sha256: %s (%d bytes)" % (archive_info["sha256"], archive_info["bytes"]))
    print("pages expected: %d" % summary["pages_expected"])
    print("matched:        %d" % matched)
    print("mismatched:     %d" % mismatched)
    print("missing:        %d" % missing)
    print("errors:         %d" % errors)
    print("ayah totals:    expected %d, detected %d" % (summary["expected_ayah_total"], summary["detected_ayah_total"]))
    for problem in problems[:20]:
        print("  page %(page)s: %(reason)s" % problem)

    all_ok = (missing == 0 and errors == 0 and mismatched == 0 and matched == len(expected_pages))
    return 0 if all_ok else 1


if __name__ == "__main__":
    sys.exit(main())
