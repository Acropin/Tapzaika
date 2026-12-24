# Stale Build & Preview Launch Root-Cause Audit

## Step 1: Verified Causes Found

### 1. Preview / Emulator Launch Flow & APK Staging
- Inside this cloud container, `adb devices` reports zero attached devices because the Streaming Android Emulator runs outside the container.
- The platform builds `:app:assembleDebug` -> `app/build/outputs/apk/debug/app-debug.apk` and copies the output to `.build-outputs/app-debug.apk` (observed identical SHA-256 `ac7bfa66...` prior to this fix) before installing onto the external Streaming Emulator and starting `com.acropin.owner/.MainActivity`.
- Any local or CI preview runner that installs from `.build-outputs/app-debug.apk` or `app/build/outputs/apk/debug/app-debug.apk` without first cleaning old APK artifacts and rebuilding picks up the previously staged APK.

### 2. Gradle Build Cache & Configuration Cache
- `gradle.properties` enables both `org.gradle.caching=true` and `org.gradle.configuration-cache=true`.
- Previously, `app/build.gradle.kts` did not inject a `BUILD_TIME` field into `BuildConfig`, and `SettingsScreen` rendered no version or build timestamp footer. When cached outputs were reused, there was no on-screen way to verify whether a new build was actually running.

### 3. Build Variants, `applicationId`, `versionCode`, and Launcher Activities
- Audited `app/build.gradle.kts` and `app/src/main/AndroidManifest.xml`:
  - Only **one** `applicationId` exists (`com.acropin.owner`); there are no `productFlavors` and no `applicationIdSuffix` on `debug` or `release`.
  - Only **one** launcher activity exists (`.MainActivity` with `ACTION_MAIN` + `CATEGORY_LAUNCHER`).
  - `versionCode` is `4` (`versionName = "1.3"`). Note from `DEPLOYMENT.md` that the app previously migrated from an earlier template package ID to `com.acropin.owner`: if a test emulator still had an older package ID, a different debug signing key, or a build with a higher `versionCode`, `adb install -r` refuses to downgrade/overwrite (`INSTALL_FAILED_VERSION_DOWNGRADE` / `INSTALL_FAILED_UPDATE_INCOMPATIBLE`) and keeps launching the old binary.

### 4. App Data & `SharedPreferences` Carrying Over Across Reinstalls
- `app/src/main/AndroidManifest.xml` declared `android:allowBackup="true"` with unrestricted template rules in `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml`.
- In-place installs (`adb install -r`) and Android Auto Backup preserve `SharedPreferences` across runs:
  - `OwnerPreferencesStore` (`"acropin_owner_prefs"`): persists `settings_initialized`, `storefront_theme_id`, `restaurant_name`, `server_base_url`, and owner session keys.
  - `MainActivity` (`"acropin_owner_appearance"`): persists `dark_theme`.
- Consequently, persisted state from older builds carried straight into newer debug runs.

## Step 2: Implemented Fixes
1. **`scripts/run-latest.sh`**: Cleans stale APK outputs (`app/build/outputs/apk`, `.build-outputs/app-debug.apk`, `:app:clean`), injects a fresh UTC `acropinBuildTime` into `:app:assembleDebug --no-build-cache --no-configuration-cache`, refreshes `.build-outputs/app-debug.apk`, verifies APK metadata via `aapt2`, and—when an `adb` device/emulator is attached—uninstalls prior installs (`com.acropin.owner` / legacy `com.example`), installs the fresh APK, runs `pm clear com.acropin.owner`, and launches `com.acropin.owner/.MainActivity`.
2. **Debug Manifest Override (`app/src/debug/AndroidManifest.xml`)**: Forces `android:allowBackup="false"` (`tools:replace="android:allowBackup"`) for debug builds so Auto Backup never restores stale preferences.
3. **Debug Build-Stamp `SharedPreferences` Reset (`MainActivity.kt`)**: Compares persisted `last_build_stamp` against `"${BuildConfig.VERSION_CODE}|${BuildConfig.BUILD_TIME}"` in `BuildConfig.DEBUG` and clears `acropin_owner_prefs` + `acropin_owner_appearance` automatically whenever a newer debug build installs over an existing one without a manual uninstall.
4. **Settings Version & Build Time Footer (`app/build.gradle.kts`, `strings.xml`, `SettingsScreen.kt`)**: Exposes `BuildConfig.BUILD_TIME` (defaulting to current UTC timestamp, overridable via `-PacropinBuildTime=...`) and displays `Version <versionName> (<versionCode>) • Built <BUILD_TIME>` at the bottom of **Settings**.
