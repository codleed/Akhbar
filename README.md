<p align="center">
  <img src="docs/assets/akhbar-logo.png" alt="Akhbar Logo" width="160" />
</p>

<h1 align="center">Akhbar</h1>

<p align="center">
  A native Android PDF viewer and <strong>Daily Jang (Quetta)</strong> e-paper reader built with Kotlin, Jetpack Compose, Material 3, Room, WorkManager, and Firebase.
</p>

---

## How to Download & Read Daily Jang (Quetta)

<p align="center">
  <img src="docs/assets/akhbar-user-flow.gif" alt="Akhbar user flow: open today's paper, pick a date, download offline, and read smoothly in RTL mode" width="780" />
</p>

<p align="center">
  <em>4-step flow for downloading and reading the daily newspaper offline. Illustrative UI previews — replace the source images in <code>docs/screenshots/</code> with live device captures anytime.</em>
</p>

1. **Open Today's Newspaper** — Launch Akhbar and tap **Today's Paper** or the **E-Paper** tab to open Daily Jang (Quetta).
2. **Pick Any Edition Date** — Switch between today's issue and past Quetta editions with quick date chips or the calendar picker (with friendly notices for holidays when no paper is published).
3. **Download & Save Offline** — All broadsheet pages are downloaded and cached into a single offline PDF (with automatic daily prefetch around **8:00 AM PKT** via `WorkManager`).
4. **Read Smoothly in RTL Mode** — Flip pages right-to-left, pinch to zoom, switch reading themes (**Light**, **Sepia**, **OLED Dark**, **Scan Tint**), and sync bookmarks across devices.

---

## More Screens

| Home | E-Paper | Settings & Cloud Sync |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home.jpg" alt="Akhbar Home Screen" width="250" /> | <img src="docs/screenshots/epaper.jpg" alt="Daily Jang Quetta E-Paper Screen" width="250" /> | <img src="docs/screenshots/settings.jpg" alt="Akhbar Settings & Cloud Sync Screen" width="250" /> |

<p align="center">
  <em>Illustrative UI previews matching Akhbar's Material 3 design.</em>
</p>

---

## Features

- **Daily Jang (Quetta) E-Paper Workflow**
  - One-tap **Today's Paper** shortcut resolving `Asia/Karachi` dates (`DD-MM-YYYY`).
  - Automatic multi-page broadsheet ingestion with direct PDF checks, fallback page-sequence assembly, SHA-256 deduplication, retry backoff, and an **Open in Browser** fallback.
  - Scheduled **8:00 AM PKT** background prefetching via `WorkManager` (network-connected, battery-friendly).
  - Quick date switcher + full calendar picker with friendly **Newspaper Not Found** notices for holidays (e.g. Ashura, Eid).
- **Native PDF Reader**
  - Tile-based rendering with viewport culling, predictive prefetching, and a bounded bitmap LRU cache.
  - Single, double-page spread, and continuous vertical scroll modes with **RTL reading order** for Urdu/Arabic.
  - Pinch-to-zoom, double-tap zoom snap, page thumbnails, outline/TOC, search, annotations, and AcroForm-style fields.
  - Reading themes: **Light**, **Sepia**, **OLED Dark**, and **Scan Tint**.
- **Bilingual English & Urdu (Nastaliq) UI**
  - Instant language toggle in **Settings** switching menus, navigation, and layout direction (LTR ↔ RTL).
  - Bundles **Noto Nastaliq Urdu** with generous line spacing to prevent ascender/descender clipping.
- **Google Sign-In & Firebase Cloud Sync**
  - Authenticates via Jetpack **Credential Manager** (`GetSignInWithGoogleOption`).
  - Syncs language preference, reading preset, dark mode, default paper theme, starred editions, and bookmarks to **Cloud Firestore** with hardened zero-trust security rules (`firestore.rules`).

---

## Tech Stack

- **UI & Architecture:** Kotlin, Jetpack Compose (Material 3), Navigation Compose, MVVM (`ViewModel` + `StateFlow`)
- **Local Persistence:** Room (SQLite) & Preferences DataStore
- **Networking & Background:** OkHttp, Kotlin Coroutines, WorkManager
- **Cloud & Auth:** Firebase Authentication (Google Sign-In), Cloud Firestore (with local emulator rules testing in `firestore.test.js`)
- **PDF Engine:** Android `PdfRenderer` with tile-based LRU caching and NDK/CMake PDFium bridge (`app/src/main/cpp/`)

---

## Getting Started

1. Open the project in Android Studio (or export via AI Studio).
2. Ensure `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml` match your Firebase project.
3. Build and run the debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
4. Run Firestore security rule tests (optional):
   ```bash
   FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
   ```
