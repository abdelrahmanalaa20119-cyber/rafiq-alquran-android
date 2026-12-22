# rafiq-alquran-android

Rafiq Al-Quran (رفيق القرآن) – A premium Islamic Android application for Quran reading, prayer times, Adhkar, daily worship, Islamic learning, and Ramadan tools. Built with Kotlin and Jetpack Compose.

## Project status

**Phase 3 — local data and offline foundation.**

The repository contains the buildable application skeleton plus the local data layer: a Room
database for user data, DataStore for preferences, repositories with explicit error types, and a
passphrase-encrypted backup/restore path. There are still no product features: no Quran content, no
prayer times, no audio, no notifications and no screens beyond the placeholder.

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
│       │   │   ├── MainActivity.kt
│       │   │   ├── RafiqApp.kt
│       │   │   ├── data/
│       │   │   │   ├── DataResult.kt          # DataResult + DataError taxonomy
│       │   │   │   ├── backup/                # encrypted export/restore + restore journal
│       │   │   │   ├── local/                 # Room database, entities, DAOs
│       │   │   │   ├── preferences/           # DataStore settings
│       │   │   │   └── repository/            # repositories over DAOs and DataStore
│       │   │   └── ui/theme/
│       │   │       ├── Color.kt
│       │   │       ├── Theme.kt
│       │   │       └── Type.kt
│       │   └── res/
│       │       └── xml/                       # backup exclusion rules
│       ├── test/         # local unit tests (JUnit 4 + Robolectric)
│       └── androidTest/  # Compose UI test and on-device persistence test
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
`Unsupported` or `ConfirmationRequired`. Inputs are validated before they reach SQLite, so callers
never need to interpret `SQLiteConstraintException`.

## Backup and restore

Backups are created and restored only on explicit user action. The format is a small binary
container:

```text
magic "RFQB" | envelope version | header length | header JSON | AES-GCM ciphertext
```

- Key derivation: PBKDF2-HMAC-SHA256, 210 000 iterations, 256-bit key, random 16-byte salt.
- Encryption: AES-GCM with a random 12-byte nonce and a 128-bit tag.
- The header (format id, format version, app version, KDF parameters, salt, nonce) is passed to
  AES-GCM as additional authenticated data, so editing the metadata invalidates the file.
- Only user data and supported settings are exported: no Quran text, images, fonts, audio, cache
  files, device paths or credentials.
- Restore reads and validates the entire file before touching stored data, requires an explicit
  confirmation flag, snapshots current data to a restore journal, replaces Room in one transaction,
  then writes settings. Any failure rolls back from the snapshot; if the process dies mid-restore,
  `BackupRestorer.recoverIfNeeded()` completes the rollback on the next start.
- There is no password recovery. A forgotten passphrase means the backup cannot be opened.

Export and import use the Storage Access Framework, so the app needs no storage permission. The
SAF write/read wrapper (`BackupExporter.export`, `BackupRestorer.restore` with a `Uri`) is covered by
the byte-level tests below but has not been exercised against a real document provider yet.

## Privacy and offline behaviour

- The app requests no sensitive permissions. The only entry in the merged manifest is
  `com.example.rafiqalquran.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, injected by `androidx.core`;
  there is no `INTERNET`, storage, notification, exact-alarm or boot permission.
- `android:allowBackup="false"` disables Android Auto Backup. Device-transfer behaviour differs
  between manufacturers, so `res/xml/data_extraction_rules.xml` (Android 12+) and
  `res/xml/backup_rules.xml` (Android 8-11) additionally exclude every data domain from both
  cloud backup and device transfer.
- Nothing is written outside the app's private storage except a backup file the user explicitly
  saves through the system picker.
- No secrets, API keys or credentials are stored in the repository or in the database.

## Build and test commands

Requirements: JDK 21 and an Android SDK containing platform 37. Point `ANDROID_HOME` at the SDK, or
set `sdk.dir` in `local.properties`.

```bash
./gradlew :app:assembleDebug              # build the debug APK
./gradlew :app:testDebugUnitTest          # run local unit tests
./gradlew :app:lintDebug                  # run Android Lint
./gradlew :app:assembleDebugAndroidTest   # compile the instrumented tests
```

Current local test suite: 49 tests, 0 failures.

| Suite | Tests | Covers |
| --- | --- | --- |
| `AppResourcesTest` | 2 | app name and resource sanity |
| `RafiqDatabaseTest` | 13 | schema version, unique indices, CRUD, per-source progress, transaction rollback, provider identity |
| `SettingsRepositoryTest` | 6 | defaults, persistence across DataStore recreation, unknown value fallback |
| `BackupCryptoTest` | 6 | round trip, wrong passphrase, tampered data, fresh salt/nonce |
| `BackupRoundTripTest` | 17 | full export/restore, wrong passphrase, corruption, truncation, confirmation, unsupported version, invalid payload, rollback, journal recovery, payload contents |
| `BackupConfigurationTest` | 5 | auto backup disabled, rule coverage, requested permissions |

The Compose UI test and the on-device persistence test need a connected device or emulator:

```bash
./gradlew :app:connectedDebugAndroidTest
```

## Provisional application ID

The application ID and namespace are `com.example.rafiqalquran` and are **temporary**.
They must be reviewed and replaced with the final production identifier before any
release or store submission.

## Foundation notes

- The starter screen is intentionally minimal; it is not the final home screen.
- Arabic RTL layout is enabled via `android:supportsRtl="true"`, and the application root
  sets the layout direction to RTL for this Arabic-first product.
- Light and dark colour schemes follow the system theme by default; `ThemeMode` in the settings
  repository is ready to drive an explicit choice once a settings screen exists.
- No `LICENSE` file exists yet; this phase does not change the project's ownership policy.

## Known limitations

- No Quran text, mushaf pages, fonts or audio exist in the repository, and no content source or
  licence has been selected. The data layer is deliberately content-agnostic.
- No network layer, no connectivity detection and no synchronisation: the app performs no network
  calls at all today.
- No notification, alarm or background scheduling code, and no permissions for them.
- No dependency injection framework; `RafiqDatabaseProvider` and `SettingsDataStoreProvider` are
  the only provisioning points.
- Instrumented tests cannot run in this environment (no KVM/nested virtualisation); they are
  compiled but not executed.
