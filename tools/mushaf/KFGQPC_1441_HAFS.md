# KFGQPC 1441 Hafs — page index provenance, licensing and validation

This document records how the KFGQPC 1441 Hafs page index
(`app/src/main/assets/mushaf/kfgqpc-1441-hafs-pages.json`) was produced, what was and was not
verified, and the licensing that applies. It separates **verified facts** from **estimates** and
**unresolved issues**. Quranic data integrity takes priority over completeness: anything not proven
below is flagged, never filled in.

## 1. Official source

- Publisher: King Fahd Glorious Qur'an Printing Complex (KFGQPC), `https://qurancomplex.gov.sa/mushaf-printing`.
- Archive: `1441-AI-hafs.zip`, the *المصحف الرقمي — الملفات المصدرية* (Digital Mushaf master files).
- Size: **466,430,736 bytes** (444.82 MB).
- Contents: exactly **604** Adobe Illustrator pages, `001___Hafs39__DM.ai` … `604___Hafs39__DM.ai`,
  inside a single Arabic-named folder `1441 مصحف حفص-إليستريتور/`.
- Verified SHA-256 of the downloaded archive (computed locally with `sha256sum`):

  ```
  280c5d71ca16aaeeb3a343be1b92c76fa6df71d0671e202c026fde12402d9eef
  ```

  The download was taken from the KFGQPC mirror maintained by `quran-ws/kfgqpc-resources`
  (`https://cdn.quran.ws/KFGQPC/resources/dm/1441-ai-hafs/1441-AI-hafs.zip`), whose own metadata
  records the same 466,430,736 bytes and the same SHA-256.

### 1.1 Hash discrepancy (UNRESOLVED — needs a maintainer decision)

`app/src/main/assets/quran/SOURCE.txt` and `tools/mushaf/render_mushaf_pages.sh` both record a
**different** hash for this edition:

```
C2FA8D93A7C4F689B58EB32756E1AE56CD1B7CE4826F63E09723BE8B092224FB
```

The real official `1441-AI-hafs.zip` hashes to `280c5d71…`, not `C2FA8D93…`. Two independent
records (the downloaded bytes and the mirror's metadata) agree on `280c5d71…`, so `C2FA8D93…` is
**not reproducible** against the actual archive. It most likely refers to a differently-packaged
bundle: `render_mushaf_pages.sh` also expects an ASCII folder `1441-mushaf-hafs-ai/`, whereas the
real archive uses the Arabic folder above, so the tool cannot render the real archive as written.
No substitute was made: `SOURCE.txt` was left untouched, and this note records the discrepancy
instead of silently overwriting a recorded hash. **Action for the maintainer:** confirm which
packaging `C2FA8D93…` came from, then either correct `SOURCE.txt` or record where that bundle lives.

## 2. External metadata investigation — `quran-ws/quran-svg`

Inspected at commit `ad3dfc17a2853635e3ed566ebce9f6d3cad8d478`:
`NOTICE.md`, `docs/PROVENANCE.md`, `docs/FORMAT.md`, `tools/README.md`, `LICENSE`.

- `docs/PROVENANCE.md` ties `mushafs/hafs/kfqc` to the source archive `1441-AI-hafs.zip`
  (466,430,736 B) with SHA-256 `280c5d71…`. **This matches the verified official hash above**, i.e.
  the same bytes we downloaded. (Their `docs/PROVENANCE.md` does not mention `C2FA8D93…` at all.)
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
  4. **Per-page ayah counts against the printed artwork for all 604 pages.** The green ayah-end
     medallions were counted on every rendered page and compared with the index's per-page count:
     **604/604 pages match, detected total 6,236 = 6,236.** This is independent count corroboration
     from the actual artwork (it proves counts, not identity).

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
  page after its first ayah. 54 pages carry at least one (some three short surahs). Page 591 carries
  `[87:1]`; page 604 carries `[113:1, 114:1]`.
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
| Page 1 | `1:1`–`1:7` |
| Page 2 | `2:1`–`2:5` |
| Page 3 | `2:6`–`2:16` |
| Page 145 | `6:131`–`6:137` (begins at `6:131`, unlike Tanzil page 144) |
| Page 591 | `86:1`–`87:10`, transition `[87:1]` (unlike Tanzil, which runs to `87:15`) |
| Page 604 | `112:1`–`114:6`, transitions `[113:1, 114:1]` |
| Per-page medallion counts vs artwork | 604 / 604 pages match; total 6,236 |
| Rendered & visually inspected pages | 1, 2, 3, 145, 591, 604 |

These are asserted by `KfgqpcPageIndexTest` (coverage, order, boundaries, separation, fail-closed
parsing) and by the generator's own guards.

## 5. Sample rendering and feasibility

The official `.ai` pages are PDF-compatible; each renders at 300 DPI to 1595 × 2280 px.

The existing `tools/mushaf/render_mushaf_pages.sh` was inspected first. As written it **cannot**
process the real archive: it pins `C2FA8D93…` (§1.1) and expects an ASCII folder
`1441-mushaf-hafs-ai/`. It was therefore **not** used; an equivalent renderer (PyMuPDF) read the same
verified official archive directly. This is a defect to fix in a later phase, not a source change.

- Lossless WebP (Pillow, `lossless=True`, `method=6`) sizes at 300 DPI: page 1 ≈ 56 KB, page 2 ≈ 65 KB,
  dense text pages ≈ 193–257 KB (24-page even sample: mean ≈ 226 KB, median ≈ 226 KB).
- **Estimated full pack (estimate, not measured end-to-end): ≈ 133 MB for 604 pages** at 300 DPI.
- Per-page render+encode ≈ 4.7 s single-core → ≈ 48 min single-core, ≈ 12 min on 4 cores.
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
