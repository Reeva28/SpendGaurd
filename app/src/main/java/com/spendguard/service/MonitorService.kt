package com.spendguard.service

import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import com.spendguard.SpendGuardApp
import com.spendguard.data.AppCatalog
import com.spendguard.data.AppSettings
import com.spendguard.data.Purchase
import com.spendguard.data.PurchaseSource
import com.spendguard.overlay.GlassOverlay
import com.spendguard.overlay.PauseTimerData
import com.spendguard.overlay.SpendCardData
import com.spendguard.ui.QuickLogActivity
import com.spendguard.util.Budget
import com.spendguard.util.Months
import com.spendguard.util.PauseLines
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

/**
 * Foreground service that checks which app is in front using Usage Access (no Accessibility,
 * no screen reading), then shows the glass spend card / "did you order?" prompt.
 *
 * Only the package name of the foreground app is used; nothing about other apps is stored.
 */
class MonitorService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var overlay: GlassOverlay

    @Volatile
    private var settings = AppSettings()

    private lateinit var tracker: VisitTracker
    private lateinit var screenshots: ScreenshotWatcher
    private var lastQueryEnd = 0L
    private var lastEventTs = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        overlay = GlassOverlay(this)
        tracker = VisitTracker(
            tracked = { AppCatalog.packages - settings.disabledApps },
            ignored = setOf(packageName),
        )
        startInForeground()
        val app = application as SpendGuardApp
        scope.launch { app.settings.flow.collect { settings = it } }
        scope.launch { loop() }
        screenshots = ScreenshotWatcher(this, ::onScreenshot)
        screenshots.start()
        Log.i(TAG, "Monitor started")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_TEST_POPUP) {
            scope.launch { showCard(intent.getStringExtra(EXTRA_PKG) ?: AppCatalog.apps.first().packageName) }
        }
        return START_STICKY
    }

    private fun startInForeground() {
        val n = Notifications.monitor(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(Notifications.ID_MONITOR, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(Notifications.ID_MONITOR, n)
        }
    }

    private suspend fun loop() {
        val power = getSystemService(PowerManager::class.java)
        lastQueryEnd = System.currentTimeMillis() - 5_000
        while (scope.isActive) {
            val now = System.currentTimeMillis()
            if (power.isInteractive && Permissions.hasUsageAccess(this)) {
                runCatching { poll(now) }.onFailure { Log.w(TAG, "poll failed", it) }
            } else {
                lastQueryEnd = now
            }
            // Only while the screen is on, so a pop-up never appears behind the lock screen.
            if (power.isInteractive) tracker.onTick(now).forEach { handle(it) }
            delay(if (power.isInteractive) POLL_MS else IDLE_POLL_MS)
        }
    }

    private suspend fun poll(now: Long) {
        // The system query and app-name lookups run off the main thread so the UI and pop-ups never stutter.
        val resumed = withContext(Dispatchers.Default) { readForegroundEvents(now) }
        resumed.forEach { (pkg, ts) -> tracker.onForeground(pkg, ts).forEach { handle(it) } }
    }

    /** "App moved to foreground" events since the last poll, as (tracked-app package, time). */
    private fun readForegroundEvents(now: Long): List<Pair<String, Long>> {
        val usm = getSystemService(UsageStatsManager::class.java)
        // Overlap the window slightly: events can be written a little late.
        val events = usm.queryEvents(lastQueryEnd - 2_000, now)
        lastQueryEnd = now
        val out = ArrayList<Pair<String, Long>>()
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            @Suppress("DEPRECATION")
            val isResume = e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND // == ACTIVITY_RESUMED
            if (!isResume || e.timeStamp <= lastEventTs) continue
            lastEventTs = e.timeStamp
            out += trackedPackageFor(e.packageName) to e.timeStamp
        }
        return out
    }

    /** Installed-app names, looked up once per package (only needed for apps matched by name, e.g. Nykaa). */
    private val labelCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val noLabel = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<String, Boolean>())

    /** Maps a foreground package to the tracked app it belongs to (aliases, name match); otherwise unchanged. */
    private fun trackedPackageFor(pkg: String): String {
        AppCatalog.find(pkg)?.let { return it.packageName }
        if (pkg == packageName) return pkg
        val label = labelCache[pkg] ?: if (pkg in noLabel) null else runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        }.getOrNull().also { if (it != null) labelCache[pkg] = it else noLabel += pkg }
        return AppCatalog.resolve(pkg, label) ?: pkg
    }

    private suspend fun handle(action: VisitAction) {
        val s = settings
        when (action) {
            is VisitAction.HidePopup -> overlay.hide()
            is VisitAction.Entered -> maybePause(action.packageName)
            is VisitAction.ShowCard -> {
                Notifications.cancelAsk(this, action.packageName)
                // The pause screen already shows this month's spend; don't stack a card on it.
                if (s.popupEnabled && !overlay.isPauseShowing) showCard(action.packageName)
            }
            is VisitAction.AskToLog -> {
                // No "did you order?" if the pause was still running the whole time (nothing could be ordered).
                val pausing = AppCatalog.isFood(action.packageName) && pauseGate.isPausing(System.currentTimeMillis())
                if (s.askToLog && !pausing) ask(action.packageName)
            }
        }
    }

    // ---- 5-minute pause on food apps ----

    private val pausePrefs by lazy { getSharedPreferences("food_pause", MODE_PRIVATE) }
    private val pauseGate by lazy {
        PauseGate(
            state = PauseGate.State(
                endsAt = pausePrefs.getLong("ends_at", 0L).takeIf { it > 0 },
                freeUntil = pausePrefs.getLong("free_until", 0L),
            )
        )
    }

    private fun savePauseState() {
        val st = pauseGate.state
        pausePrefs.edit().putLong("ends_at", st.endsAt ?: 0L).putLong("free_until", st.freeUntil).apply()
    }

    private suspend fun maybePause(pkg: String) {
        if (!settings.foodPause || !AppCatalog.isFood(pkg) || !Settings.canDrawOverlays(this)) return
        val now = System.currentTimeMillis()
        val decision = pauseGate.onFoodAppOpened(now)
        savePauseState()
        if (decision !is PauseGate.Decision.Pause) return
        val cur = (application as SpendGuardApp).repository.totalForApp(pkg, YearMonth.now())
        overlay.showPauseTimer(
            PauseTimerData(
                appName = AppCatalog.name(pkg),
                endsAt = decision.endsAt,
                totalMs = PAUSE_MS,
                monthTotalPaise = cur.totalPaise,
                monthCount = cur.count,
                pauseLine = PauseLines.nextLine(this),
            ),
            onGuests = { pauseGate.bypass(System.currentTimeMillis()); savePauseState() },
            onFinished = { pauseGate.isPausing(System.currentTimeMillis()); savePauseState() },
            onSkip = { goHome() },
        )
    }

    /** "Not today": leave the food app for the home screen (the countdown keeps running). */
    private fun goHome() {
        runCatching {
            startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { Log.w(TAG, "Could not go home", it) }
    }

    private suspend fun showCard(pkg: String) {
        val repo = (application as SpendGuardApp).repository
        val month = YearMonth.now()
        val prevMonth = month.minusMonths(1)
        val cur = repo.totalForApp(pkg, month)
        val prev = repo.totalForApp(pkg, prevMonth)
        val budget = settings.budgets[pkg]
        val data = SpendCardData(
            appName = AppCatalog.name(pkg),
            appColor = AppCatalog.find(pkg)?.color ?: 0xFF888888,
            monthName = Months.monthName(month),
            monthTotalPaise = cur.totalPaise,
            monthCount = cur.count,
            prevMonthShort = Months.shortLabel(prevMonth),
            prevTotalPaise = prev.totalPaise,
            prevCount = prev.count,
            budgetPaise = budget,
            budgetStatus = Budget.status(cur.totalPaise, budget),
            pauseLine = PauseLines.nextLine(this),
        )
        if (Settings.canDrawOverlays(this)) {
            overlay.showSpendCard(data)
        } else {
            Notifications.spend(
                this, pkg, "${data.appName} · ${data.monthName}",
                Notifications.spendBody(cur.totalPaise, cur.count) + "\n" + data.pauseLine,
            )
        }
    }

    private fun ask(pkg: String) {
        if (Settings.canDrawOverlays(this)) {
            overlay.showAskToLog(
                appName = AppCatalog.name(pkg),
                appColor = AppCatalog.find(pkg)?.color ?: 0xFF888888,
                onLog = { startActivity(QuickLogActivity.intent(this, pkg)) },
                onTimeout = { Notifications.askToLog(this, pkg) },
            )
        } else {
            Notifications.askToLog(this, pkg)
        }
    }

    /**
     * A screenshot was taken. Only if a tracked app was in front (or just left) is it read, on the
     * phone, for the amount paid. The user then confirms with one tap; nothing is saved silently.
     */
    private fun onScreenshot(uri: Uri, takenAtMs: Long) {
        if (!settings.screenshotScan) return
        val now = System.currentTimeMillis()
        val pkg = tracker.recentTrackedApp(now, SCREENSHOT_WINDOW_MS) ?: return
        // Claim this visit straight away so "did you order?" doesn't pop up while the screenshot is read.
        tracker.cancelPending(pkg)
        val app = application as SpendGuardApp
        scope.launch {
            val result = runCatching { app.screenshotReader.scan(uri) }
                .onFailure { Log.w(TAG, "Screenshot scan failed", it) }
                .getOrNull()
            Notifications.cancelAsk(this@MonitorService, pkg)
            if (result == null) {
                // Couldn't find an amount: fall back to the normal "did you order?" prompt.
                if (settings.askToLog) ask(pkg)
                return@launch
            }
            if (app.repository.hasSimilarSince(pkg, result.amountPaise, now - DEDUPE_MS)) return@launch
            offerFoundAmount(pkg, result.amountPaise, takenAtMs)
        }
    }

    private fun offerFoundAmount(pkg: String, amountPaise: Long, takenAtMs: Long) {
        if (Settings.canDrawOverlays(this)) {
            overlay.showFoundAmount(
                appName = AppCatalog.name(pkg),
                appColor = AppCatalog.find(pkg)?.color ?: 0xFF888888,
                amountPaise = amountPaise,
                onSave = { saveFromScreenshot(pkg, amountPaise, takenAtMs) },
                onEdit = { startActivity(QuickLogActivity.intent(this, pkg, amountPaise)) },
                onTimeout = { Notifications.foundAmount(this, pkg, amountPaise, takenAtMs) },
            )
        } else {
            Notifications.foundAmount(this, pkg, amountPaise, takenAtMs)
        }
    }

    private fun saveFromScreenshot(pkg: String, amountPaise: Long, takenAtMs: Long) {
        val repo = (application as SpendGuardApp).repository
        scope.launch {
            val id = repo.insert(
                Purchase(packageName = pkg, amountPaise = amountPaise, timestamp = takenAtMs, source = PurchaseSource.SCREENSHOT)
            )
            overlay.showSaved(AppCatalog.name(pkg), amountPaise) { scope.launch { repo.delete(id) } }
        }
    }

    override fun onDestroy() {
        if (::screenshots.isInitialized) screenshots.stop()
        overlay.hide()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "SpendGuardMonitor"
        private const val POLL_MS = 700L
        private const val PAUSE_MS = 5 * 60_000L
        private const val IDLE_POLL_MS = 5_000L
        private const val SCREENSHOT_WINDOW_MS = 2 * 60_000L
        private const val DEDUPE_MS = 10 * 60_000L
        const val ACTION_TEST_POPUP = "com.spendguard.TEST_POPUP"
        const val EXTRA_PKG = "pkg"

        fun start(context: Context) {
            if (!Permissions.hasUsageAccess(context)) return
            runCatching {
                context.startForegroundService(Intent(context, MonitorService::class.java))
            }.onFailure { Log.w(TAG, "Could not start monitor", it) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MonitorService::class.java))
        }

        fun testPopup(context: Context, pkg: String) {
            context.startForegroundService(
                Intent(context, MonitorService::class.java).setAction(ACTION_TEST_POPUP).putExtra(EXTRA_PKG, pkg)
            )
        }
    }
}
