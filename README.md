<p align="center">
  <img src="app/src/main/res/drawable/app_logo.png" width="140" alt="Nepali Family Documents Logo" />
</p>

<h1 align="center">Nepali Family Documents</h1>

<p align="center">
  <strong>Offline-first encrypted Android digital wallet for Nepali family documents, Nepal bank accounts, dual-side ID cards, offline QR codes, Devanagari &amp; English OCR, BS/AD dates, and local expiry/birthday reminders.</strong>
</p>

<p align="center">
  <b>Created by Jahagir</b> &nbsp;•&nbsp; Contact: <a href="tel:+9779800961009">+9779800961009</a>
</p>

---

## Features

- **100% Offline & Private** — All family profiles, documents, images, PDFs, OCR text, and PIN hashes stay strictly on the device. No cloud login or tracking.
- **Account + PIN & Biometric Lock** — First-launch Create Account & PIN setup with salted PBKDF2 hashing, recovery question, Fingerprint/Biometric unlock, and auto-lock timeout.
- **Guest Demo Mode** — Explore the app safely with sample in-memory data (`Ramesh Shrestha`, `Sita Shrestha`, `Aarav Shrestha`) before creating an account. Demo records are never saved to the database.
- **Family Member Vault** — Organize documents per family member with dual BS/AD dates of birth, photos, and automatic birthday reminders.
- **Nepali Document Categories & Dual/Single Sides**
  - **Double-sided (Front + Back):** Citizenship, Passport (Bio + Address Page), Driving License, Lalpurja, Marriage Certificate, Work Permit, Residence Permit, Educational Certificates, Medical, Insurance, Other.
  - **Single-sided:** National ID (NID), Voter ID, PAN Card, Birth Certificate, Visa, Mark Sheet.
- **Digital ID Card + Offline QR Code** — Clean Nagarik-style card viewer showing full uncropped HD document scans with tap-to-zoom fullscreen viewer, scannable offline QR codes, one-line copyable summary, and direct Share/WhatsApp/Copy controls.
- **Multi-Person Category Lists** — Open any category (Citizenship, National ID, Passport, Birth Certificate, Certificates, etc.) to view every saved person in a clean list with quick **Open**, **Copy Text**, and **Share** actions.
- **Nepal Bank Accounts & Digital Wallets** — Save multiple bank accounts with logos for all 20 Class 'A' commercial banks, major development banks, and digital wallets (eSewa, Khalti, IME Pay, ConnectIPS, PrabhuPAY, Fonepay). Includes custom logo upload, optional Fonepay/bank QR attachment, one-tap **Copy Details**, and direct **Send / Share**.
- **Camera Scanner & Offline OCR** — Fast CameraX document scanner with auto-straighten, perspective warp, Magic Color / B&W filters, front/back camera switch, and offline ML Kit OCR supporting both **English** and **Devanagari (Nepali)** text with dual-side sections.
- **Encrypted Backup & Restore (`.nvault`)** — AES-256-GCM password-protected backups saved to visible `Downloads/NepaliFamilyDocuments/`, sent directly to your **Gmail**, or saved directly to **Google Drive** / any folder with SHA-256 verification.
- **Local Reminders** — WorkManager alerts for document expiry (30/15/7/5/1/0 days) and family birthdays (7/1/0 days).
- **Bilingual UI** — Instant English and Nepali (Unicode) language switching.

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose, Material Design 3
- **Local Database:** Room (SQLite) & DataStore Preferences
- **Camera & OCR:** CameraX, ML Kit Text Recognition (Latin + Devanagari)
- **QR Generation:** ZXing Core (offline)
- **Background Jobs:** WorkManager
- **Image Loading:** Coil

---

## Automatic Public Release & APK Build

Every push to `main` (or any `v*` version tag) triggers `.github/workflows/android-release.yml`, which automatically:
1. Updates `versionName` and `versionCode` (e.g., `1.0.<run>` on `main`, or exact version from a tag like `v1.1.0`).
2. Builds an installable **APK** (builds a **signed Release APK** automatically if `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` are set in GitHub Repository Secrets).
3. Publishes a **public latest GitHub Release** with the `.apk` file and `.sha256` checksum attached.
4. Configures the in-app **App Update → Check for Update** button internally to download the newest APK directly.

To publish a specific version number:

```bash
git tag v1.1.0
git push origin v1.1.0
```

---

## Building Locally

```bash
./gradlew assembleDebug
./gradlew :app:testDebugUnitTest
```

---

## Credits

**Nepali Family Documents**  
Created by **Jahagir**  
Phone: **+9779800961009**
