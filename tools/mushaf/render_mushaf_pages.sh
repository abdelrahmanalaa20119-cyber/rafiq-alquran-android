#!/usr/bin/env bash
# Renders the King Fahd Complex 1441 Hafs Madinah Mushaf vectors to lossless WebP.
#
# The output is a raster derivative of the published vector artwork. It is NOT part of the
# application: the Complex permits free use of the vectors in computer programs, but written
# confirmation for redistributing pre-rendered raster derivatives inside the APK has not been
# obtained. Never write the output into the repository.
#
# Usage:
#   tools/mushaf/render_mushaf_pages.sh --archive <1441-mushaf-hafs-ai.zip> --out-dir <dir>
#
# Requires: poppler-utils (pdftoppm), webp (cwebp), unzip, sha256sum.
set -euo pipefail

ARCHIVE=""
OUT_DIR=""
EXPECTED_SHA256="C2FA8D93A7C4F689B58EB32756E1AE56CD1B7CE4826F63E09723BE8B092224FB"
PAGE_COUNT=604
DPI=300
JOBS=1

while [ $# -gt 0 ]; do
    case "$1" in
        --archive) ARCHIVE="$2"; shift 2 ;;
        --out-dir) OUT_DIR="$2"; shift 2 ;;
        --dpi) DPI="$2"; shift 2 ;;
        --jobs) JOBS="$2"; shift 2 ;;
        *) echo "unknown argument: $1" >&2; exit 2 ;;
    esac
done

[ -n "$ARCHIVE" ] && [ -n "$OUT_DIR" ] || { echo "usage: $0 --archive <zip> --out-dir <dir>" >&2; exit 2; }
[ -f "$ARCHIVE" ] || { echo "archive not found: $ARCHIVE" >&2; exit 2; }

actual_sha="$(sha256sum "$ARCHIVE" | cut -d' ' -f1 | tr 'a-f' 'A-F')"
if [ "$actual_sha" != "$EXPECTED_SHA256" ]; then
    echo "archive checksum mismatch: $actual_sha != $EXPECTED_SHA256" >&2
    exit 3
fi
echo "archive sha256 OK: $actual_sha"

mkdir -p "$OUT_DIR/src" "$OUT_DIR/pages"
unzip -oq "$ARCHIVE" -d "$OUT_DIR/src"

pages=$(find "$OUT_DIR/src" -name '*.ai' | wc -l)
if [ "$pages" -ne "$PAGE_COUNT" ]; then
    echo "expected $PAGE_COUNT pages, found $pages" >&2
    exit 4
fi

{
    echo "# Mushaf raster build record"
    echo "archive_sha256=$EXPECTED_SHA256"
    echo "pages=$PAGE_COUNT"
    echo "dpi=$DPI"
    echo "jobs=$JOBS"
    echo "pdftoppm=$(pdftoppm -v 2>&1 | head -1)"
    echo "cwebp=$(cwebp -version 2>&1 | head -1)"
    echo "render_command=pdftoppm -r $DPI -png -singlefile <page>.ai <page>"
    echo "encode_command=cwebp -lossless -z 9 -mt -quiet <page>.png -o <page>.webp"
} > "$OUT_DIR/build-record.txt"

render_page() {
    local n="$1"
    [ -s "$OUT_DIR/pages/page-$n.webp" ] && return 0
    local src="$OUT_DIR/src/1441-mushaf-hafs-ai/${n}___Hafs39__DM.ai"
    [ -f "$src" ] || { echo "missing page $n" >&2; return 5; }
    pdftoppm -r "$DPI" -png -singlefile "$src" "$OUT_DIR/pages/page-$n" || return 5
    cwebp -lossless -z 9 -mt -quiet "$OUT_DIR/pages/page-$n.png" -o "$OUT_DIR/pages/page-$n.webp" || return 5
    rm -f "$OUT_DIR/pages/page-$n.png"
}
export -f render_page
export OUT_DIR DPI
seq -w 1 "$PAGE_COUNT" | xargs -P "$JOBS" -I{} bash -c 'render_page {}'

( cd "$OUT_DIR/pages" && sha256sum page-*.webp > "$OUT_DIR/manifest-sha256.txt" )
echo "rendered $PAGE_COUNT pages to $OUT_DIR/pages"
