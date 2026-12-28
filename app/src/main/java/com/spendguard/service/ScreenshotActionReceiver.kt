package com.spendguard.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.spendguard.SpendGuardApp
import com.spendguard.data.Purchase
import com.spendguard.data.PurchaseSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Handles the "Save ₹459" button on the screenshot notification without opening the app. */
class ScreenshotActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SAVE) return
        val pkg = intent.getStringExtra(EXTRA_PKG) ?: return
        val amount = intent.getLongExtra(EXTRA_AMOUNT, 0L).takeIf { it > 0 } ?: return
        val takenAt = intent.getLongExtra(EXTRA_TAKEN_AT, System.currentTimeMillis())
        context.getSystemService(NotificationManager::class.java).cancel(Notifications.askId(pkg))
        val pending = goAsync()
        val app = context.applicationContext as SpendGuardApp
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.repository.insert(
                    Purchase(packageName = pkg, amountPaise = amount, timestamp = takenAt, source = PurchaseSource.SCREENSHOT)
                )
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_SAVE = "com.spendguard.SAVE_SCREENSHOT_AMOUNT"
        private const val EXTRA_PKG = "pkg"
        private const val EXTRA_AMOUNT = "amount"
        private const val EXTRA_TAKEN_AT = "taken_at"

        fun savePendingIntent(context: Context, pkg: String, amountPaise: Long, takenAtMs: Long): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                pkg.hashCode(),
                Intent(context, ScreenshotActionReceiver::class.java)
                    .setAction(ACTION_SAVE)
                    .putExtra(EXTRA_PKG, pkg)
                    .putExtra(EXTRA_AMOUNT, amountPaise)
                    .putExtra(EXTRA_TAKEN_AT, takenAtMs),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
    }
}
