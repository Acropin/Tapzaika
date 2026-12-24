# Contributing to Tapzaika

## Project Structure

```text
app/src/main/java/com/acropin/owner/
├── data/          # API services, DTOs, Room DB, prefs, QR codecs, menu importers, repositories
├── domain/        # Pure-Kotlin rules (OfferRules, OrderMetrics, QrApprovalPolicy)
├── payment/       # Isolated payment gateway boundary (PaymentGateway, CashfreePaymentGateway)
├── startup/       # Deferred non-critical initialization
└── ui/            # Compose screens, dialogs, components, theme, ViewModels
```

## Engineering Rules

- **Versioning:** Update `versionMajor`, `versionMinor`, and `versionPatch` only in `app/build.gradle.kts` (`versionCode = major * 10000 + minor * 100 + patch`).
- **Dependencies:** Manage all dependency versions in `gradle/libs.versions.toml`.
- **Null & Coroutine Safety:** Do not use `!!` in `app/src/main/java`. Always rethrow `CancellationException` in suspend catch blocks.
- **Payment Safety:** Keep merchant KYC and verification behind `PaymentGateway`. Never mark UPI or online orders as paid based on client-side screens, screenshots, or typed UTRs—only authoritative server confirmation counts.
- **QR Separation:** Table QRs must remain **static** so printed cards stay valid forever. Pay Later approval QRs **rotate every 10 seconds** (`HmacSHA256`).
- **Security:** Keep `usesCleartextTraffic="false"` and `allowBackup="false"`. Never commit `*.jks`, `*.keystore`, `keystore.properties`, `.env`, or production client IDs.

## Testing & Verification

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:minifyReleaseWithR8
```

## Production Release Checklist

1. Replace `REPLACE_WITH_RELEASE_SHA256_FINGERPRINT` in `app/src/main/assets/assetlinks.json` and `app/src/main/res/values/strings.xml` (`asset_statements`) with your Play App Signing / release SHA-256 fingerprint.
2. Supply `ACROPIN_BASE_URL`, `GOOGLE_WEB_CLIENT_ID` (and `STAGING_GOOGLE_WEB_CLIENT_ID` for `stagingDebug`), plus signing env vars (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`).
3. Verify `app/proguard-rules.pro` against `./gradlew :app:bundleRelease` before uploading to Google Play Console.
4. Keep backend domains (`tapzaikamenu.acropin.com`, `owner.acropin.com`, `food-img.acropin.com`) and `com.acropin.owner` aligned with your deployed server & OAuth config when migrating.
