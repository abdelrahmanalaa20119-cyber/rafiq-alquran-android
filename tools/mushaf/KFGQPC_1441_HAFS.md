# KFGQPC 1441 Hafs — page index provenance, licensing and validation

This document records how the KFGQPC 1441 Hafs page index
(`app/src/main/assets/mushaf/kfgqpc-1441-hafs-pages.json`) was produced, what was and was not
verified, and the licensing that applies. It separates **verified facts** from **estimates** and
**unresolved issues**. Quranic data integrity takes priority over completeness: anything not proven
below is flagged, never filled in.

## 1. Official source: two containers of one edition

The 1441 Hafs Madinah Mushaf (`المصحف الرقمي — الملفات المصدرية`, the Digital Mushaf master files) is
published by the King Fahd Glorious Qur'an Printing Complex (KFGQPC), `https://qurancomplex.gov.sa/mushaf-printing`.
It is distributed as **604 Adobe Illustrator pages**, `001___Hafs39__DM.ai` … `604___Hafs39__DM.ai`.
Two containers of it exist; both were downloaded and hashed locally (`sha256sum`):

| Container | File | Size (bytes) | SHA-256 |
|---|---|---|---|
| **Official direct download** | `1441-mushaf-hafs-ai.zip` | **443,825,492** | `c2fa8d93a7c4f689b58eb32756e1ae56cd1b7ce4826f63e09723be8b092224fb` |
| **quran.ws / quran-svg mirror** | `1441-AI-hafs.zip` | **466,430,736** | `280c5d71ca16aaeeb3a343be1b92c76fa6df71d0671e202c026fde12402d9eef` |

- Official URL: `https://qurancomplex.gov.sa/files/downloads/1441-mushaf-hafs-ai.zip` (folder
  `1441-mushaf-hafs-ai/`). This is the `C2FA8D93…` value already recorded in
  `app/src/main/assets/quran/SOURCE.txt` and pinned by `tools/mushaf/render_mushaf_pages.sh`.
- Mirror URL: `https://cdn.quran.ws/KFGQPC/resources/dm/1441-ai-hafs/1441-AI-hafs.zip` (Arabic folder
  `1441 مصحف حفص-إليستريتور/`). Its metadata records the same 466,430,736 bytes / `280c5d71…`, which
  matches the `quran-ws/quran-svg` `docs/PROVENANCE.md`.

### 1.1 The archive "discrepancy" is resolved: packaging, not artwork

Both hashes are **correct**; they are two different containers of the same 604 pages. Verified by
extracting both archives and comparing every page file:

- Both archives contain exactly **604** `.ai` entries with identical filenames.
- **All 604 page files are byte-identical**: 604/604 have the same SHA-256, 604/604 the same size,
  and the summed `.ai` bytes are identical (`768,981,578` each, delta 0). Missing/extra/different
  pages: **none**.
- The only differences are container-level: the folder name (ASCII `1441-mushaf-hafs-ai/` vs the
  Arabic mirror folder) and the compression/central-directory metadata, which change the archive hash
  and size but not one byte of any page.

Consequences:

- `assets/quran/SOURCE.txt`'s `C2FA8D93…` is **not wrong** — it is the official direct download. It
  must not be changed. This supersedes the Phase 4E.0 note that wrongly called it unreproducible
  (that investigation had hashed the mirror, not the official download).
- `tools/mushaf/render_mushaf_pages.sh` is **correct** for the official archive: it pins `C2FA8D93…`
  and the folder `1441-mushaf-hafs-ai/`, both of which match the official download. It was run
  successfully in this phase (see §5, §8).

## 2. External metadata investigation — `quran-ws/quran-svg`

Inspected at commit `ad3dfc17a2853635e3ed566ebce9f6d3cad8d478`:
`NOTICE.md`, `docs/PROVENANCE.md`, `docs/FORMAT.md`, `tools/README.md`, `LICENSE`.

- `docs/PROVENANCE.md` ties `mushafs/hafs/kfqc` to `1441-AI-hafs.zip` (466,430,736 B, `280c5d71…`)
  — the **mirror** container. Because the mirror's 604 pages are byte-identical to the official
  download's (§1.1), the mapping applies equally to both.
- Each page in `mushafs/hafs/kfqc/json/NNN.json` lists the ayahs on that page with
  `surahNumber`/`ayahNumber` and an `x`/`y` anchor and hit `polygon`. The identities come from the
  polygons' own attributes; their audit checks those against a known counting system.

### 2.1 What is reused, what is independently validated

- **Reused (as a candidate, not as trusted data):** only the per-page ayah *identity* list, i.e.
  which `(surah, ayah)` each page carries. This is the one thing the official `.ai` cannot give
  without OCR — the pages are outlined vectors with no text layer and no fonts.
- **Independently validated here (never assumed):**
  1. **Coverage and order.** The concatenation of per-page ayah starts equals the canonical
     `(surah, ayah)` sequence from `quran-data.xml` exactly: 6,236 ayahs, no gap, no duplicate, in
     order (`build_kfgqpc_page_index.py` refuses to write otherwise).
  2. **Page count.** Exactly 604 pages, numbered 1–604, each with at least one ayah start.
  3. **Known boundary discrepancies against the artwork itself.** Pages 145, 591 and 604 were
     rendered from the official archive and inspected (see §4).
  4. **Per-page ayah counts against the printed artwork for all 604 pages, reproducibly.** The green
     ayah-end medallions were counted on every rendered page by
     `tools/mushaf/validate_kfgqpc_pages.py` and compared with the index's per-page count:
     **604/604 pages match, detected total 6,236 = 6,236** (see §8). This is independent count
     corroboration from the actual artwork; it proves counts, not identity.

### 2.2 Licensing and attribution

- **Page artwork** (the `.ai` vectors and any raster derivative): KFGQPC terms. The Complex grants
  free use "in websites, software, and other similar intermediates" worldwide; the only restriction
  concerns printing physical muṣḥafs inside Saudi Arabia or importing them for commercial sale.
  Verbatim terms are reproduced in `quran-ws/quran-svg/LICENSE` (Arabic governs) and summarised in
  its `NOTICE.md` §2.1. This project **does not claim endorsement or official approval** of the app.
- **Metadata / polygon layer** (the ayah→page mapping reused here): CC BY 4.0 by Quran.ws, with
  attribution **waived when used inside a product**. Attribution (see below) is retained here
  because we republish the derived boundary facts as data in this repository.
- **This project's derived index** (the `(page → first/last ayah, count, transitions)` partition) is
  an original transformation of those facts and is licensed with the project.

Suggested attribution, as requested by `quran-ws/quran-svg/LICENSE`:

```
Page boundaries derived from quran-ws/quran-svg (mushafs/hafs/kfqc, commit ad3dfc17) by Quran.ws,
licensed CC BY 4.0. Artwork: King Fahd Glorious Qur'an Printing Complex (1441H, Hafs).
```

## 3. Page index model and mapping semantics

- **Identity** is always the canonical `QuranReference(surah, ayah)`. No global ordinals are stored.
- **Ownership.** Each page *owns* the ayahs that **begin** on it. The 604 pages' owned sets form a
  partition of all 6,236 ayahs, in canonical order.
- **Fields per page:** `page`, `first` (first ayah beginning on the page), `last` (last ayah on the
  page), `count` (#ayahs beginning here), `continuesFromPreviousPage`, `surahTransitions`.
- **Continuations.** The Madinah mushaf ends every page on an ayah boundary, so this edition has
  **no** ayah split across a page break; `continuesFromPreviousPage` is `false` on all 604 pages.
  The field exists so a future edition that does split an ayah is represented, not guessed.
- **Surah transitions.** `surahTransitions` lists surah-initial ayahs (ayah 1) that begin *inside* a
  page after its first ayah. 54 pages carry at least one (some three short surahs; 64 transitions in
  total). Page 591 carries `[87:1]`; page 604 carries `[113:1, 114:1]`.
- **Corpus-aware lookup.** `KfgqpcPageIndex.pageOf(content, reference)` resolves the reference's
  ordinal in `QuranContent` **before** picking a page, so a nonexistent verse (for example `86:18`,
  past the end of a page that spans `86:1–87:10`, or `112:5`, past Al-Ikhlas) returns `null` and is
  never assigned to a page. The same guarantee holds for `MadinahPage.beginsOnPage(content, ref)`.
  There is deliberately no corpus-unaware overload.
- **Separation from Tanzil.** `KfgqpcPageIndex` is a distinct type from `TanzilMetadataPage`; the app
  must use `KfgqpcPageIndex.pageOf(...)` for 1441 page images and
  `QuranContent.tanzilMetadataPageOf(...)` only for Tanzil's Medina page numbering. The two disagree
  on 33 of 604 pages (e.g. `6:131` is Tanzil page 144 but KFGQPC page 145; Tanzil page 591 runs to
  `87:15` where KFGQPC page 591 ends at `87:10`).

## 4. Validation results (verified)

| Check | Result |
|---|---|
| Pages | 604, numbered 1–604 |
| Ayah coverage | 6,236 / 6,236, no gap, no duplicate, canonical order |
| `first`/`last`/`count` consistency | every page tiles the corpus; `Σ count = 6,236` |
| Continuations | 0 (no ayah split across a page break) |
| Surah openings | all 114 are a page start or a listed transition |
| Page 1 | `1:1`–`1:7` |
| Page 2 | `2:1`–`2:5` |
| Page 3 | `2:6`–`2:16` |
| Page 145 | `6:131`–`6:137` (begins at `6:131`, unlike Tanzil page 144) |
| Page 591 | `86:1`–`87:10`, transition `[87:1]` (unlike Tanzil, which runs to `87:15`) |
| Page 604 | `112:1`–`114:6`, transitions `[113:1, 114:1]` |
| Invalid-reference rejection | `86:18`, `112:5`, `aya > surah end`, out-of-range surah/ayah → `null` |
| Per-page medallion counts vs artwork (reproducible) | 604 / 604 pages match; total 6,236 (§8) |
| Rendered & visually inspected pages | 1, 2, 3, 145, 591, 604 |

These are asserted by `KfgqpcPageIndexTest` (coverage, order, boundaries, separation, invalid
references, fail-closed parsing) and by the generator's own guards.

## 5. Rendering from the official archive

The official `.ai` pages are PDF-compatible; each renders at 300 DPI to 1595 × 2280 px and at 200 DPI
to 1063 × 1520 px. The official `tools/mushaf/render_mushaf_pages.sh` is **correct** for the official
download: its pinned hash (`C2FA8D93…`) and folder (`1441-mushaf-hafs-ai/`) both match
`1441-mushaf-hafs-ai.zip`, which it verifies before rendering. It was run in this phase against the
official download (see §8 for how the pages used by the validator were produced).

- Lossless WebP sizes at 300 DPI: page 1 ≈ 56 KB, page 2 ≈ 65 KB, dense text pages ≈ 193–257 KB
  (24-page even sample: mean ≈ 226 KB, median ≈ 226 KB).
- **Estimated full pack (estimate, not measured end-to-end): ≈ 133 MB for 604 pages** at 300 DPI.
- Android feasibility: a single page is ~1600 × 2280 px ≈ 3.6 M px ≈ 14 MB as ARGB_8888 decoded; a
  page reader must decode one or two pages at a time, not preload the pack. The raster pack is **not**
  added to the APK or repository in this phase (permission to redistribute raster derivatives inside
  the APK is still not recorded in `SOURCE.txt`).

Visual inspection found: crisp Arabic glyphs; clear diacritics and Quranic marks (4× zoom legible);
correct page margins/proportions; the ornate opening pages 1–2 on their smaller frame; surah-title
cartouches, juz/hizb marginal markers and printed page numbers intact. No OCR was used for identity.

## 6. Not bundled in this phase

- Raster page pack (see §5).
- The KFGQPC Hafs font (EULA silent on APK embedding).
- The complete visual Mushaf reader (deliberately out of scope).

## 7. Reproducing the index

```sh
git clone --depth 1 --filter=blob:none --sparse https://github.com/quran-ws/quran-svg.git /tmp/qsvg
cd /tmp/qsvg && git sparse-checkout set --skip-checks mushafs/hafs/kfqc/json
cd -
python3 tools/mushaf/build_kfgqpc_page_index.py \
  --quran-svg-json /tmp/qsvg/mushafs/hafs/kfqc/json \
  --metadata app/src/main/assets/quran/quran-data.xml \
  --out app/src/main/assets/mushaf/kfgqpc-1441-hafs-pages.json
# verify the committed file is current:
python3 tools/mushaf/build_kfgqpc_page_index.py ... --check
```

If a full sparse clone is slow, the 604 mapping files can be fetched individually from the pinned
commit:

```sh
BASE=https://raw.githubusercontent.com/quran-ws/quran-svg/ad3dfc17a2853635e3ed566ebce9f6d3cad8d478/mushafs/hafs/kfqc/json
mkdir -p /tmp/qsvg-json
seq -w 1 604 | xargs -P 12 -I{} curl -sSL "$BASE/{}.json" -o /tmp/qsvg-json/{}.json
```

## 8. Reproducible medallion validation (KFGQPC)

`tools/mushaf/validate_kfgqpc_pages.py` is the reproducible check of the printed page counts. It:

- reads the generated index (`--index`) and the per-page count it claims;
- reads rendered page images from a directory (`--pages-dir`, `page-NNN.png|webp`);
- detects green ayah-end medallions with documented, deterministic thresholds (calibrated at 200 DPI;
  area thresholds scale with image width so any DPI validates);
- compares detected medallions with the index's count for **all 604 pages**;
- reports missing images and detection errors as failures (a missing page is never a pass);
- writes a machine-readable report with per-page expected/detected/status, and records the index
  SHA-256, the optional source-archive SHA-256 and each page image's SHA-256.

It corroborates page **counts**; it does **not** identify verse text (that identity is asserted by
`KfgqpcPageIndexTest`). It does not change the existing Tanzil validator (`validate_pages.py`).

Reproduce against the official archive:

```sh
# official tool: verifies C2FA8D93… then renders (lossless WebP at the requested DPI)
tools/mushaf/render_mushaf_pages.sh --archive 1441-mushaf-hafs-ai.zip --out-dir /tmp/kfqc/rendered --dpi 200 --jobs 4

# or, equivalently and faster for counting, render PNGs with the same pdftoppm step at 200 DPI:
mkdir -p /tmp/kfqc/pages
(cd /tmp/kfqc/rendered/src/1441-mushaf-hafs-ai && seq -w 1 604 | xargs -P 8 -I{} \
   pdftoppm -r 200 -png -singlefile "{}___Hafs39__DM.ai" /tmp/kfqc/pages/page-{})

python3 tools/mushaf/validate_kfgqpc_pages.py \
  --index app/src/main/assets/mushaf/kfgqpc-1441-hafs-pages.json \
  --pages-dir /tmp/kfqc/pages \
  --report /tmp/kfqc/medallion-report.json \
  --archive 1441-mushaf-hafs-ai.zip
```

Result on the official archive (`1441-mushaf-hafs-ai.zip`, `C2FA8D93…`; index `9be998a9…`):

```
pages expected: 604
matched:        604
mismatched:     0
missing:        0
errors:         0
ayah totals:    expected 6236, detected 6236
```

A control run with one page present and 603 missing reports `missing: 603` and exits non-zero,
confirming the check is fail-closed. Rendered images and reports are **not** committed.
