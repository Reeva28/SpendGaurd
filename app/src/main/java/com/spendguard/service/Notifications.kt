package com.spendguard.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import com.spendguard.R
import com.spendguard.data.AppCatalog
import com.spendguard.ui.MainActivity
import com.spendguard.ui.QuickLogActivity
import com.spendguard.util.Money

object Notifications {
    const val CHANNEL_MONITOR = "monitor"
    const val CHANNEL_ALERTS = "alerts"
    const val ID_MONITOR = 1
    private const val ID_ALERT_BASE = 1000

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_MONITOR, "Background monitor", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Required by Android while SpendGuard watches for shopping apps"
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, "Spend alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Monthly spend reminders and 'did you order?' prompts"
            }
        )
    }

    fun monitor(context: Context): Notification {
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(context, CHANNEL_MONITOR)
            .setSmallIcon(R.drawable.ic_stat_spendguard)
            .setContentTitle("SpendGuard is on")
            .setContentText("Watching for " + AppCatalog.apps.joinToString(", ") { it.name })
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    /** Fallback when "Display over other apps" is not allowed. */
    fun spend(context: Context, pkg: String, title: String, body: String) {
        if (!Permissions.hasNotifications(context)) return
        val open = PendingIntent.getActivity(
            context, pkg.hashCode(), Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val n = Notification.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_spendguard)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(60_000)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(ID_ALERT_BASE + (pkg.hashCode() and 0xff), n)
    }

    fun askToLog(context: Context, pkg: String) {
        if (!Permissions.hasNotifications(context)) return
        val name = AppCatalog.name(pkg)
        val n = Notification.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_spendguard)
            .setContentTitle("Did you order on $name?")
            .setContentText("Tap to log the amount so your monthly total stays right.")
            .setContentIntent(QuickLogActivity.pendingIntent(context, pkg))
            .setAutoCancel(true)
            .setTimeoutAfter(6 * 60 * 60_000L)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(askId(pkg), n)
    }

    /** "₹459 on Swiggy?" with Save / Edit actions (when the glass card was missed or can't be shown). */
    fun foundAmount(context: Context, pkg: String, amountPaise: Long, takenAtMs: Long) {
        if (!Permissions.hasNotifications(context)) return
        val name = AppCatalog.name(pkg)
        val icon = Icon.createWithResource(context, R.drawable.ic_stat_spendguard)
        val save = ScreenshotActionReceiver.savePendingIntent(context, pkg, amountPaise, takenAtMs)
        val edit = QuickLogActivity.pendingIntent(context, pkg, amountPaise)
        val n = Notification.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_spendguard)
            .setContentTitle("${Money.format(amountPaise)} on $name?")
            .setContentText("Found in your screenshot. Add it to this month's total?")
            .setContentIntent(edit)
            .addAction(Notification.Action.Builder(icon, "Save ${Money.format(amountPaise)}", save).build())
            .addAction(Notification.Action.Builder(icon, "Edit", edit).build())
            .setAutoCancel(true)
            .setTimeoutAfter(6 * 60 * 60_000L)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(askId(pkg), n)
    }

    fun cancelAsk(context: Context, pkg: String) {
        context.getSystemService(NotificationManager::class.java).cancel(askId(pkg))
    }

    fun askId(pkg: String) = ID_ALERT_BASE + 500 + (pkg.hashCode() and 0xff)

    fun spendBody(totalPaise: Long, count: Int): String =
        "${Money.format(totalPaise)} spent this month across " + (if (count == 1) "1 order" else "$count orders")
}
