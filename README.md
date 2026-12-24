# Tapzaika

Native Android companion app (`com.acropin.owner`) for restaurant owners using Tapzaika. Manage live orders, kitchen flow, static printed table QR codes, 10-second rotating Pay Later approval QR codes, menus, offers, staff invites, and merchant payment onboarding.

## Tech Stack & SDK Targets

- **Language:** Kotlin (JVM 11)
- **UI:** Jetpack Compose with Material Design 3
- **Build System:** Gradle Kotlin DSL + Version Catalog (`gradle/libs.versions.toml`)
- **Application ID:** `com.acropin.owner`
- **SDK Levels:** `minSdk = 24`, `targetSdk = 36`
- **Supported Languages:** English (`en`), Hindi (`hi`)
- **Supported Currencies:** Indian Rupee (`INR` / `₹`), US Dollar (`USD` / `$`)

## Project Structure

```text
app/src/main/java/com/acropin/owner/
├── data/          # API services, DTOs, Moshi models, Room DB, DataStore, QR codecs, repository
├── domain/        # Pure-Kotlin rules and helpers (OrderMetrics, QrApprovalPolicy, OfferRules)
├── payment/       # Isolated payment gateway boundary (PaymentGateway, CashfreePaymentGateway)
└── ui/            # Jetpack Compose screens, dialogs, theme, typography, ViewModel
```

- **Payment Isolation:** All merchant KYC submission and payment capability checks flow through `com.acropin.owner.payment.PaymentGateway`. Provider secrets stay server-side; online checkout is enabled only when the server confirms both verification and capability.
- **QR Separation:** Table QRs are static so printed cards stay valid forever. Pay Later approval QRs rotate every 10 seconds from the owner dashboard.

## Versioning

Semantic versioning is kept in **one single place** inside `app/build.gradle.kts`:

```kotlin
val versionMajor = 1
val versionMinor = 0
val versionPatch = 0
```

`versionCode` is generated automatically as `versionMajor * 10000 + versionMinor * 100 + versionPatch` (`10000` for `1.0.0`), guaranteeing every release has a strictly higher code.

## Prerequisites

- Android Studio (latest stable) with JDK 17+ for running Gradle
- Android SDK Platform 36

## Build & Test Commands

```bash
# Run unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# Build debug APK
./gradlew :app:assembleDebug

# Verify R8 shrinking / ProGuard rules
./gradlew :app:minifyReleaseWithR8

# Build signed release App Bundle (.aab) for Google Play
KEYSTORE_PATH=/path/to/upload.jks \
STORE_PASSWORD=... \
KEY_PASSWORD=... \
GOOGLE_WEB_CLIENT_ID=... \
./gradlew :app:bundleRelease
```

The signed AAB output is written to `app/build/outputs/bundle/release/app-release.aab`.

## Release Signing & Security

- The release build enables **R8 code minification** (`isMinifyEnabled = true`), **resource shrinking** (`isShrinkResources = true`), and keeps line numbers with obfuscated source names for Play Console crash reports (`app/proguard-rules.pro`).
- `signingConfigs.release` reads `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` from environment variables (`keyAlias = "upload"`). See `keystore.properties.example` for a local-only placeholder reference.
- Never commit `*.jks`, `*.keystore`, `keystore.properties`, or `.env` files to Git.
- Production builds must provide `GOOGLE_WEB_CLIENT_ID` (and optionally `ACROPIN_BASE_URL`, defaulting to `https://menu.acropin.com`) via Gradle properties or environment variables.
- HTTPS is enforced (`usesCleartextTraffic="false"`), backups are disabled (`allowBackup="false"`), and image selection uses the zero-permission Android Photo Picker.

## Google Play Release Checklist

1. Generate an upload keystore (`keytool -genkey -v -keystore upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload`) and store it securely outside Git.
2. Supply `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`, and `GOOGLE_WEB_CLIENT_ID` in CI secrets or your shell environment and run `./gradlew :app:bundleRelease`.
3. Enroll in **Play App Signing** in Google Play Console and register the Play signing SHA-256 fingerprint for Google Sign-In and Digital Asset Links (`asset_statements`).
4. Complete Store Listing graphics, Privacy Policy URL, Data Safety form, App Content declarations, and internal/closed testing track rollout.
5. Bump `versionMajor` / `versionMinor` / `versionPatch` in `app/build.gradle.kts` and update `CHANGELOG.md` for each release.
