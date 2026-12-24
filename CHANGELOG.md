# Changelog

All notable changes to **Tapzaika** (`com.acropin.owner`) are documented in this file.
Versioning follows Semantic Versioning (`MAJOR.MINOR.PATCH`), with `versionCode` automatically
computed in `app/build.gradle.kts` as `MAJOR * 10000 + MINOR * 100 + PATCH`.

## [1.0.0] — 2026-12-23 (`versionCode = 10000`)

### Added
- Google Play release configuration: `targetSdk = 36`, `minSdk = 24`, R8 minification (`isMinifyEnabled = true`), resource shrinking (`isShrinkResources = true`), and dedicated `app/proguard-rules.pro` rules for Moshi, Retrofit, Room, Credential Manager, Lottie, and Coil.
- Single-source semantic versioning constants (`versionMajor`, `versionMinor`, `versionPatch`) in `app/build.gradle.kts`.
- Isolated `com.acropin.owner.payment` package (`PaymentGateway`, `CashfreePaymentGateway`) keeping merchant KYC and payment capability checks behind a clean interface.
- Pure-Kotlin `com.acropin.owner.domain` layer (`OrderMetrics`, `QrApprovalPolicy`, `OfferRules`).
- `README.md`, `CHANGELOG.md`, `keystore.properties.example`, and expanded `.gitignore` rules for signing keys and release artifacts.

### Changed
- Moved `androidx.browser:browser` dependency into `gradle/libs.versions.toml` so all dependencies are managed via the version catalog.
- Delegated `AcropinRepository` Cashfree KYC and verification calls through `PaymentGateway` while preserving existing repository signatures.
- Aligned Dashboard **Approve QR Orders** dialog copy with the 10-second rotating Pay Later QR step while keeping printed table QRs strictly static.
- Restricted store currencies to **INR (₹)** and **USD ($)** and app languages to **English (`en`)** and **Hindi (`hi`)**.
- Improved cold-start splash choreography and adaptive/legacy launcher icon framing.

### Fixed
- Removed all non-null assertions (`!!`) across `app/src/main/java` and replaced them with safe null handling.
- Resolved Kotlin compiler warnings across Moshi `@param:Json` annotations, OkHttp callbacks, redundant null checks, and deprecated Material icons.
- Ensured payment network calls rethrow coroutine `CancellationException` and fail closed when offline or unverified.
