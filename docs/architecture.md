# SpendGuard architecture

## Component diagram

```mermaid
flowchart TB
    subgraph Android[Android platform]
      US[UsageStatsManager]
      MS[MediaStore]
      OS[Overlay / notification / lifecycle APIs]
    end

    subgraph Runtime[Monitoring and capture]
      MON[MonitorService]
      VISIT[VisitTracker]
      GATE[PauseGate]
      WATCH[ScreenshotWatcher]
      OCR[ScreenshotReader · ML Kit]
      PARSE[ReceiptParser]
    end

    subgraph Presentation[Presentation]
      OVERLAY[GlassOverlay]
      PAUSE[PauseScreen]
      QUICK[QuickLogActivity]
      ACTIVITY[MainActivity]
      VM[MainViewModel]
      SCREENS[Jetpack Compose screens]
    end

    subgraph Storage[Local data]
      REPO[PurchaseRepository]
      DAO[Room DAO]
      DB[(Room database)]
      SETTINGS[SettingsStore]
      PREF[(DataStore Preferences)]
    end

    US --> MON
    MON --> VISIT
    VISIT --> GATE
    VISIT --> OVERLAY
    GATE --> PAUSE
    OS <--> MON
    OS <--> OVERLAY
    MS --> WATCH
    WATCH --> OCR
    OCR --> PARSE
    PARSE --> QUICK
    OVERLAY --> QUICK
    ACTIVITY --> SCREENS
    SCREENS <--> VM
    QUICK --> VM
    VM --> REPO
    REPO --> DAO
    DAO --> DB
    VM --> SETTINGS
    SETTINGS --> PREF
```

## Responsibilities

| Component | Responsibility |
|---|---|
| `SpendGuardApp` | Creates app-scoped access to Room, the purchase repository, DataStore settings and screenshot reader. |
| `MonitorService` | Foreground service that observes which app is in the foreground and coordinates monitoring behaviour. |
| `VisitTracker` | Tracks transitions into and out of monitored apps and decides when a prompt is appropriate. |
| `PauseGate` / `PauseScreen` | Holds the food-app pause state and presents the countdown experience. |
| `GlassOverlay` | Displays the spending prompt over supported apps. |
| `ScreenshotWatcher` | Observes MediaStore for new screenshots relevant to a monitored visit. |
| `ScreenshotReader` / `ReceiptParser` | Runs ML Kit text recognition and extracts a likely payable amount from recognised text. |
| `QuickLogActivity` | Lets the user confirm, edit or manually enter a purchase. |
| `MainViewModel` | Exposes purchase totals, chart data and settings to the UI and coordinates user actions. |
| `PurchaseRepository` / Room | Persists purchase records and provides queries for monthly and per-app totals. |
| `SettingsStore` / DataStore | Persists monitoring, pause, app and budget preferences. |

## Main flows

### App-open monitoring

1. Android usage events are read by `MonitorService`.
2. `VisitTracker` evaluates the current app and visit transition.
3. For eligible apps, the service displays `GlassOverlay`; food apps may also be governed by `PauseGate` and `PauseScreen`.
4. When a visit ends, SpendGuard can ask the user whether a purchase was made.

### Screenshot-assisted purchase logging

1. `ScreenshotWatcher` observes a new screenshot.
2. `ScreenshotReader` runs on-device ML Kit text recognition.
3. `ReceiptParser` looks for a likely payable amount.
4. `QuickLogActivity` presents the suggestion for user confirmation or editing.
5. The ViewModel sends the confirmed purchase to `PurchaseRepository`, which stores it in Room.

### Dashboard and preferences

The Compose UI observes `MainViewModel` state. Purchase summaries and chart data are queried through the repository; app preferences are exposed by `SettingsStore` using DataStore flows.

## Design notes

- Purchase history and preferences are stored locally.
- The manifest removes `INTERNET` and `ACCESS_NETWORK_STATE` permissions from the merged app manifest.
- SpendGuard does not use an Accessibility Service to inspect checkout content.
- Screenshot OCR is used to suggest an amount; the user confirms it before the purchase is saved.
