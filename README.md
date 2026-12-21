# rafiq-alquran-android

Rafiq Al-Quran (رفيق القرآن) – A premium Islamic Android application for Quran reading, prayer times, Adhkar, daily worship, Islamic learning, and Ramadan tools. Built with Kotlin and Jetpack Compose.

## Project status

**Phase 2 — Android foundation only.**

The repository currently contains the buildable skeleton of the application. No product
features are implemented yet: there is no Quran content, no prayer times, no audio, no
local storage layer and no notifications. Those belong to later phases.

## Technology stack

| Area | Choice |
| --- | --- |
| Language | Kotlin 2.5.0 |
| UI | Jetpack Compose (BOM 2026.12.00) with Material 3 |
| Build | Gradle 9.6.0 (Kotlin DSL) with Android Gradle Plugin 9.5.3 |
| Versions | Gradle Version Catalog in `gradle/libs.versions.toml` |
| Java toolchain | Java 17 |
| Modules | Single application module `:app` |

Kotlin is compiled through AGP's built-in Kotlin support, so the
`org.jetbrains.kotlin.android` plugin is intentionally not applied.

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
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/rafiqalquran/
│       │   │   ├── MainActivity.kt
│       │   │   ├── RafiqApp.kt
│       │   │   └── ui/theme/
│       │   │       ├── Color.kt
│       │   │       ├── Theme.kt
│       │   │       └── Type.kt
│       │   └── res/
│       ├── test/         # local unit tests
│       └── androidTest/  # Compose UI tests
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

## Build and test commands

Requirements: JDK 17 and an Android SDK containing platform 37. Point `ANDROID_HOME`
at the SDK, or set `sdk.dir` in `local.properties`.

```bash
./gradlew :app:assembleDebug              # build the debug APK
./gradlew :app:testDebugUnitTest          # run local unit tests
./gradlew :app:lintDebug                  # run Android Lint
./gradlew :app:assembleDebugAndroidTest   # compile the Compose UI tests
```

The Compose UI test under `app/src/androidTest` needs a connected device or emulator:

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
- Light and dark colour schemes follow the system theme by default.
- No `LICENSE` file exists yet; this phase does not change the project's ownership policy.
