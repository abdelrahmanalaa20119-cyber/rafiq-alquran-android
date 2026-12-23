#!/usr/bin/env python3
"""Validates rendered Mushaf pages against the published Tanzil page metadata.

For every page it counts the ayah-end medallions drawn in the artwork and compares that count with
the number of verses the metadata assigns to the page. A mismatch means either the page mapping is
wrong or the detection failed, so every discrepancy is reported with its numbers and must be
inspected by hand.

Requires: pillow, numpy, scipy.
Usage:
  tools/mushaf/validate_pages.py --pages-dir <dir> --metadata <quran-data.xml> [--report out.json]
"""
import argparse
import json
import os
import re
import sys

import numpy as np
from PIL import Image
from scipy import ndimage

GREEN_MIN_RATIO = 25          # green must dominate red and blue by this much
MEDALLION_MIN_AREA = 900      # calibrated at 300 DPI on pages 1, 2, 300 and 604
MEDALLION_MAX_AREA = 9000
MEDALLION_MIN_FILL = 0.55     # area / bounding-box area, a medallion is roughly circular
MEDALLION_MAX_ASPECT = 1.6


def load_page_spans(metadata_path):
    """Returns the number of verses on each page, derived from consecutive page starts."""
    text = open(metadata_path, encoding="utf-8").read()
    surah_start = {}
    for index, start in re.findall(r'<sura index="(\d+)"[^>]*start="(\d+)"', text):
        surah_start[int(index)] = int(start)
    pages = [(int(s), int(a)) for s, a in re.findall(r'<page index="\d+" sura="(\d+)" aya="(\d+)"', text)]
    ordinals = [surah_start[s] + a for s, a in pages]
    counts = [b - a for a, b in zip(ordinals, ordinals[1:])]
    counts.append(6236 - ordinals[-1] + 1)
    return pages, ordinals, counts


def count_medallions(path):
    image = Image.open(path).convert("RGB")
    pixels = np.asarray(image).astype(np.int16)
    red, green, blue = pixels[..., 0], pixels[..., 1], pixels[..., 2]
    mask = (green > 150) & (green < 245) & (green - red > GREEN_MIN_RATIO) & (green - blue > GREEN_MIN_RATIO)
    labels, total = ndimage.label(mask)
    medallions = 0
    rejected = []
    for index, box in enumerate(ndimage.find_objects(labels), start=1):
        if box is None:
            continue
        height = box[0].stop - box[0].start
        width = box[1].stop - box[1].start
        area = int((labels[box] == index).sum())
        if area < MEDALLION_MIN_AREA or area > MEDALLION_MAX_AREA:
            rejected.append({"area": area, "width": int(width), "height": int(height)})
            continue
        fill = area / float(width * height)
        aspect = max(width, height) / float(min(width, height))
        if fill < MEDALLION_MIN_FILL or aspect > MEDALLION_MAX_ASPECT:
            rejected.append({"area": area, "width": int(width), "height": int(height), "fill": round(fill, 2)})
            continue
        medallions += 1
    return medallions, total, rejected


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--pages-dir", required=True)
    parser.add_argument("--metadata", required=True)
    parser.add_argument("--report", default=None)
    args = parser.parse_args()

    pages, ordinals, expected_counts = load_page_spans(args.metadata)
    results = []
    mismatches = []
    for number in range(1, len(pages) + 1):
        path = os.path.join(args.pages_dir, "page-%03d.webp" % number)
        if not os.path.isfile(path):
            results.append({"page": number, "status": "missing"})
            mismatches.append({"page": number, "reason": "missing file"})
            continue
        detected, components, rejected = count_medallions(path)
        expected = expected_counts[number - 1]
        status = "ok" if detected == expected else "mismatch"
        results.append({
            "page": number,
            "expected": expected,
            "detected": detected,
            "green_components": components,
            "status": status,
            "rejected_components": rejected[:6],
        })
        if status != "ok":
            mismatches.append({"page": number, "expected": expected, "detected": detected})

    summary = {
        "pages_checked": len(results),
        "matched": sum(1 for r in results if r.get("status") == "ok"),
        "mismatched": len(mismatches),
        "mismatches": mismatches,
        "pages": results,
    }
    if args.report:
        with open(args.report, "w", encoding="utf-8") as handle:
            json.dump(summary, handle, ensure_ascii=False, indent=1)
    print("pages checked: %d" % summary["pages_checked"])
    print("matched:       %d" % summary["matched"])
    print("mismatched:    %d" % summary["mismatched"])
    for mismatch in mismatches[:20]:
        print("  page %(page)s: %(reason)s" % {"page": mismatch["page"], "reason": mismatch.get("reason") or
              "expected %d medallions, detected %d" % (mismatch["expected"], mismatch["detected"])})
    return 0 if summary["mismatched"] == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
