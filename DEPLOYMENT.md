# Tapzaika Android APK - Architecture, Build & Deployment Guide

## 1. Executive Summary & Architecture

The **Tapzaika** Android application delivers a high-performance, resilient mobile dashboard engineered specifically for restaurant owners, general managers, and floor supervisors.

### Dual-Architecture (Native Offline-First + Trusted Web Activity)
- **Native Android Experience**: Built using modern **Jetpack Compose (Material 3)**, Retrofit/OkHttp, and local caching. It operates with zero latency, provides one-handed ergonomic controls, supports hardware NFC table tag programming, and works reliably when restaurant dining room Wi-Fi fluctuates.
- **Hosted Portal (TWA / Custom Tabs)**: Includes direct one-tap launching into the hosted Acropin owner web portal (`/owner`) with full-screen immersive chrome, secure session persistence, and Digital Asset Links integration.
- **TWA Verification & Blocker Analysis**: Trusted Web Activities require `.well-known/assetlinks.json` served on the production domain matching the APK's certificate SHA256 fingerprint. Without this hosted file, Android Custom Tabs falls back to showing the browser address bar. The built APK includes both the full native dashboard and the configured TWA intent filters with `autoVerify="true"`.

---

## 2. Digital Asset Links Configuration

To enable full-screen, address-bar-free TWA mode on your production domain, deploy the following file to your web server:

**URL:** `https://your-domain.com/.well-known/assetlinks.json`

```json
[
  {
    "relation": ["delegate_permission/common.handle_all_urls"],
    "target": {
      "namespace": "android_app",
      "package_name": "com.acropin.owner",
      "sha256_cert_fingerprints": [
        "1D:2F:EB:52:C3:70:BB:2F:88:53:28:71:DA:5C:4D:61:C6:7D:1B:18:B5:4B:BA:BE:1B:16:54:E6:78:6A:88:06"
      ]
    }
  }
]
```

*Note:* When signing with your production release key instead of the debug key, update `sha256_cert_fingerprints` with the release certificate's SHA256 fingerprint obtained via `keytool`.

**App identity migration:** this build now uses the Acropin-owned Android application ID `com.acropin.owner`. It is a new Android identity; existing test installs will not update in place and may need to be removed from test devices. Before distributing it, publish the matching package ID and the actual signing-certificate fingerprint at the production domain’s `/.well-known/assetlinks.json`.

---

## 3. Core Features & Compliance

### Financial & Sales Integrity (Payment Safety Rule)
- **Authoritative Confirmation**: Clearly distinguishes **Confirmed Revenue** (cash verified via staff PIN or server webhook) from **Pending / Unpaid Balances**.
- **UPI Safety Guard**: In accordance with platform policy, unsupported direct bank webhooks are explicitly marked as `PENDING_SETUP`. The app strictly forbids claiming UPI verification based on customer-presented screens, app returns, screenshots, or typed UTRs.
- **Order Release Guard**: Prevents marking payment-gated orders as completed without authoritative payment settlement.

### Live Order Workflow
- Real-time order list with status filtering (`New Received`, `In Kitchen`, `Ready to Serve`, `Delivered`, `Completed`, `Cancelled`).
- State-machine verification: Only allowed sequential transitions can be triggered.
- Staff Cash Settlement: Authorizes counter cash collection using a 4-digit staff register PIN.

### Menu Management
- Category filtering (`Starters`, `Mains`, `Breads & Rice`, `Beverages`, `Desserts`, `Chef Specials`).
- Real-time **In Stock / Sold Out** instant availability toggle.
- Add/Edit Dish modal with required title validation, positive price validation, dietary veg/non-veg flags, prep time, and image preview with upload progress animation.

### Tables & Contactless NFC Programming
- Manages dining tables across zones (`Indoor Dining`, `Outdoor Patio`, `VIP Lounge`, `Bar Counter`).
- Cryptographic NFC token generation: Writes signed guest ordering URLs (e.g. `https://acropin.com/t/rest_01/table_4?sig=...`).
- Interactive NFC tag writing simulation and QR payload inspector.

---

## 4. Build, Signing & Verification Commands

### Test Execution
Run the automated test suite (including unit tests, Robolectric Android tests, payment safety verification, and menu validations):
```bash
gradle :app:testDebugUnitTest
```

### Debug APK Build
```bash
gradle :app:assembleDebug
# Output binary: dist/acropin-owner-debug.apk (or app/build/outputs/apk/debug/app-debug.apk)
```

### Production Release Signing
To build the signed release APK for direct HTTPS download from your website, configure your release keystore environment variables:
```bash
export KEYSTORE_PATH="/path/to/acropin-release.jks"
export STORE_PASSWORD="your-secure-keystore-password"
export KEY_PASSWORD="your-secure-key-password"

gradle :app:assembleRelease
# Output binary: app/build/outputs/apk/release/app-release.apk
```

To extract the production SHA256 fingerprint for `assetlinks.json`:
```bash
keytool -list -v -keystore /path/to/acropin-release.jks -alias upload
```

---

## 5. Direct HTTPS Website Download & Installation Instructions

Restaurant owners can download and install the APK directly from your website without Google Play:

1. **Host the APK**: Upload `acropin-owner-debug.apk` (or `app-release.apk`) to your website or Cloudflare R2 bucket at `https://acropin.com/download/owner.apk`.
2. **On the Android Device**:
   - Open Chrome and navigate to `https://acropin.com/download/owner.apk`.
   - When prompted with *"File might be harmful"*, tap **Download anyway**.
   - Tap **Open** once the download completes.
   - If prompted with *"For your security, your phone is not allowed to install unknown apps from this source"*, tap **Settings** and toggle **Allow from this source**.
   - Tap **Install**.
3. **Launch**:
   - Open **Tapzaika** from your home screen.
   - The app launches directly into the live restaurant dashboard.
