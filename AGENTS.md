# AGENTS.md — Tapzaika

Token-efficient repo map for AI coding agents.

## Identity
- App name: `Tapzaika` (`app/src/main/res/values/strings.xml`, `settings.gradle.kts`)
- Package / ID: `com.acropin.owner` (`minSdk 24`, `targetSdk 36`, Kotlin `2.2.10`, Compose BOM `2024.09.00`)
- Locales: `en`, `hi` · Currencies: `INR`, `USD`

## Key Files
- `app/build.gradle.kts` — single-source versioning, buildTypes (`debug`, `release`, `stagingDebug`), env-driven URLs & OAuth client IDs
- `app/proguard-rules.pro` — R8 keep rules for Moshi, Retrofit, Room, Credential Manager, Lottie, Coil, `ApprovalToken`
- `app/src/main/java/com/acropin/owner/data/repository/AcropinRepository.kt` — primary repository (2.8k lines)
- `app/src/main/java/com/acropin/owner/ui/AcropinOwnerViewModel.kt` — main state holder (2.1k lines)
- `app/src/main/java/com/acropin/owner/payment/PaymentGateway.kt` + `CashfreePaymentGateway.kt` — isolated payment boundary
- `app/src/main/java/com/acropin/owner/domain/` — `OfferRules.kt`, `OrderMetrics.kt`, `QrApprovalPolicy.kt`
- `app/src/main/java/com/acropin/owner/data/qr/PayLater.kt` — 10s `HmacSHA256` rotating approval payload
- `app/src/main/java/com/acropin/owner/ui/screens/RotatingApprovalDialog.kt` — rotating QR modal (10s window, `RESUMED`-scoped)
- `app/src/main/java/com/acropin/owner/ui/screens/HomeQuickActionDialogs.kt` — `ApproveQrDialog` (rotating QR or manual pending list)
- `app/src/main/assets/theme-previews/` — 8 bundled `.webp` storefront theme previews

## Invariants
- Never add `!!` in `app/src/main/java`.
- Rethrow `CancellationException` in all coroutine `catch` blocks.
- Printed table QRs are **static**; Pay Later approval QRs rotate every **10s** (`PayLater.STEP = 10_000L`).
- Online payment status fails closed unless server confirms verification + capability.
- Do not hardcode real OAuth client IDs, signing keys, or release SHA-256 fingerprints.
- Backend domains (`tapzaikamenu.acropin.com`, `owner.acropin.com`, `food-img.acropin.com`) and `com.acropin.owner` remain intentionally intact until backend migration is requested.

## Commands
- Test: `./gradlew :app:testDebugUnitTest`
- Debug APK: `./gradlew :app:assembleDebug`
- Clean install: `./scripts/run-latest.sh`
- R8 check: `./gradlew :app:minifyReleaseWithR8`
