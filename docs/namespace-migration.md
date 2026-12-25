# Namespace Migration Guide (`com.example` → Custom Package)

WatchVault keeps `namespace = "com.example"` in this workspace so preview tooling and existing source paths remain compatible. When exporting WatchVault as a standalone repository for production or Play Store distribution, follow this checklist to migrate the namespace to match your `applicationId` (currently `com.aistudio.watchvault.mrxqkp`).

## Pre-Migration Checklist

- Ensure your working tree is clean on a dedicated branch (`git checkout -b migrate-namespace`).
- Confirm the target namespace (for example, `com.aistudio.watchvault.mrxqkp` or your own reverse-domain package).

## Step-by-Step Migration

1. **Update `app/build.gradle.kts`**
   Change `namespace = "com.example"` to match your target package:
   ```kotlin
   android {
       namespace = "com.aistudio.watchvault.mrxqkp"
       defaultConfig {
           applicationId = "com.aistudio.watchvault.mrxqkp"
       }
   }
   ```

2. **Move Source Directories**
   Move Kotlin files under both main and test source sets:
   - `app/src/main/java/com/example/` → `app/src/main/java/com/aistudio/watchvault/mrxqkp/`
   - `app/src/test/java/com/example/` → `app/src/test/java/com/aistudio/watchvault/mrxqkp/`

3. **Update Package Declarations & Imports**
   Replace across `app/src/`:
   - `package com.example` → `package com.aistudio.watchvault.mrxqkp`
   - `import com.example.` → `import com.aistudio.watchvault.mrxqkp.`
   - Generated references `com.example.R` and `com.example.BuildConfig` update automatically with the import replace.

4. **Check `app/src/main/AndroidManifest.xml`**
   Update any fully qualified `com.example.` class names (relative names like `.MainActivity` continue to resolve against the new `namespace`).

5. **Update `app/proguard-rules.pro`**
   Replace every `com.example.` rule prefix with `com.aistudio.watchvault.mrxqkp.` (Firestore models, `TmdbApi`/`DriveApi`, Glance widgets, workers, and app classes).

6. **Verify `app/google-services.json` & Firebase**
   - Ensure the Firebase Android app's `package_name` matches `applicationId`.
   - Register both debug and release SHA-1 / SHA-256 certificate hashes for Google Sign-In and App Check.

7. **Verify Widget & Notification Contracts**
   - If you keep existing users on a previously published APK, note that renaming Glance widget receiver / WorkManager worker class names can reset pinned home widgets or in-flight work. Perform the migration before your first public release.

8. **Run Verification Builds & Tests**
   ```bash
   ./gradlew :app:assembleDebug
   ./gradlew :app:testDebugUnitTest
   ./gradlew :app:compileReleaseKotlin
   ./gradlew :app:minifyReleaseWithR8
   ```
