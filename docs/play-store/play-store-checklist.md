# Google Play Store Readiness Checklist — HisaabSaathi

Everything below is prepared and verified for publishing **HisaabSaathi (`com.acxelinlabs.hisaabsaathi`)** on Google Play whenever you are ready.

---

## 1. Build Artifacts
- **Release Android App Bundle (`.aab`)** for Google Play Console:
  ```powershell
  cd android
  .\gradlew.bat :app:bundleRelease
  ```
  - `splits.abi` is automatically disabled for `bundle*` tasks so AGP packages `arm64-v8a` + `armeabi-v7a` cleanly into one signed `.aab`.
  - `bundle.language.enableSplit = false` is configured in `android/app/build.gradle.kts` so Google Play never strips in-app language resources.
  - `compileSdk = 35`, `targetSdk = 35`, `minSdk = 29` (meets Google Play's current API 35 target requirement).
  - Signed with the release keystore (`~/.android-keys/hisaabsaathi-release.properties`).
- **Sideload APKs** (`:app:assembleRelease`) continue to build split per-ABI APKs (`arm64-v8a`, `armeabi-v7a`, `x86_64`) as before.

## 2. Host the Privacy Policy URL
Upload `docs/play-store/privacy.html` to:
`https://acxelinlabs.com/hisaabsaathi/privacy` (or link directly to `docs/privacy-policy.md` on GitHub as a fallback) and enter that URL in **Play Console → App content → Privacy policy**.

## 3. Play Console — Store Listing Copy
- **App name:** `HisaabSaathi — Voice Wage Ledger` (or `HisaabSaathi`)
- **Short description (≤80 chars):**
  `Offline voice wage & expense ledger in 6 Indian languages. Private, no login.`
- **Full description:**
  > HisaabSaathi is an open-source, offline-first voice wage ledger built by Acxelin Labs for India's daily-wage workers.
  >
  > **Speak your day in 6 Indian languages** (Hindi, Odia, Telugu, Kannada, Tamil, English):
  > • Tap one big button and speak your work, pieces, half-day/overtime, advances, wage payments, or everyday spending (meals, snacks, clothes, travel, bills, family, tools).
  > • Ask out loud: *"How much did I earn this week?"*, *"How much does Raju still owe me?"*, or *"What is my spending on clothes?"*
  >
  > **Built for real daily life:**
  > • Share PhonePe / GPay / Paytm payment screenshots directly into HisaabSaathi to log receipts automatically.
  > • Send clean WhatsApp parchi slips or export tamper-evident PDF proof for wage disputes.
  > • Works completely offline after one-time voice pack download.
  > • Multi-person support on shared family phones, with optional on-device face switching.
  > • No account, no phone number, no ads — your ledger stays encrypted on your phone.
  >
  > Developed & maintained as an open-source project by Acxelin Labs, CA, USA (info@acxelinlabs.com · https://acxelinlabs.com/).
- **Category:** Finance (or Tools)
- **Contact Email:** `info@acxelinlabs.com`
- **Website:** `https://acxelinlabs.com/`

## 4. Play Console — Data Safety Answers
- **Does your app collect or share any of the required user data types?**
  - If shipped with `SHARE_URL` empty (default open-source build): **No** (no data leaves the phone except direct user-initiated shares).
  - If shipped with `SHARE_URL` configured for the optional *"Help improve"* voice program: **Yes (Optional — user can opt out & request deletion in Settings)**:
    - *Audio → Voice or sound recordings*: Optional, App functionality / Analytics (speech model improvement), encrypted in transit, user can request deletion in-app.
    - *App activity → In-app search / interactions (counts)*: Optional, anonymized weekly counts only.
- **No ads**, **no third-party data sharing**, **no account required**.

## 5. Play Console — Permissions Declarations
| Permission | Justification |
|---|---|
| `RECORD_AUDIO` | Core feature: on-device voice logging and voice queries. |
| `CAMERA` | Optional: photographing paper bills/slips, Aadhaar QR setup, and optional on-device face login for shared phones. |
| `ACCESS_COARSE_LOCATION` | Optional, one-time: offline India Post PIN code lookup during setup (never stored or transmitted). |
| `POST_NOTIFICATIONS` | Optional: daily 3 PM / 9 PM local reminders and signed update notices. |
| `FOREGROUND_SERVICE_DATA_SYNC` | One-time background download of offline speech/voice model packs (with live progress notification). |

## 6. Graphics Assets Needed for Play Console
- **App Icon (512×512 PNG):** Ready at `android/app/src/main/res/drawable-nodpi/ic_hisaabsaathi_logo.png`.
- **Feature Graphic (1024×500 PNG):** Can be cropped/scaled cleanly from `docs/brand/banner.png`.
- **Phone Screenshots (min 2):** Ready in `docs/screens/app-overview.png` and individual captures in `android/app/build/screens/`.

## 7. Play App Signing Note
When uploading your first `.aab` to Play Console, opt in to **Play App Signing** using the existing release keystore as your **upload key** (or export the existing release key via PEPK if you want Play Store updates to seamlessly upgrade existing sideloaded installs without uninstalling!).
