# HisaabSaathi Privacy Policy

**Effective Date:** December 2026  
**Developer & Maintainer:** Acxelin Labs, California, USA  
**Website:** [https://acxelinlabs.com/](https://acxelinlabs.com/)  
**Contact:** [info@acxelinlabs.com](mailto:info@acxelinlabs.com)

HisaabSaathi is an open-source, offline-first voice wage ledger built for daily-wage workers. Your wage records belong exclusively to you.

---

## 1. What Stays Only on Your Phone
The following data is stored **strictly on your device** in encrypted app-private storage (SQLCipher / Android Keystore) and is **never** uploaded to Acxelin Labs or any third party:

- **Your Ledger Records:** Work days, earnings, advances, wage payments, expenses, contractor/site names, and hash-chained evidence history.
- **Your Profile Details:** Name, age, state, district, village/town, PIN code, profile selfie, and Aadhaar QR scan fields (the QR image is never saved).
- **Your Photos & Receipts:** Photographed bills, salary slips, advance slips, bank statements, and shared UPI payment screenshots.
- **Face Recognition Template (Optional):** If you choose *"Remember my face"* to switch profiles on a shared family phone, only a compact 128-number mathematical template is kept in app-private storage on your device. No face photos are kept or transmitted, and you can delete it anytime in **Profile → Delete my face**.
- **Approximate Location (Optional, One-Time):** If you tap *"Use my location"* during setup, Android provides a single approximate location fix on the device to look up your nearest Indian PIN code from an offline India Post directory bundled in the app. Your coordinates are never stored or sent anywhere.

## 2. Offline Voice & On-Device AI
- Speech recognition, text-to-speech, receipt OCR, Aadhaar QR decoding, and optional smart-model inference run **locally on your phone**.
- One-time downloads of open-source offline speech, voice, and model packs are fetched directly from Hugging Face (`AcxelinLabs/hisaabsaathi-model`) over HTTPS. No personal or ledger data is sent with those downloads.
- Signed app update checks fetch a small manifest (`release.json` + signature) over HTTPS; no device identifiers or personal data are uploaded.

## 3. Optional "Help Improve HisaabSaathi" Sharing
To improve voice accuracy across Indian accents and regional languages, the app includes an optional **"Help improve the app"** feature that you are clearly informed about on your first Home screen and can turn off anytime in **Settings**:

- **What is sent (only when enabled, over Wi-Fi):** Audio clips of ledger commands/questions, the app's transcript, what it understood, and weekly aggregate counts (entries saved / corrected).
- **What is NEVER sent:** Your ledger database, your name, contractor names, phone numbers, Aadhaar numbers, bank numbers, UPI IDs, email addresses, photos, or face templates. Sensitive patterns are automatically filtered out on-device before queuing.
- **Your Control & Deletion:** You can turn sharing off at any time in **Settings → Share my voice and questions**, and tap **Settings → Delete what I shared** to delete both local queued items and previously uploaded samples from our server.

## 4. Backups & Sharing Reports
- When you tap **Share slip (image)**, **Export PDF**, **Create evidence pack**, or **Save a copy (Backup)**, HisaabSaathi hands the generated file directly to Android's share sheet (e.g., WhatsApp) at your explicit request. Acxelin Labs never sees or receives those files.

## 5. No Ads, No Trackers, No Account Required
- HisaabSaathi contains **no ads**, **no third-party analytics SDKs**, **no behavioral tracking**, and requires **no login or phone number**.

## 6. Children's Privacy
HisaabSaathi is intended for adult working individuals (18 years and older) and does not knowingly collect personal information from children.

## 7. Data Deletion & Contact
- You can erase all local ledger records, photos, profile details, and face templates immediately inside the app via **Settings → Erase all records**, or by uninstalling the app.
- For privacy questions or data deletion requests, contact Acxelin Labs at **[info@acxelinlabs.com](mailto:info@acxelinlabs.com)**.
