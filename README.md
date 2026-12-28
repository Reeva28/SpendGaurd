<div align="center">

# SpendGuard

**Pause before you purchase. Understand where your money goes.**

An offline-first Android spending companion that nudges you before food and shopping orders, then helps you track what you spend.

[Features](#-what-it-does) · [Architecture](#-architecture) · [Install](#-install) · [Build](#-build-from-source)

![Android](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4)
![Min SDK](https://img.shields.io/badge/Min%20SDK-26-informational)
![Version](https://img.shields.io/badge/Version-1.5-brown)

</div>

---

## ✨ What it does

- **A five-minute food pause** — adds a moment of reflection when you open supported food-ordering apps. You can bypass it when ordering for guests.
- **Spending nudges** — shows an app-specific monthly spend summary and a rotating one-line reminder when supported shopping or food apps open.
- **Screenshot-assisted logging** — detects a new order screenshot and uses on-device ML Kit text recognition to suggest the payable amount. You review it before saving.
- **Manual logging** — add or edit a purchase when screenshot recognition is unavailable.
- **Budgets and insights** — view monthly totals, per-app spending, charts and CSV exports.
- **Local-first by design** — purchase records and settings are stored on the device. The app does not request internet access.

<details>
<summary><strong>Supported app behaviour and privacy notes</strong></summary>

The tracked app catalogue is defined in `data/AppCatalog.kt` and can be changed in the app. Food pause behaviour applies to supported food apps; shopping apps receive the spending overlay without the food timer.

SpendGuard uses Usage Access to identify the foreground app by package name, and the display-over-other-apps permission to show its overlay. It does not use an Accessibility Service to inspect checkout screens. Screenshot OCR is performed on-device; the user confirms a suggested amount before it is recorded.

Android permissions are explained during setup. Some manufacturers may require unrestricted battery settings for reliable background monitoring.
</details>

## 🧭 Architecture

```mermaid
flowchart TD
    A[Android system] -->|Usage events| B[MonitorService]
    A -->|New screenshot| C[ScreenshotWatcher]
    B --> D[VisitTracker]
    D --> E[PauseGate]
    D --> F[GlassOverlay]
    E --> G[PauseScreen]
    C --> H[ScreenshotReader · ML Kit OCR]
    H --> I[ReceiptParser]
    I --> J[QuickLogActivity]
    F --> J
    J --> K[MainViewModel]
    L[Jetpack Compose UI] <--> K
    K --> M[PurchaseRepository]
    K --> N[SettingsStore · DataStore]
    M --> O[Room database]
    N --> P[On-device preferences]
```

The UI is built with Jetpack Compose. `SpendGuardApp` provides the app-wide database, repository, settings store and screenshot reader. A foreground monitoring service observes app-usage events and coordinates the visit/pause logic and overlays. Screenshot processing is handled separately, and confirmed purchases flow through the ViewModel and repository into Room.

See the [architecture notes](docs/architecture.md) for component responsibilities and the main data flows.

## 📲 Install

**[Open the latest GitHub Release](https://github.com/Reeva28/SpendGaurd/releases/download/v1.5/SpendGaurd.v1.5.apk)** and download the attached `SpendGuard.apk` asset when one is published.

> The repository is currently intended to be private. Only people with access to the private repository can access its release downloads. Android may ask you to allow installation from the browser or file manager. Review the permissions during setup before enabling monitoring.

No APK is bundled in the source repository. A release link becomes a direct install/download link after a signed APK is attached to a GitHub Release with the asset name `SpendGuard.apk`.

## 🛠️ Build from source

**Requirements:** Android Studio, JDK 17 and Android SDK 35.

1. Clone the repository and open it in Android Studio.
2. Let Gradle sync complete.
3. Run the `app` configuration on an Android device (minimum Android 8.0 / API 26), or build an APK:

```bash
./gradlew assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

Run unit tests with:

```bash
./gradlew testDebugUnitTest
```

The configured release build currently uses the local debug signing configuration. Do not distribute that build as a production release. Configure a dedicated release keystore and protect its credentials before publishing an APK to GitHub Releases.

## 🧰 Tech stack

| Area | Technologies |
|---|---|
| Language and UI | Kotlin, Jetpack Compose, Material 3 |
| App architecture | ViewModel, Kotlin Coroutines and Flow |
| Local persistence | Room, DataStore Preferences |
| Screenshot text recognition | Google ML Kit Text Recognition |
| Platform integration | UsageStatsManager, foreground service, notifications, application overlays, MediaStore |
| Tests | JUnit 4 |

## 📁 Project map

```text
app/src/main/java/com/spendguard/
├── data/       # Room, DAOs, repository, settings and app catalogue
├── overlay/    # Spending overlay and food pause screen
├── scan/       # Screenshot OCR and receipt amount parsing
├── service/    # Monitoring, visit tracking, permissions and notifications
├── ui/         # Compose screens, navigation, ViewModel and quick logging
└── util/       # Money, budgets, dates, CSV and pause messages
app/src/test/   # Unit tests for parsing, tracking, pause logic and utilities
docs/           # Architecture documentation
```

## 🔐 Privacy and permissions

SpendGuard is designed to keep purchase history and settings on the device. It does not request network access. It does require Android permissions for app-usage visibility, overlays, notifications and screenshot detection; these are used for the features described above. You can review and change permissions in Android Settings at any time.

---

<div align="center">

**Spend intentionally.**

</div>
