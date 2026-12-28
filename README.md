# SpendGuard

An Android app that pops up a **frosted-glass card** when you open a food or shopping app: **Swiggy, Zomato, Toing, EatSure, Amazon, Flipkart, Myntra, Meesho or Nykaa**. Each time it also shows a different one-line nudge to take a pause (100 of them, no repeats until you've seen them all):

> **Swiggy · November**
> **₹3,420** spent this month
> `7 orders · avg ₹489`  `Oct: ₹2,100 (5)`
> ▓▓▓▓▓▓▓░░ ₹580 left of ₹4,000
> ───
> *Paisa tu bhar raha hai, baap nahi.*

To log an order, **take a screenshot** of the cart or "Order placed" screen. SpendGuard reads the amount on the phone and shows **"₹459 · from your screenshot · Save / Edit"**. If you don't take a screenshot, it asks **"Did you order something?"** after you leave the app, so you can type the amount. Everything goes into an on-device monthly tracker with a chart, per-app totals, budgets and CSV export.

## The 5-minute pause (food apps)

SpendGuard is a pause button for impulse orders. When you open **Swiggy, Zomato, Toing or EatSure**, a full-screen glass **PAUSE** screen covers the app with a **5:00** countdown ring, the question *"Do you really want it, or is it a craving?"*, this month's spend and orders for that app, and a one-liner.

- **Ordering for friends or family?** Type **guests** in the box and the timer disappears straight away.
- **Not today, take me out** (or Back) goes to the home screen.
- **Leaving doesn't reset it.** Close the app or hop to Zomato, and you come back to the same countdown. It keeps running while you're away.
- **When it ends** you see "Still want it? Go ahead.", and then food apps are free for **30 minutes**.
- It only covers food apps, never shopping or payment apps. Turn it off in Settings → *5-minute pause on food apps*.
- It starts when the app **opens**, not at "Add to cart": seeing the cart would need Accessibility (screen reading), which is what breaks UPI apps (see below).
- No "Did you order?" question appears if you leave while the pause is still running, since you couldn't have ordered.

## Why "Safe mode" (no screen reading)

The first build used Android **Accessibility** to read the checkout screen. That caused two problems:

- **Google Play Protect** in India blocks side-loaded apps that ask for Accessibility, SMS or notification access ([Google's announcement](https://blog.google/intl/en-in/products/launching-enhanced-fraud-protection-pilot-in-india/)).
- **UPI and banking apps** (Paytm, GPay, PhonePe and others) treat an enabled, side-loaded Accessibility service as possible malware and stop working normally.

SpendGuard now uses only **ordinary permissions**:

| Permission | Why |
|---|---|
| Usage access | Tells SpendGuard *which app* is in front, by package name only. It never sees screen contents. |
| Display over other apps | Draws the glass pop-up on top of Swiggy, Amazon and the rest. The pop-up is removed as soon as you leave those apps, so it never sits over a payment app. |
| Notifications | Used when the glass pop-up is unavailable, and for the "Did you order?" reminder. Android also requires one small ongoing "SpendGuard is on" notification while it watches in the background. |
| Photos | Notices new screenshots and reads the amount with on-device text recognition (Google ML Kit; the model is provided by Google Play services, and recognition runs offline on the phone). Only screenshots taken while a tracked app is open, or within 2 minutes of leaving it, are read. Images are never copied or stored. On Android 14+, choose **"Allow all"**: "Select photos" can't see new screenshots. |
| Battery unrestricted (optional) | Stops Xiaomi, Oppo, Vivo, Samsung and similar phones from killing the background monitor. |

You no longer need "Allow restricted settings", and Play Protect can stay **on**. The app still has **no internet permission**, so nothing leaves the phone.

The trade-off is that SpendGuard can't read the screen by itself. A screenshot is the one-tap way to capture the amount, and you always confirm it before it is saved. You can also pick an older screenshot with **Scan a screenshot** in the log sheet or the Add dialog. That uses the system photo picker and needs no permission.

## Build the APK (Android Studio, free)

1. Install **Android Studio** from https://developer.android.com/studio.
2. **File → Open…** this `project` folder and wait for Gradle sync. The first sync downloads a lot, so it can take a while on a slow connection.
3. **Use the small release build:** open **Build → Select Build Variant…** and set `app` to **release**. Then **Build → Build App Bundle(s) / APK(s) → Build APK(s)**. The output is `app/build/outputs/apk/release/app-release.apk`, about 4–8 MB.
   - The debug build is much bigger (no shrinking) and a little slower. Use it only for development.
   - The release APK is signed with this computer's debug key, so it installs over your current SpendGuard and keeps your data. Before publishing it anywhere, set up a real release key.
4. Optional: run the unit tests with `gradlew testDebugUnitTest` in Studio's terminal.

## Install and set up

1. **If you installed the old Accessibility version:** go to Settings → Accessibility and switch SpendGuard **off**. You can also uninstall it first, but that deletes the purchases you logged. Turn **Google Play Protect back on**.
2. Install the new `app-release.apk`. Built on the same computer, it installs over the old one and keeps your purchases.
3. Open SpendGuard. The **Finish setup** panel has one **Allow** button per step:
   1. Notifications
   2. Usage access: find SpendGuard in the list and switch it on
   3. Display over other apps
   4. Photo access ("Allow all")
   5. Don't restrict battery (recommended)
4. Go to **Settings → Test pop-up now**. You should see the glass card at the top of the screen.
5. Open Swiggy. The card appears. Go to the cart and take a screenshot: within a few seconds you get "₹… from your screenshot", and tapping **Save** logs it.
6. If you skip the screenshot: every time you close Swiggy (home screen or another app), you're asked "Did you order something?" about 3 seconds later. Going to GPay, PhonePe, Paytm, a bank app and so on to pay doesn't count as closing: nothing pops up over the payment app, and you're asked once you leave it for anywhere other than Swiggy.

## How it works

| Piece | What it does |
|---|---|
| `service/MonitorService` | A foreground service that polls `UsageStatsManager` every ~1.2 s while the screen is on (every 5 s while off) for "app moved to foreground" events. |
| `service/VisitTracker` | A pure state machine (unit-tested). Opening a tracked app → show the card, at most once every **5 min** per app. **Closing** a tracked app → ask "did you order?" **every time**, 3 s after you land elsewhere. Payment apps (`PAYMENT_APPS`: GPay, PhonePe, Paytm, BHIM, CRED, bank apps) are a hold, not a close: no pop-up is shown over them, and returning to the shopping app continues the same visit. Switching straight to another tracked app asks about the last one when you leave it. Prompts only fire while the screen is on. |
| Performance | The foreground app is checked every 0.7 s while the screen is on (5 s while it's off). The system query and app-name lookups run on a background thread, so the UI and pop-ups don't stutter. |
| `service/PauseGate` + `overlay/PauseScreen` | The food pause: one shared 5-min countdown (saved on the phone so a restart can't reset it), a 30-min free window after it ends or after "guests", and the full-screen glass timer with a countdown ring. Unit-tested. |
| `overlay/GlassOverlay` | The glass pop-ups (`TYPE_APPLICATION_OVERLAY`). On Android 12+ with blur support, the app behind is blurred and the card is a translucent pane with a light rim. Otherwise the pane is more opaque. Tap the card or anywhere outside it to close. |
| `service/ScreenshotWatcher` + `scan/` | Watches MediaStore for new screenshots. `ScreenshotReader` runs ML Kit OCR. `RowGrouper` joins "To Pay" and "₹459" that sit on the same line, and `ReceiptParser` (unit-tested) picks the payable amount ("To Pay" > "Grand Total" > "Order Total" > … > "Total", skipping Item total, Subtotal and Savings). Two screenshots of the same order within 10 min are only offered once. |
| `ui/QuickLogActivity` | A translucent glass sheet for entering the amount, opened from the pop-up or the notification. |
| `ui/…` | The app in glass style, **Mocha** palette (`ui/Glass.kt` → `Mocha`): espresso gradient with blurred mocha/biscuit orbs and a soft diagonal light streak, smoky brown glass cards with cream rims, a cream "latte" card for the month total, cream pill buttons and round app avatars. The overlay pop-ups use the same colours, with the pause line in biscuit italics. |
| `data/…` | Room database (money stored as paise), DataStore settings. Monthly totals are SQL `SUM`/`COUNT` over the local-time month range. |

## Project layout

```
app/src/main/
  AndroidManifest.xml          ordinary permissions only, no INTERNET, no Accessibility
  java/com/spendguard/
    service/   MonitorService, VisitTracker, ScreenshotWatcher, ScreenshotActionReceiver, Permissions, Notifications, BootReceiver
    scan/      ScreenshotReader (ML Kit OCR), ReceiptParser, RowGrouper
    overlay/   GlassOverlay
    data/      Room entities/DAO (+ v1→v2 migration), PurchaseRepository, SettingsStore, AppCatalog
    ui/        Glass components, Home, AppDetail, Settings, QuickLogActivity, PurchaseDialog, BarChart
    util/      Money (₹, Indian grouping), Months, Budget, Csv
app/src/test/  VisitTrackerTest, ReceiptParserTest, UtilTest
```

## Troubleshooting

- **Screenshot taken but nothing offered:** check that Photos says "Allowed" with full access, and that "Read amounts from screenshots" is on. If the total wasn't recognised, you get the "Did you order?" prompt instead. Tell me the label your screen used (e.g. "Amount to be paid") so it can be added to `ReceiptParser.LABELS` with a test.

- **No pop-up at all:** check Settings → Permissions. All of them should say "Allowed", then use **Test pop-up now**.
- **Pop-up stops after a while:** set the battery option to unrestricted. On Xiaomi, Oppo and Vivo phones, also enable "Autostart" for SpendGuard in the phone's own settings.
- **The card looks less blurred than in screenshots:** cross-window blur needs Android 12+ and is turned off by some phones and by battery saver. In that case the card falls back to a more opaque glass pane.

## Tracked apps and pause lines

- The tracked apps are in `data/AppCatalog.kt`. To add one, add a `TrackedApp(packageName, name, colour)` line. The package name is the `id=` part of the app's Play Store URL.
- Toing (`in.swiggy.android.toing`) and Nykaa (`com.fsn.nykaa`) also match **by app name** (`labelMatch`), in case their package name differs on your phone. That also catches Nykaa Fashion. This is why the manifest has a `<queries>` entry for launcher apps.
- The 100 one-liners are in `util/PauseLines.kt`. Edit freely; `PauseLinesAndCatalogTest` checks there are 100 unique ones of 60 characters or less.

## APK size

The release build is small because of three things:
- **R8** (`isMinifyEnabled` + `isShrinkResources`) removes unused code and resources.
- **ML Kit is unbundled.** The text-recognition model and its native code (about 20 MB across CPU types) come from Google Play services instead of being packed in the APK. `AndroidManifest.xml` asks Play services to download the model when the app is installed. On phones without Play services (e.g. Huawei), screenshot reading is unavailable, and you get the "Did you order?" prompt instead.
- **ABI filter:** only arm64-v8a and armeabi-v7a, the code real phones use.
