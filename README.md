# Tapzaika

Native Android companion app for restaurant owners to manage live orders, kitchen flow, static printed table QR codes, 10-second rotating Pay Later approval QR codes, menus, offers, staff invites, and merchant payment onboarding.

- **Stack:** Kotlin `2.2.10`, Jetpack Compose (Material 3), Room `2.7.0`, Retrofit `2.12.0` + Moshi `1.15.2`, OkHttp `4.10.0`, Coil `2.7.0`, Lottie `6.6.6`, Credential Manager
- **SDK Targets:** `minSdk = 24`, `targetSdk = 36`, `compileSdk = 36.1`, JVM 11
- **App ID:** `com.acropin.owner` (version `1.0.0` / `versionCode = 10000`)
- **Locales & Currencies:** `en`, `hi` · `INR (₹)`, `USD ($)`

## Quick Start

```bash
# Unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# Debug APK
./gradlew :app:assembleDebug

# Clean rebuild & install on connected device
./scripts/run-latest.sh

# Release App Bundle (Google Play)
KEYSTORE_PATH=/path/to/upload.jks \
STORE_PASSWORD=... \
KEY_PASSWORD=... \
GOOGLE_WEB_CLIENT_ID=... \
ACROPIN_BASE_URL=https://tapzaikamenu.acropin.com \
./gradlew :app:bundleRelease
```

## Documentation

- [CONTRIBUTING.md](CONTRIBUTING.md) — architecture, coding rules, testing, and release checklist
- [AGENTS.md](AGENTS.md) — compact reference map for AI coding agents

## License

Proprietary and confidential — **All Rights Reserved**. Not open source and not for public use. See [LICENSE](LICENSE).
