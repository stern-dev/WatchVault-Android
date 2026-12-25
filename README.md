# WatchVault

WatchVault is a native Android media tracker built with Kotlin, Jetpack Compose, Material 3, Firebase (Auth, Firestore, AI Logic), Google Drive backups, Glance Home Widgets, and TMDB discovery.

## Features

- **Library Buckets**: Track titles across **Watching**, **Waiting** (List, Calendar, and Reminders views), **Up Next** (with **Pick for Me Tonight** roulette), and **Watched**.
- **TMDB Discovery & Release Alerts**: Search movies, shows, and anime, inspect trailers/cast/streaming availability, and schedule local air-day (plus optional 1-day-before) notifications via WorkManager.
- **Home Screen Widget**: Glance widget showing Continue Watching progress (`+1 Ep`) and upcoming air dates.
- **Viewing Habits & Yearly Wrapped**: Interactive Compose statistics charts and a 7-slide animated Yearly Wrapped recap with themeable PNG/text sharing.
- **Vault Tools & Privacy**: Centralized Tools menu, optional 4-digit PIN/biometric lock, encrypted JSON backups, and Google Drive sync.

## Architecture Overview

Large entry points are split by feature to keep files maintainable:

- **ViewModel facade & feature controllers** (`app/src/main/java/com/example/ui/`):
  - `WatchVaultViewModel.kt` — thin UI facade exposing state flows and actions
  - `controllers/DiscoveryController.kt` — TMDB search, details, trailers, discovery rails, and AI recommendations
  - `controllers/LibraryController.kt` — CRUD, bucket transitions, episodes, ratings, tags, and playlists
  - `controllers/ReleaseReminderController.kt` — release checks, air-day WorkManager scheduling, and notification preferences
  - `controllers/CloudBackupController.kt` — Google Drive backups, snapshots, passphrase encryption, and sync status
- **Home shell sections** (`app/src/main/java/com/example/ui/screens/`):
  - `HomeShell.kt` — screen coordinator and adaptive layout
  - `HomeTopChrome.kt` — top toolbar, combined sync cloud indicator, and search bar
  - `HomeNavigationChrome.kt` — navigation rail/bar and split-pane empty state
  - `HomeModalHost.kt` — bottom sheets, dialogs, Vault Tools, Quick Rate, and Yearly Wrapped overlays
- **Localization**: Core shell, tabs, key dialogs/sheets, and Settings strings live in `app/src/main/res/values/strings.xml`.

## Fresh Clone Setup

A fresh clone will not build or connect to Firebase until you provide two gitignored files and your TMDB configuration.

### 1. Provide `app/google-services.json`

`app/google-services.json` is not committed for external clones.

1. Create or open your Firebase project in the Firebase Console.
2. Register an Android app with package name `com.aistudio.watchvault.mrxqkp` (or your updated `applicationId`).
3. Add your debug and release SHA-1 / SHA-256 signing fingerprints (required for Google Sign-In and App Check).
4. Enable **Authentication (Google)**, **Cloud Firestore**, and **App Check / Firebase AI Logic** as needed.
5. Download `google-services.json` and place it at:
   ```
   app/google-services.json
   ```

> **Note**: `app/build.gradle.kts` configures `missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN`, so Gradle emits a warning instead of failing immediately if the file is missing, though Firebase features will not function without it.

### 2. Provide `debug.keystore`

The debug build type expects `${rootDir}/debug.keystore` (ignored by Git). You have two options:

- **Generate a fresh debug keystore** (recommended for local development):
  ```bash
  keytool -genkeypair -v \
    -keystore debug.keystore \
    -storepass android \
    -alias androiddebugkey \
    -keypass android \
    -keyalg RSA \
    -keysize 2048 \
    -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US"
  ```
- **Or decode an existing `debug.keystore.base64`** (if provided in your environment):
  ```bash
  base64 --decode debug.keystore.base64 > debug.keystore
  ```

Never commit `debug.keystore` to source control.

### 3. Configure TMDB Access (Proxy Recommended)

Create a `.env` file at the repository root (copied from `.env.example`):

```bash
cp .env.example .env
```

- **Recommended (production)**: Set `TMDB_PROXY_BASE_URL` as an environment variable or Gradle property (`-PTMDB_PROXY_BASE_URL=https://your-proxy.example.com/3/`) pointing to an HTTPS proxy that injects your TMDB API key server-side. When configured, WatchVault strips `api_key` from every outgoing client request. See [`docs/tmdb-proxy-setup.md`](docs/tmdb-proxy-setup.md).
- **Fallback (local dev / testing)**: Set `TMDB_API_KEY` in `.env` (or via the **Secrets panel** in AI Studio). Do **not** store API keys in `local.properties` or commit `.env`.

### 4. Release Signing & Shrinking

Release builds enable R8 code shrinking and resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`) with keep rules in `app/proguard-rules.pro`.

Set these environment variables when building a signed release APK/AAB:

- `KEYSTORE_PATH` — path to your upload keystore (defaults to `my-upload-key.jks` at repo root)
- `STORE_PASSWORD` — keystore password
- `KEY_PASSWORD` — upload key password (alias: `upload`)

> **Namespace note**: The project keeps `namespace = "com.example"` for preview build compatibility. For standalone forks and Play Store releases, follow [`docs/namespace-migration.md`](docs/namespace-migration.md).

## Local Build & Verification

```bash
# Debug APK
./gradlew :app:assembleDebug

# Unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# Release Kotlin compile check (no keystore required)
./gradlew :app:compileReleaseKotlin

# Verify R8 shrinking & ProGuard rules (no keystore required)
./gradlew :app:minifyReleaseWithR8
```

## Continuous Integration

GitHub Actions workflow `.github/workflows/ci.yml` runs on every push and pull request to verify:
1. Debug build (`:app:assembleDebug`)
2. Unit & Robolectric tests (`:app:testDebugUnitTest`)
3. Release Kotlin compilation (`:app:compileReleaseKotlin`)
