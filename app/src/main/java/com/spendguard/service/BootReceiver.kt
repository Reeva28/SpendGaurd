package com.spendguard.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.spendguard.SpendGuardApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Restarts the monitor after a reboot or app update, if the user has it switched on. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        val app = context.applicationContext as SpendGuardApp
        CoroutineScope(Dispatchers.Default).launch {
            try {
                if (app.settings.flow.first().monitoringEnabled) MonitorService.start(app)
            } finally {
                pending.finish()
            }
        }
    }
}
