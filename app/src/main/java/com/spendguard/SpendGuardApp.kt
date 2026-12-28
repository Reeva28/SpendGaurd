package com.spendguard

import android.app.Application
import com.spendguard.data.AppDatabase
import com.spendguard.data.PurchaseRepository
import com.spendguard.data.SettingsStore
import com.spendguard.scan.ScreenshotReader
import com.spendguard.service.Notifications

/** Simple manual dependency container shared by the UI and the monitor service. */
class SpendGuardApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.get(this) }
    val repository: PurchaseRepository by lazy { PurchaseRepository(database.purchaseDao()) }
    val settings: SettingsStore by lazy { SettingsStore(this) }
    val screenshotReader: ScreenshotReader by lazy { ScreenshotReader(this) }

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
    }
}
