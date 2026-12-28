# AGENTS.md

Repository knowledge for agents working on Rafiq Al-Quran. Keep it short and factual.

## Toolchain

The container does not have a JDK or Android SDK preinstalled, and a container reset wipes them.
A working setup:

```bash
sudo apt-get install -y openjdk-21-jdk-headless          # -> /usr/lib/jvm/java-21-openjdk-amd64
# command-line tools -> /opt/android-sdk/cmdline-tools/latest (unzip with python3: no unzip binary)
sdkmanager --sdk_root=/opt/android-sdk "platform-tools" "platforms;android-37.2" "build-tools;37.0.0"
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ANDROID_HOME=/opt/android-sdk
export PATH=$JAVA_HOME/bin:/opt/android-sdk/cmdline-tools/latest/bin:$PATH
```

The platform package is `platforms;android-37.2`, not `platforms;android-37`; the older
`cmdline-tools` build cannot see it at all. There is no `/dev/kvm` here, so no emulator runs: the
instrumented suite compiles but cannot be executed.

## Build and test

```bash
./gradlew clean assembleDebug
./gradlew testDebugUnitTest --rerun-tasks      # whole JVM suite, JUnit 4 + Robolectric
./gradlew lintDebug                            # currently 0 errors, 1 pre-existing warning
./gradlew assembleDebugAndroidTest
```

`testOptions.unitTests.isIncludeAndroidResources = true`, so unit tests can read `assets/` and the
exported Room schema at `app/schemas/...` (working directory is the module directory).

## Quran content invariants

These are load-bearing; the tests enforce them.

- **Parsing is fail-closed.** `QuranXmlParsers` verifies every hardening feature it sets and
  refuses to parse when a control cannot be installed or does not read back. `runCatching { setFeature }`
  was the original defect: it let the parser continue with a control silently missing.
- **Never normalise, trim or reorder Quran text.** The Tanzil text is not NFC-normalised (5,748 of
  6,236 verses are not), so `Normalizer.normalize(...)` or a hand-typed Arabic literal silently
  changes the text. Assert with codepoints (`'\u0628'`), never with a pasted Arabic string.
- The text, metadata and font hashes are pinned in `QuranSourceIntegrityTest`. If they fail, the
  assets were replaced — do not update the hash to make the test pass.
- `QuranContent` must hand out `Collections.unmodifiableList` copies. Kotlin `List` is read-only
  only at compile time; an `ArrayList` cast can mutate it.
- Basmala is display-only (`SurahOpening`): never an ayah, never numbered, never counted.
- Boundaries (pages, juz, quarters, manzils, rukus, sajdahs) come from the metadata and must tile
  the corpus; the loader rejects anything else. Do not hardcode them.
- The Quran is never written to Room. `UserDataSchemaUnchangedTest` guards the Phase 3 schema.

## Reading experience (Phase 4C)

- One `RafiqContainer` (`RafiqContainerProvider`) owns the database, the repositories and the parsed
  corpus. Never build a second `RafiqDatabase` or a second `QuranContentRepository`: the corpus takes
  ~1 s to parse and is cached per instance.
- `QuranReadingSession` is the whole reading workflow with no Compose types, so it is unit-tested
  against the real corpus and a real in-memory Room database (`QuranReadingSessionTest`).
- Positions are stored as `contentSourceId = QuranCanonical.CONTENT_SOURCE_ID`,
  `locationType = "ayah"`, `locationId = "surah:ayah"` via `AyahLocation`. Decode **and** validate
  against the loaded corpus before navigating; an unresolvable record is kept, never rewritten.
- Progress is written once the list settles (`snapshotFlow` + `collectLatest` + delay), not per frame.
- Navigation is a `rememberSaveable` route enum plus `BackHandler`. No Navigation Compose dependency:
  adding one for three screens would buy nothing.
- All interface text lives in `res/values/strings.xml`; `AppResourcesTest` enforces the keys.
- **Gold has two roles.** `secondary` (#B59659) is decorative only: 2.38:1 on sand, 2.07:1 on the
  sand-deep badge, so it may fill shapes but never carry text. `tertiary` is the readable gold
  (`GoldInk` #74591F light, `MutedGoldSoft` dark) and is what every gold glyph uses. `RafiqContrastTest`
  measures both schemes and fails if a text pair drops below AA.
- Navigation lives in `QuranNavigationState`, a plain value class with a `listSaver`. The reader
  returns to whichever screen opened it, so a bookmark goes back to the bookmark list while a surah
  opened from the index goes home. Keep both paths covered by `QuranNavigationStateTest`.
- Search folds Arabic-Indic and Persian digits onto ASCII (`normalizeDigits`) for the query only;
  displayed names are never rewritten.
- Icons are local vector drawables (`ic_bookmark_*`, `ic_arrow_back` with `autoMirrored`).
  `material-icons-core` is not on the classpath, so `Icons.Filled.*` will not compile.
- The reader renders ayahs from `QuranContentRepository` only, with `openingOf(surah)` for the
  display-only Basmala. No page images: there is still no verified 1441 page map.

## Two page systems: Tanzil metadata vs KFGQPC 1441

`tanzilMetadataPageOf()` and `QuranMetadata.pages` (type `TanzilMetadataPage`) answer only for
Tanzil's Medina-mushaf numbering. There is no `pageOf()` on purpose: a bare name invites a future
reader to index KFGQPC 1441 images with Tanzil boundaries.

Rendering all 604 pages and counting ayah medallions: 571 pages match Tanzil's spans, 33 differ, and
the corpus reconciles exactly (6,236 = 6,236). Matching counts prove verse *counts*, not verse
*identity* — a one-verse boundary shift keeps both pages' counts equal. The 1441 edition breaks pages
at different verses (its page 591 holds 86:1–87:10; Tanzil's holds 86:1–87:15).

Rules:

- `QuranReference(surah, ayah)` is the only canonical position.
- A KFGQPC page reader needs a separate `KFGQPC_1441_HAFS` map, verified against the printed
  edition itself, never inferred from medallion counts.
- Never edit the Tanzil metadata to imitate KFGQPC pages.

### KFGQPC 1441 Hafs page index (Phase 4E)

The 1441 page partition now exists: `KfgqpcPageIndex`, loaded from
`assets/mushaf/kfgqpc-1441-hafs-pages.json`. It partitions all 6,236 ayahs by "which printed page the
ayah begins on" across 604 pages, as `QuranReference(surah, ayah)` only. It is a different type from
`TanzilMetadataPage` on purpose; use `KfgqpcPageIndex.pageOf(content, reference)` for 1441 page
images and never `tanzilMetadataPageOf(...)`. `pageOf` is corpus-aware: it resolves the reference's
ordinal in `QuranContent` first, so a nonexistent verse (e.g. 86:18 or 112:5, past a surah's end)
returns null and can never be assigned to a page. There is no corpus-unaware overload.

- A page carries: `first`=first ayah beginning on it, `last`=last ayah on it, `count`=ayahs beginning
  here, `surahTransitions`=surah-initial ayahs that start inside the page after `first`. Every page
  ends on an ayah boundary, so `continuesFromPreviousPage` is false on all 604 pages.
- Known boundaries: page 145 begins at 6:131; page 591 holds 86:1–87:10; page 604 holds 112–114.
- The index is generated by `tools/mushaf/build_kfgqpc_page_index.py` from an audited per-page ayah
  mapping of the official artwork (`quran-ws/quran-svg`, pinned commit). The `.ai` pages have no
  text layer, so identity cannot come from them without OCR; the generator refuses to write unless
  the mapping covers the corpus exactly. Regenerate with `--check` to confirm it is current.
- `KfgqpcPageIndexTest` pins the asset hash and asserts coverage, boundary values, separation from
  Tanzil, invalid-reference rejection, and fail-closed parsing. If it fails, the index is wrong — do
  not edit the expectation.
- Provenance, licensing and the archive hashes are in `tools/mushaf/KFGQPC_1441_HAFS.md`. The two
  containers of this edition (official download `1441-mushaf-hafs-ai.zip`, `C2FA8D93…`, 443,825,492 B;
  quran.ws mirror `1441-AI-hafs.zip`, `280c5d71…`, 466,430,736 B) hold **byte-identical 604 pages**
  (all 604 `.ai` files match by SHA-256); only packaging differs. `SOURCE.txt`'s `C2FA8D93…` is the
  official direct download and is correct.

## Mushaf pipeline

`tools/mushaf/render_mushaf_pages.sh --archive <zip> --out-dir <dir> --jobs N` is resumable
(skips existing pages) and writes a build record. It pins the official `C2FA8D93…` archive and the
`1441-mushaf-hafs-ai/` folder, so pass it the official download. `tools/mushaf/validate_pages.py`
compares medallion counts with the Tanzil metadata. `tools/mushaf/validate_kfgqpc_pages.py` is the
reproducible KFGQPC check: it reads the generated index and a directory of rendered pages, detects
ayah-end medallions, and writes a per-page report (fail-closed: a missing page is a failure). Output
(rendered images and reports) must never be committed to the repository.

## Content that is not bundled

Quran Foundation audio (no raw API content in public repos) and the KFGQPC Hafs font (EULA silent on
APK embedding) are not bundled. Amiri under OFL is the bundled font. **Exception:** the project owner
explicitly approved bundling the 604 KFGQPC 1441 Hafs page rasters for a fully offline Mushaf (Phase
4E.1); their provenance, hashes and rendering are recorded in `tools/mushaf/PAGE_PACK.md`.
`assets/quran/SOURCE.txt` is left unchanged because it pins the *text* source hashes.

## Reading navigation

`QuranNavigator` owns all movement: surah adjacency, juz starts from the 30 published juz spans,
quarter starts from the 240 hizb quarters, and hizb starts as every fourth quarter. No verse
boundary is written in code; the tests assert against `QuranContent.metadata`, so a hardcoded
layout fails.

`QuranNavigationState` carries the reader position and where back returns. `readerTo` keeps the
origin, `goTo` keeps it inside the reader and otherwise enters from home. The reader records a
position immediately on a real navigation and again once scrolling settles; a restored
configuration change records nothing, so rotation cannot overwrite a real position with the
surah's first ayah.


## Bundled Mushaf reader (Phase 4E.1)

The 604 KFGQPC 1441 Hafs page images ship inside the APK as lossless WebP under
`assets/mushaf/kfgqpc-1441-hafs/pages/001.webp`…`604.webp`, described by
`assets/mushaf/kfgqpc-1441-hafs/manifest.json`. Provenance and regeneration are in
`tools/mushaf/PAGE_PACK.md`; `tools/mushaf/build_page_pack_manifest.py --check --decode` verifies the
pack. Reading never uses the network, external storage, or a download.

`MushafPageAssets` owns page↔asset rules, `MushafPageRepository` loads the page index and manifest,
and `MushafPages.ayahsOf` resolves the ayahs a printed page owns. The reader
(`ui/quran/mushaf/MushafReaderScreen`) offers a right-to-left horizontal pager and a vertical lazy
list, pinch-zoom to 4×, and a landscape two-page spread that degrades to a single page when narrow.
Ayah text is a separate sheet from the KFGQPC page index; it never overlays OCR text on the image.

The reader integrates with `QuranScreen.Mushaf`/`QuranNavigationState.openMushaf`; an ayah opened
from the Mushaf returns to the Mushaf. `MushafImageLoader` keeps a byte-bounded LRU and samples
decoded pages near the display width, so all 604 pages are never decoded at once. Reading mode and
last page persist in the existing settings DataStore (`mushaf_reading_mode`, `mushaf_last_page`);
no Room schema or user-data format changes.
