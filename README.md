# rafiq-alquran-android

Rafiq Al-Quran (رفيق القرآن) – A premium Islamic Android application for Quran reading, prayer times, Adhkar, daily worship, Islamic learning, and Ramadan tools. Built with Kotlin and Jetpack Compose.

## Project status

**Phase 4C — first Quran reading experience.**

The app now opens on a Quran home screen, lists all 114 surahs, reads any surah as its real ayahs,
bookmarks individual ayahs and resumes from the last saved position. Everything it shows comes from
the canonical Tanzil Uthmani text and metadata packaged in Phase 4B, read through
`QuranContentRepository`; positions and bookmarks live in the Phase 3 Room schema.

Still absent: mushaf page images, search, tafsir, audio, prayer times, notifications, accounts and
sync.

## Technology stack

| Area | Choice |
| --- | --- |
| Language | Kotlin 2.5.0 |
| UI | Jetpack Compose (BOM 2026.12.00) with Material 3 |
| Build | Gradle 9.6.0 (Kotlin DSL) with Android Gradle Plugin 9.5.3 |
| Versions | Gradle Version Catalog in `gradle/libs.versions.toml` |
| Java toolchain | Java 17 bytecode |
| Local database | Room 2.8.5 with KSP 2.3.16 |
| Preferences | DataStore Preferences 1.3.0 |
| Modules | Single application module `:app` |

Kotlin is compiled through AGP's built-in Kotlin support, so the
`org.jetbrains.kotlin.android` plugin is intentionally not applied.

### Gradle JVM versus app bytecode

App bytecode targets Java 17 (`compileOptions` and Kotlin `jvmTarget`). Local unit tests run under
Robolectric 4.18.1, whose Android 37 sandbox requires a **Java 21** JVM, so run Gradle with JDK 21.
Both requirements are independent: JDK 21 executes the build, the produced classes stay at Java 17.

## SDK levels

| Setting | Value |
| --- | --- |
| `minSdk` | 26 |
| `compileSdk` | 37 (minor 2) |
| `targetSdk` | 37 |

Minimum supported Android version: **Android 8.0 (API 26)**.

## Module structure

```text
.
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   ├── schemas/                       # exported Room schema JSON (version controlled)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/rafiqalquran/
│       │   │   ├── MainActivity.kt            # builds the startup coordinator before any UI
│       │   │   ├── RafiqApp.kt                # root, gated by startup recovery
│       │   │   ├── data/
│       │   │   │   ├── DataResult.kt          # DataResult + DataError taxonomy
│       │   │   │   ├── backup/                # encrypted backup + encrypted restore journal
│       │   │   │   ├── local/                 # Room database, entities, DAOs
│       │   │   │   ├── preferences/           # DataStore settings
│       │   │   │   ├── quran/                 # read-only canonical Quran content
│       │   │   │   └── repository/            # repositories over DAOs and DataStore
│       │   │   ├── startup/                   # startup recovery state machine
│       │   │   └── ui/
│       │   │       ├── quran/                 # home, surah reader, bookmarks, reading session
│       │   │       ├── startup/               # startup gate screens
│       │   │       └── theme/
│       │   ├── assets/
│       │   │   ├── quran/                     # uthmani.xml, quran-data.xml, SOURCE.txt
│       │   │   └── fonts/                     # AmiriQuran.ttf + its OFL licence
│       │   └── res/
│       │       └── xml/                       # backup / transfer exclusion rules
│       ├── test/         # local unit tests (JUnit 4 + Robolectric)
│       └── androidTest/  # Compose UI tests and on-device persistence test
├── tools/
│   └── mushaf/                                # reproducible Mushaf raster pipeline (output stays outside the repo)
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

## Local data layer

### What is stored

| Table | Purpose | Uniqueness |
| --- | --- | --- |
| `reading_progress` | Current position per content source | one row per `content_source_id` |
| `bookmarks` | User bookmarks | unique `(content_source_id, location_type, location_id)` |
| `favorites` | User favourites | unique `(content_source_id, target_type, target_id)` |
| `user_notes` | User notes | several notes per target are allowed |
| `activity_completion` | Activities the user explicitly completed | unique `idempotency_key` |

`reading_progress`, `bookmarks`, `favorites` and `user_notes` store opaque strings for content
sources and locations. No Quran edition, surah, ayah or page numbering is encoded in the schema, so
the data layer works before any content source exists and cannot silently assume one.

`activity_completion` is append-only evidence. It records the real completion instant
(`completed_at_utc_millis`), the local calendar date and the time zone, and nothing derives streaks,
rewards or merit values from it. Opening the app is not recorded; only explicit activities are.

Settings live in DataStore (`rafiq_settings`, key `theme_mode`). Only non-relational preferences go
there; user content stays in Room.

### Schema versioning

The database is at schema version 1, which is the initial schema, so no migration ships yet. The
schema is exported to `app/schemas/` and is version controlled. `Room.databaseBuilder` is used
without `fallbackToDestructiveMigration`, so a missing migration fails loudly instead of deleting
user data. Any future version bump must add an explicit `Migration` plus a migration test.

### Repositories

`data/repository` wraps the DAOs and DataStore behind interfaces. Operations return
`DataResult<T>`; failures are one of `DataError.Storage`, `Validation`, `Conflict`, `Crypto`,
`Unsupported`, `ConfirmationRequired` or `JournalUnreadable`. Inputs are validated before they reach
SQLite, so callers never need to interpret `SQLiteConstraintException`.

## Quran content

The canonical Quran is served read-only from packaged assets. It is never stored in the user
database and has no write path: `QuranContentRepository` exposes only readers, and the lists it
hands out are unmodifiable copies.

### Sources

| Asset | Source | Version | SHA-256 |
| --- | --- | --- | --- |
| `assets/quran/uthmani.xml` | [Tanzil Project](https://tanzil.net/download/) | Uthmani 1.1 | `8c5aeae20363a98f6963720d29fce040ca8b56a8e75f8b564c257fce7f6d0417` |
| `assets/quran/quran-data.xml` | [Tanzil metadata](https://tanzil.net/docs/quran_metadata) | 1.0 | `8867c1d88191472adec9db694b3cd9f135b1a2ef580574d32cf888dcb22c5c7a` |
| `assets/fonts/AmiriQuran.ttf` | [Amiri 1.003](https://github.com/aliftype/amiri) | 1.003 | `e2a47644762d16bdfb6d33e0d8db8c6ff30beae84150ef5a705316bbd829455c` |

`assets/quran/SOURCE.txt` records the same information in-app, including the verbatim Tanzil
copyright block and the Amiri OFL licence, which is why the attribution stays available at runtime
without a licences screen.

Tanzil requires attribution and a link to `tanzil.net`, keeps the copyright notice in verbatim
copies, and forbids changing the text.

One discrepancy is recorded rather than resolved: the copyright block inside the downloaded file
reads `2007-2026`, the Tanzil text licence page shows `2007-2021`, and the release statement for this
text says Uthmani 1.1, February 2021. The file is an unmodified copy, so its notice stays as
published and its checksum is unchanged; `SOURCE.txt` records all three statements and marks written
clarification from Tanzil as a release follow-up. The app therefore never normalises, trims, reorders or
regenerates the text; `QuranTextIntegrityTest` compares every served verse against the raw bytes of
the published file. Amiri is used unmodified under the SIL Open Font License 1.1 (not subset, not
renamed).

### Model

- A verse is identified by `(surah, ayah)`. A global ordinal exists for performance but is derived
  and never the identity.
- Pages, juz, hizb quarters, manzils, rukus and sajdahs are derived from the published metadata;
  no boundary is hardcoded. The loader rejects any metadata whose spans do not tile the corpus
  exactly, so a lookup cannot point at a verse that does not exist.
- The Basmala is display-only. Surah 1 has none of its own because 1:1 *is* the Basmala, surah 9 has
  none at all, and every other surah gets the exact 1:1 text through `SurahOpening.Basmala`. It is
  never inserted into an ayah, never numbered and never counted in the 6,236 verses.

### Two different page-number systems

There are two unrelated 604-page systems, and the app currently knows only one of them.

| | Tanzil metadata pages | KFGQPC 1441 Hafs printed pages |
| --- | --- | --- |
| Source | the bundled `quran-data.xml` | the King Fahd Complex 1441 Hafs edition |
| In the app | `QuranMetadata.pages`, `tanzilMetadataPageOf()` | not present |
| Status | shipped, internally consistent, tested | not mapped |

The API names the system it answers: `QuranContent.tanzilMetadataPageOf(reference)` returns a
`TanzilMetadataPage`, and `QuranMetadata.pages` is documented as Tanzil's page starts. Nothing in
the code is called `pageOf`, because a bare `pageOf` invites exactly the mistake below.

The two systems do **not** agree. Rendering all 604 pages of the 1441 edition and counting the ayah
medallions in the artwork gave 571 pages with the same verse count as Tanzil's spans and 33 that
differ, while the corpus total reconciled exactly (6,236 medallions detected, 6,236 verses). The
differences are layout, not content: the edition's page 145 starts at 6:131 where Tanzil's starts at
6:132, and its page 591 holds 86:1-87:10 where Tanzil's holds 86:1-87:15.

What that measurement does and does not prove:

- It proves every page's *verse count* in the rendered edition.
- It does **not** prove verse *identity* on the 571 pages whose counts happen to match: a boundary
  shifted by one verse keeps the count identical on both pages it moves between.

Therefore `TanzilMetadataPage` must never be used to pick a KFGQPC page image. The rule is:

- `QuranReference(surah, ayah)` is the only canonical Quran position.
- A future KFGQPC page reader uses a separate, edition-specific map, `KFGQPC_1441_HAFS`, built from
  the edition itself and verified by reading the printed page boundaries, not by matching counts.
- Tanzil metadata is never edited to imitate KFGQPC pages, and page starts are never inferred from
  medallion counts.

`tools/mushaf/validate_pages.py --report` measures where the two systems disagree today.

### Deliberately not bundled

- **Mushaf page rasters.** The Complex permits free use of its vector artwork in computer programs
  worldwide, but written confirmation for redistributing pre-rendered raster derivatives inside the
  APK has not been obtained. `tools/mushaf/` contains the reproducible Poppler + cwebp pipeline and
  a validator, and both write outside the repository.
- **KFGQPC Hafs font.** Its embedded EULA grants free use, copying and distribution but does not
  name APK embedding; it stays out until the Complex confirms in writing.
- **Quran Foundation audio and Content Sync data.** Their terms forbid publishing raw API content in
  a public repository, and offline audio has conditions (user-initiated downloads, private storage,
  no re-export, attribution, sync at least every seven days) that belong to the audio phase.

## Reading experience

### Screens

| Screen | What it does |
| --- | --- |
| Quran home | Title, "continue reading" card (or a start-from-Al-Fatiha button), bookmark entry, local name filter (accepts Western, Arabic-Indic and Persian digits) and the index of all 114 surahs with their Arabic name, revelation type and ayah count |
| Surah reader | Surah name and metadata, the display-only Basmala where the policy calls for it, and one lazy item per ayah in the bundled Amiri Quran font, each with its number and a bookmark toggle |
| Bookmarks | Every saved ayah of this edition, opened at its exact verse, removable from the list |

Reading is continuous vertical scrolling. It is deliberately **not** the 604-page Madinah Mushaf
layout: no verified KFGQPC 1441 page map exists, so no page images and no page boundaries are shown.

### Colour and contrast

Gold serves two roles, because one value cannot do both jobs on a sand background:

| Token | Value (light) | Use | Contrast |
| --- | --- | --- | --- |
| `secondary` | `#B59659` | Decorative accent bar only | 2.38:1 on sand — never text |
| `tertiary` | `#74591F` | Surah numbers, ayah numbers, Basmala, bookmark icon | 5.57:1 on sand, 4.85:1 on the sand-deep badge |
| `onSurface` | `#292923` | Ayah text | 12.4:1 |

Dark theme keeps the soft gold `#D3B87E` for both roles (9.61:1 on the night surface). `RafiqContrastTest`
computes WCAG ratios from the shipped `ColorScheme` values, so a palette edit that breaks AA fails the build.

### Where the content comes from

Every verse, name, count, revelation type and Basmala is read from `QuranContentRepository` at
runtime; nothing is copied into Kotlin, Room or string resources. The reader calls
`QuranContent.openingOf(surah)` for the opening, which returns the Basmala taken verbatim from 1:1
and only for display. Surah 1 and surah 9 get no separate Basmala, and the Basmala is never counted
as a verse.

### Positions and bookmarks

| Value | Stored as |
| --- | --- |
| Content source | `quran:tanzil:uthmani:v1.1` (`QuranCanonical.CONTENT_SOURCE_ID`) |
| Location type | `ayah` |
| Location id | `surah:ayah`, encoded and decoded by `AyahLocation` |

A stored position is decoded and then checked against the loaded corpus before it is used. If it
cannot be resolved — a malformed value, another source, another location type, or a verse this
edition does not have — the app falls back to the top of the index and **keeps the record**; it never
rewrites user data to make it fit.

The reader writes the position of the first visible ayah once the list stops moving, and only when
that ayah differs from the last one written, so scrolling does not hammer the database. Bookmarks
reuse `BookmarkRepository`, whose unique index refuses duplicates.

### Navigation and state

Three screens, one `rememberSaveable` state object (`QuranNavigationState`) plus `BackHandler`: no
Navigation Compose dependency. The reader remembers which screen opened it, so back from a bookmark
returns to the bookmark list while back from a surah opened in the index returns home.
`QuranReadingSession` holds the reading workflow with no Compose types and is unit-tested against the
real corpus and a real in-memory Room database. The corpus is loaded off the main thread by
`QuranContentRepository` and cached in the shared `RafiqContainer`.

## Startup recovery

`MainActivity` builds a `StartupRecoveryCoordinator` before it composes any screen, and
`RafiqStartupGate` renders the feature surface only in `StartupState.Ready`:

| State | What the user sees |
| --- | --- |
| `Checking` | "جارٍ التحقق من سلامة بياناتك…" - no user data read |
| `Recovering` | "جارٍ إكمال استعادة سابقة لبياناتك…" - no user data read |
| `Ready` | the application surface |
| `Blocked` | an explicit error and a retry button; the journal is preserved |

Guarantees:

- A pending journal is detected on every start, before anything reads user data.
- Recovery runs as `NonCancellable`, so a screen teardown cannot abandon it halfway.
- A failed recovery blocks the app instead of continuing on possibly inconsistent data.
- An unexpected exception thrown by recovery is caught, turned into `Blocked(RecoveryFailed)` and
  never treated as success; fatal JVM errors are not caught, and `CancellationException` is
  rethrown so cancellation is never converted into a recovery failure.
- A blocked state is retryable; the next attempt, or the next launch, finishes the same journal.
- The journal is never deleted on failure, and an unreadable journal is reported, never ignored.

## Restore journal

The journal is the pre-restore snapshot that makes a restore reversible. It holds user notes and
other personal data, so it is encrypted and written atomically.

```text
magic "RFQJ" | format version (1) | nonce length (1) | nonce (12) | AES-GCM ciphertext
```

- Key: AES-256 in the **Android Keystore** (alias `rafiq_restore_journal_v1`), created on first use,
  never exported, not tied to user authentication so recovery can finish before the user unlocks.
- Nonce: fresh random 12 bytes for every write; the header is authenticated as additional data, so
  editing the format metadata invalidates the file.
- Location: `noBackupFilesDir/restore/`, which Android never backs up or transfers.
- Writes go through `android.util.AtomicFile` (`startWrite` / `finishWrite` / `failWrite`): the
  previous journal stays intact until the new one is fully written and synced, so an interrupted
  write cannot destroy the only recoverable copy. This is verified by a test that fails the write
  stream after eight bytes, inside the real `AtomicFile` lifecycle, and then reopens the journal.
- Removal happens only after the restore has fully completed or been rolled back, and a failed
  removal is reported rather than swallowed (a surviving file would resurrect the snapshot).
- An unreadable journal (`JournalContentException`) surfaces as `DataError.JournalUnreadable`, which
  blocks startup with a distinct message instead of being treated as "no journal".

## Backup and restore

Backups are created and restored only on explicit user action. The format is unchanged from Phase 3:

```text
magic "RFQB" | envelope version | header length | header JSON | AES-GCM ciphertext
```

- Key derivation: PBKDF2-HMAC-SHA256, **600 000 iterations** for new backups, 256-bit key, random
  16-byte salt.
- Encryption: AES-GCM with a fresh random 12-byte nonce and a 128-bit tag; the header is
  authenticated as additional data.
- Restore reads the iteration count from the authenticated header, so backups written with the
  Phase 3 work factor (210 000) keep restoring. Values outside 100 000–1 000 000 are rejected
  **before** any key derivation, so a crafted file cannot pin a CPU.
- Only user data and supported settings are exported: no Quran text, images, fonts, audio, cache
  files, device paths or credentials.
- There is no password recovery. A forgotten passphrase means the backup cannot be opened.
- Passphrase policy: at least 8 characters are enforced when creating a backup. That is a floor,
  not a recommendation - the file is offline-attackable, so the UI should steer users towards a long
  or generated passphrase.
- Temporary passphrase copies and the `PBEKeySpec` are cleared after use. Derived key material is
  held by the JCE provider and cannot be reliably zeroed from Kotlin, and nothing is ever logged.

### Restore order and rollback policy

1. Read and validate the whole file (format, KDF bounds, structure, duplicates, dates, size).
2. Require explicit confirmation.
3. Snapshot current Room data and settings into the encrypted journal.
4. Replace Room data in one transaction.
5. Write DataStore settings.
6. Remove the journal.

Any exception or cancellation after step 3 rolls back from the snapshot inside `NonCancellable`.
If the rollback itself fails, the journal is kept and the next start completes it. A restore never
reports success while a journal is still pending, and concurrent restores are rejected with
`DataError.Conflict` instead of interleaving.

Cancellation is never converted into a storage failure: cancelling during snapshot capture
propagates to the caller with no journal created and no data modified, and a collaborator that
cancels its own work (for example its own timeout) surfaces as cancellation rather than as
`DataError.Storage`.

## Privacy and offline behaviour

- The app requests no sensitive permissions. The only entry in the merged manifest is
  `com.example.rafiqalquran.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, injected by `androidx.core`;
  there is no `INTERNET`, storage, notification, exact-alarm or boot permission.
- `android:allowBackup="false"` disables Android Auto Backup.
- `res/xml/data_extraction_rules.xml` (Android 12+) excludes all nine domains for `cloud-backup`
  and `device-transfer`. Both sections are required: the platform documentation states that for
  apps targeting Android 12+, `allowBackup="false"` disables cloud backup but on some manufacturers'
  devices does not disable device-to-device transfer.
- `res/xml/backup_rules.xml` does the same for Android 8–11 (`full-backup-content`).
- **Cross-platform transfer is not configured.** Android 16 QPR2+ has a
  `<cross-platform-transfer platform="ios">` section, but it requires
  `<platform-specific-params bundleId teamId contentVersion>` with a real iOS app's identifiers.
  This project has no iOS companion app and no verified identifiers, and inventing them to satisfy
  the schema is not acceptable. The section is therefore absent, which means cross-platform transfer
  is **not explicitly excluded** by this file; it stays unsupported until a real iOS app exists. That
  is recorded as a limitation below rather than described as a configured exclusion.
- Nothing is written outside the app's private storage except a backup file the user explicitly
  saves through the system picker.
- No secrets, API keys or credentials are stored in the repository or in the database, and the data
  layer contains no logging calls (enforced by a test).

## Build and test commands

Requirements: JDK 21 and an Android SDK containing platform 37. Point `ANDROID_HOME` at the SDK, or
set `sdk.dir` in `local.properties`.

```bash
./gradlew clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest   # needs a device or emulator
```

Current local test suite: **205 tests, 0 failures, 0 skipped** (all executed, not cached).

| Suite | Tests | Covers |
| --- | --- | --- |
| `AppResourcesTest` | 2 | app name and resource sanity |
| `RafiqDatabaseTest` | 13 | schema version, unique indices, CRUD, per-source progress, transaction rollback, provider identity |
| `SettingsRepositoryTest` | 6 | defaults, persistence across DataStore recreation, unknown value fallback |
| `BackupCryptoTest` | 6 | round trip, wrong passphrase, tampered data, fresh salt/nonce |
| `BackupRoundTripTest` | 21 | full export/restore, corruption, confirmation, unsupported version, invalid payload, rollback, journal recovery, payload contents, KDF bounds and legacy compatibility |
| `BackupRestorerFailureTest` | 12 | injected failures after the journal write, after the Room replace, after the settings write, during journal cleanup, during rollback, on cancellation during the replace, on cancellation during snapshot capture, on cancellation from a collaborator, on concurrent restores, and journal-preserving recovery |
| `EncryptedRestoreJournalTest` | 14 | persistence across journal recreation, no plaintext notes, tamper detection, key mismatch, an interrupted `AtomicFile` write keeping the previous snapshot, write after a failed write, cleanup |
| `StartupRecoveryCoordinatorTest` | 12 | normal startup, automatic recovery, no data exposure while recovering, blocked states, retry, idempotence, unexpected recovery exceptions, cancellation propagation |
| `BackupIntegrityTest` | 12 | duplicate ids/targets/keys, invalid time zones and dates, future timestamps, oversized payloads, no logging, no user content in messages |
| `BackupKdfCostTest` | 2 | measured cost of the reviewed work factor, accepted range |
| `BackupConfigurationTest` | 7 | auto backup disabled, cloud/D2D/legacy exclusions, no incomplete cross-platform section, rule files parse, requested permissions |
| `AmiriQuranFontTest` | 5 | bundled font and licence present, font actually contains Quran glyphs, asset paths |
| `QuranTextIntegrityTest` | 12 | pinned text hash, 6,236 verses, contiguous surahs, codepoint-level text spot checks, no normalisation |
| `QuranMetadataIntegrityTest` | 11 | surah/juz/hizb/manzil/ruku/sajdah counts, boundaries tile the corpus, Tanzil page spans |
| `QuranSourceIntegrityTest` | 6 | pinned hashes of text, metadata, font and licence, provenance manifest present |
| `QuranContentRepositoryTest` | 7 | single load, concurrent callers share it, canonical totals, lookup and page resolution |
| `QuranImmutabilityTest` | 5 | handed-out lists are unmodifiable copies, no write path |
| `QuranXmlParserSecurityTest` | 11 | fail-closed parsing, DOCTYPE and entity rejection, external entities never resolved |
| `QuranBasmalaTest` | 11 | Basmala is display-only, taken from 1:1, absent for surahs 1 and 9, never counted |
| `UserDataSchemaUnchangedTest` | 3 | Room schema stays at version 1 with the same tables and indices |
| `AyahLocationTest` | 4 | `surah:ayah` round-trips exactly, malformed values rejected, verses validated against the corpus |
| `QuranHomeFilterTest` | 6 | local index filter by Arabic name, transliteration, English name and number |
| `QuranReadingSessionTest` | 17 | 114-surah index, surah selection, first/last ayahs, Basmala policy, canonical text, save/restore, invalid positions kept, per-source scoping, bookmark add/list/open/remove, duplicate refusal |

Instrumented tests (`QuranReaderTest`, `StartupGateTest`, `RafiqDatabaseInstrumentedTest`) are compiled
by `assembleDebugAndroidTest` but not executed here: this environment has no device, no emulator and
no KVM.

### Measured key-derivation cost

`PBKDF2-HMAC-SHA256` at 600 000 iterations plus AES-GCM took **251 ms** on the build machine's JVM
(measured by `BackupKdfCostTest`). That is a server-class JVM, not a phone. No low-end API 26 device
was available for this phase, so the work factor is justified against published guidance (OWASP
recommends 600 000 for PBKDF2-HMAC-SHA256) rather than a device benchmark, and the header keeps the
count explicit so it can be raised later without breaking old files.

## Provisional application ID

The application ID and namespace are `com.example.rafiqalquran` and are **temporary**.
They must be reviewed and replaced with the final production identifier before any
release or store submission.

## Foundation notes

- Arabic RTL layout is enabled via `android:supportsRtl="true"`, and the application root
  sets the layout direction to RTL for this Arabic-first product.
- Light and dark colour schemes follow the system theme by default; `ThemeMode` in the settings
  repository is ready to drive an explicit choice once a settings screen exists.
- No `LICENSE` file exists yet; this phase does not change the project's ownership policy.

## Known limitations

- No search, tafsir, audio or prayer times exist yet. The reader shows one surah at a time; there is
  no whole-mushaf view, no juz view and no cross-surah navigation yet.
- No mushaf page images are packaged: the raster-derivative permission is still open, so the reader
  cannot show page images yet.
- The page numbering comes from Tanzil and differs from the 1441 printed edition on a small number
  of boundaries, so page-image alignment is unresolved.
- The Amiri font is the only bundled Quran font; the KFGQPC Hafs font waits on written permission.
- No network layer, no connectivity detection and no synchronisation: the app performs no network
  calls at all today.
- No notification, alarm or background scheduling code, and no permissions for them. The manifest
  still declares no permissions at all.
- No dependency injection framework; `RafiqDatabaseProvider`, `RafiqContainerProvider`,
  `SettingsDataStoreProvider` and `RestoreJournalFactory` are the only provisioning points.
- The Compose screens themselves are only covered by instrumented tests, which cannot run in this
  container (no KVM, no emulator). Everything below them — corpus access, position encoding, progress
  and bookmark workflows — is covered by JVM tests against the real assets and a real Room database.
- The Keystore-backed journal key cannot be exercised in a JVM unit test: tests use the real
  AES-GCM cipher with an in-memory key, so the encryption, format and failure paths are covered but
  the Keystore provisioning itself is only exercised on a device.
- Startup recovery is re-evaluated on every activity creation (for example after a configuration
  change). That is a cheap file-existence check, but it is not a persistent process-wide guard.
- The SAF export/import wrapper is covered by byte-level tests but has not been exercised against a
  real document provider.
- OEM-specific device-transfer behaviour cannot be verified here; the exclusion rules are the
  documented mechanism, and a manufacturer that ignores them is outside the app's control.
- Cross-platform transfer (Android 16 QPR2+) is not excluded, because excluding it requires a real
  iOS app identity. There is no iOS counterpart to transfer to today; when one exists, the section
  must be added with verified `bundleId`, `teamId` and `contentVersion` values before shipping.
