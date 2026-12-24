# AGENTS.md

Repository knowledge for agents working on Rafiq Al-Quran. Keep it short and factual.

## Toolchain

The container does not have a JDK or Android SDK preinstalled. A working setup:

```bash
# JDK 21 -> /opt/jdk21, Android SDK -> /opt/android-sdk (platform 37, build-tools 37.0.0)
export JAVA_HOME=/opt/jdk21 ANDROID_HOME=/opt/android-sdk PATH=/opt/jdk21/bin:$PATH
```

## Build and test

```bash
./gradlew clean assembleDebug
./gradlew testDebugUnitTest --rerun-tasks      # 167 tests, JUnit 4 + Robolectric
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

## Mushaf pipeline

`tools/mushaf/render_mushaf_pages.sh --archive <zip> --out-dir <dir> --jobs N` is resumable
(skips existing pages) and writes a build record. `tools/mushaf/validate_pages.py` needs
pillow+numpy+scipy and compares medallion counts with the metadata. Output must never be committed
to the repository.

## Content that is not bundled

Mushaf rasters (raster-derivative permission open), the KFGQPC Hafs font (EULA silent on APK
embedding) and Quran Foundation audio (no raw API content in public repos). Amiri under OFL is the
bundled font. Do not add any of them without written permission recorded in
`assets/quran/SOURCE.txt`.
