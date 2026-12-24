# Owner Android integration audit

Base revisions are restro_apk 4b20eb5 and restro-pwa 821e2f3. The target is Android package com.acropin.owner and the Cloudflare implementation in restro-pwa. This review covered the main Owner workflows, their backend boundaries and the available automated tests. It does not certify every UI branch, real provider or installed app.

## Changes and evidence

| Flow | Findings and changes | Evidence |
|---|---|---|
| Venue setup | Removed redundant POST /api/owner/settings calls, including sending the full settings object for a language change. Local preferences stay local. Publishing branding uses the existing scoped PUT and reports failed synchronization. | AcropinOwnerViewModel.publishBranding, AcropinRepository.syncBranding |
| Offers | Cloudflare lacked PUT discounts. Added restaurant owner authorization, legacy fixed to flat conversion, validation, review URL handling and menu publication through saveCatalog. Existing loyalty settings and offer bonus points survive. Stale results after switching restaurants are discarded. | cloudflare/catalog.ts, cloudflare/worker.ts, scripts/cloudflare-smoke.mjs, DashboardOffersTest |
| Payment setup | Replaced customer checkout verification with restaurant-scoped GET status. Profile updates use the scoped KYC endpoint. The Worker saves a masked merchant profile and never sends it into the public snapshot. Submission and verification now run in sequence. | MerchantTransportTest, cloudflare/merchant.ts, server/merchantProfile.ts |
| Device storage | Restaurant and origin scope Cashfree credentials. Switching venue resets bank form fields. Saved KYC fields use encrypted storage on subsequent writes. New release builds avoid the old raw Base64 fallback. Android backup and transfer exclude preferences and databases. | OwnerPreferencesStore, AndroidManifest.xml, res/xml/*backup*, data_extraction_rules.xml |
| HTTP | Reuse Retrofit for the current origin, keep authorization per call, prevent fallback to a client for another origin, turn off release request logs. | ApiClient, AcropinRepository.getOrCreateApiService |

## Connection checks

- Owner Google login and restaurant authorization are separate. The Worker requires a provisioned restaurant owner bearer token. Never grant control based on a client-side email or role. Registration of a new restaurant on the server is not established by saving its local name and slug.
- HomeScreen already keys the staff dialogs by venue and session. StaffInviteApi creates and revokes private links. Kitchen android-kds and Waiter restaurant-pos-mobile use distinct join paths, Google staff sessions and membership acceptance. Test the signed APKs, association file, actual invite origin and wrong-account rejection on devices. Local smoke tests use fixture staff sessions.
- Cloudflare smoke exercises QR context, order replay, kitchen ticket updates, staff notifications and revocation. Confirm the physical camera, reconnect on Android, payment confirmation and removal of live access in staging.
- Waiter RestroStaffApi also refers to device key enrollment, stock edits and restore, course firing, item cancellation, QR inbox decisions, bill quotes and reports. The current Cloudflare router lacks those specific routes. Do not enable them based on success of the core order tests. Full device proof enforcement and financial workflows require separate contract and access-control testing.
- Owner FoodImageLibrary uses a separate unauthenticated client and only accepts eligible public approved CC0 paths on food-img.acropin.com. The local Worker smoke confirms the URL survives menu edits and both snapshot shapes. Live photo availability, licensing, watermark delivery and CDN revocation require separate checks.
- Production Cashfree checkout and payouts remain disabled in this Worker. The status read can check a server-configured production vendor using ACROPIN_CASHFREE_VENDOR_IDS and server credentials. A vendor being active does not establish payout routing. Saving this profile does not submit a provider onboarding application. Local Cashfree keys are not uploaded to check status. Review the legacy credential-entry UI before a public release.
- Device upgrades must check existing preferences, Android Keystore availability, logout, switching Google accounts on the same restaurant and switching back. Legacy offer preferences are unscoped and are not applied to live restaurants. Reload live offers before editing. Re-enter the settlement details when switching restaurants.
- No production credentials, infrastructure, GitHub branches or deployed versions were changed. No schema migration was introduced by these patches. Existing Restro D1, R2, OAuth, HTTPS host and staff configuration are prerequisites. Do not use the Food Library account as a deployment default.

## Rehearsal

In restro-pwa with dependencies installed and Wrangler on PATH, run npm run lint, node --import tsx --test --test-concurrency=2 cloudflare/*.test.ts server/*.test.ts and npm run check:cloudflare. Use isolated local fixtures. In restro_apk with JDK 21 and SDK 36.1 run bash gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug. Review lint before signing. For staging, update the Worker first, then the app. Keep the prior compatible Worker and signed APK, preserve D1 data, and stop if tenant isolation or payment authorization checks fail.

## Local verification results

- Android Gradle 9.3.1 offline with the cached SDK and Robolectric dependencies passed testDebugUnitTest (86 passed, none skipped), assembleDebug and lintDebug together. The combined run used a consistent build time after concurrent builds caused one timestamp assertion to fail. Run these tasks together.
- Added missing Hindi and Spanish strings. Lint reported zero errors and 94 warnings, including unused resources, dependency updates, KTX suggestions, launcher icon shape and SharedPreferences use. Review app/build/reports/lint-results-debug.html before release.
- Backend TypeScript check passed. All 104 Cloudflare and server tests passed with no skips. The local Wrangler integration smoke passed using isolated data. These checks do not measure real network latency or production cost savings.
- No physical phones, live OAuth, production Cashfree transactions, external CDN checks or signed release builds were verified. Stage changes before production. The patch installer expects clean working trees at the base revisions listed above and makes no commits.
