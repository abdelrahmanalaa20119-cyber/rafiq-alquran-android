#!/usr/bin/env python3
"""Build and verify the bundled Mushaf page-pack manifest.

The manifest is the machine-readable description of the 604 page images that ship inside the APK:
edition, format, DPI, per-page dimensions, byte size and SHA-256. Tests compare the packaged images
against it, so a truncated, renamed, or re-compressed page cannot reach a build unnoticed.

Usage:
    python3 tools/mushaf/build_page_pack_manifest.py            # write the manifest
    python3 tools/mushaf/build_page_pack_manifest.py --check    # verify it is up to date
    python3 tools/mushaf/build_page_pack_manifest.py --decode   # also decode every page with Pillow

Exit codes: 0 ok, 1 mismatch/broken pack, 2 usage error.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import struct
import sys
from pathlib import Path

PAGE_COUNT = 604
FORMAT = "webp"
DPI = 300
EDITION = "kfgqpc:1441:hafs"

OFFICIAL_ARCHIVE = "1441-mushaf-hafs-ai.zip"
OFFICIAL_ARCHIVE_BYTES = 443_825_492
OFFICIAL_ARCHIVE_SHA256 = "c2fa8d93a7c4f689b58eb32756e1ae56cd1b7ce4826f63e09723be8b092224fb"
MIRROR_ARCHIVE = "1441-AI-hafs.zip"
MIRROR_ARCHIVE_BYTES = 466_430_736
MIRROR_ARCHIVE_SHA256 = "280c5d71ca16aaeeb3a343be1b92c76fa6df71d0671e202c026fde12402d9eef"

REPO_ROOT = Path(__file__).resolve().parents[2]
DEFAULT_PAGES = REPO_ROOT / "app/src/main/assets/mushaf/kfgqpc-1441-hafs/pages"
DEFAULT_OUT = REPO_ROOT / "app/src/main/assets/mushaf/kfgqpc-1441-hafs/manifest.json"


def fail(message: str) -> "NoReturn":
    print(f"error: {message}", file=sys.stderr)
    raise SystemExit(1)


def webp_dimensions(data: bytes) -> tuple[int, int]:
    """Return (width, height) of a WebP file by reading its header, without decoding pixels."""
    if len(data) < 30 or data[0:4] != b"RIFF" or data[8:12] != b"WEBP":
        fail("not a WebP file")
    fourcc = data[12:16]
    if fourcc == b"VP8X":
        # Extended format: 3-byte little-endian canvas size minus one.
        w = 1 + int.from_bytes(data[24:27], "little")
        h = 1 + int.from_bytes(data[27:30], "little")
        return w, h
    if fourcc == b"VP8L":
        # Lossless: 14-bit width-1, 14-bit height-1 packed after the 0x2F signature at byte 20.
        if data[20] != 0x2F:
            fail("bad VP8L signature")
        bits = int.from_bytes(data[21:25], "little")
        w = 1 + (bits & 0x3FFF)
        h = 1 + ((bits >> 14) & 0x3FFF)
        return w, h
    if fourcc == b"VP8 ":
        # Lossy: 16-bit dimensions inside the frame header after the start code.
        start = data.find(b"\x9d\x01\x2a", 20)
        if start < 0:
            fail("bad VP8 start code")
        w, h = struct.unpack("<HH", data[start + 3 : start + 7])
        return w & 0x3FFF, h & 0x3FFF
    fail(f"unsupported WebP chunk {fourcc!r}")


def build(pages_dir: Path, decode: bool) -> dict:
    if not pages_dir.is_dir():
        fail(f"pages directory not found: {pages_dir}")

    files = sorted(pages_dir.glob(f"*.{FORMAT}"))
    expected = [f"{page:03d}.{FORMAT}" for page in range(1, PAGE_COUNT + 1)]
    actual = [path.name for path in files]
    if actual != expected:
        missing = sorted(set(expected) - set(actual))
        extra = sorted(set(actual) - set(expected))
        fail(f"page set mismatch: {len(actual)} files; missing={missing[:5]} extra={extra[:5]}")

    pillow = None
    if decode:
        try:
            from PIL import Image  # type: ignore
        except ImportError:
            fail("--decode requires Pillow (pip install pillow)")
        pillow = Image

    entries = []
    width = height = None
    total_bytes = 0
    for page, path in enumerate(files, start=1):
        data = path.read_bytes()
        w, h = webp_dimensions(data)
        if width is None:
            width, height = w, h
        elif (w, h) != (width, height):
            fail(f"page {page} is {w}x{h}, expected {width}x{height}")
        if decode:
            with pillow.open(path) as image:
                image.load()
                if image.size != (w, h):
                    fail(f"page {page} decoded to {image.size}, header says {(w, h)}")
        total_bytes += len(data)
        entries.append(
            {
                "page": page,
                "file": path.name,
                "width": w,
                "height": h,
                "bytes": len(data),
                "sha256": hashlib.sha256(data).hexdigest(),
            }
        )

    return {
        "edition": EDITION,
        "format": FORMAT,
        "compression": "lossless",
        "riwayah": "Hafs 'an Asim",
        "dpi": DPI,
        "width": width,
        "height": height,
        "pageCount": PAGE_COUNT,
        "totalBytes": total_bytes,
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
                "note": "All 604 Illustrator pages are byte-identical to the official archive.",
            },
            "render": "pdftoppm -r 300 -png then cwebp -lossless -m 6 -metadata none",
        },
        "pages": entries,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--pages-dir", type=Path, default=DEFAULT_PAGES)
    parser.add_argument("--out", type=Path, default=DEFAULT_OUT)
    parser.add_argument("--check", action="store_true", help="fail if the manifest is out of date")
    parser.add_argument("--decode", action="store_true", help="decode every page with Pillow")
    args = parser.parse_args()

    manifest = build(args.pages_dir, args.decode)
    text = json.dumps(manifest, ensure_ascii=False, indent=2) + "\n"

    if args.check:
        if not args.out.is_file():
            fail(f"manifest missing: {args.out}")
        existing = args.out.read_text(encoding="utf-8")
        if existing != text:
            fail("manifest is out of date; regenerate with build_page_pack_manifest.py")
        print(
            f"manifest OK: {manifest['pageCount']} pages, {manifest['width']}x{manifest['height']}, "
            f"{manifest['totalBytes']} bytes"
        )
        return 0

    args.out.write_text(text, encoding="utf-8")
    print(
        f"wrote {args.out} ({manifest['pageCount']} pages, {manifest['width']}x{manifest['height']}, "
        f"{manifest['totalBytes']} bytes)"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
