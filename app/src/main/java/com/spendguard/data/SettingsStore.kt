package com.spendguard.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

data class AppSettings(
    /** Watch for tracked apps being opened (runs the background monitor). */
    val monitoringEnabled: Boolean = true,
    /** Show the glass spend card when a tracked app opens. */
    val popupEnabled: Boolean = true,
    /** After leaving a tracked app, ask "Did you order?" to log the amount. */
    val askToLog: Boolean = true,
    /** Read the amount from screenshots taken in a tracked app. */
    val screenshotScan: Boolean = true,
    /** Full-screen 5-minute pause when a food app opens. */
    val foodPause: Boolean = true,
    val disabledApps: Set<String> = emptySet(),
    /** Monthly budget per package, in paise. Missing = no budget. */
    val budgets: Map<String, Long> = emptyMap(),
)

class SettingsStore(private val context: Context) {
    private val monitoringKey = booleanPreferencesKey("monitoring_enabled")
    private val popupKey = booleanPreferencesKey("overlay_enabled")
    private val askKey = booleanPreferencesKey("ask_to_log")
    private val screenshotKey = booleanPreferencesKey("screenshot_scan")
    private val foodPauseKey = booleanPreferencesKey("food_pause")
    private val disabledKey = stringSetPreferencesKey("disabled_apps")
    private fun budgetKey(pkg: String): Preferences.Key<Long> = longPreferencesKey("budget_$pkg")

    val flow: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            monitoringEnabled = p[monitoringKey] ?: true,
            popupEnabled = p[popupKey] ?: true,
            askToLog = p[askKey] ?: true,
            screenshotScan = p[screenshotKey] ?: true,
            foodPause = p[foodPauseKey] ?: true,
            disabledApps = p[disabledKey] ?: emptySet(),
            budgets = AppCatalog.packages.mapNotNull { pkg -> p[budgetKey(pkg)]?.let { pkg to it } }.toMap(),
        )
    }

    suspend fun setMonitoringEnabled(value: Boolean) {
        context.dataStore.edit { it[monitoringKey] = value }
    }

    suspend fun setPopupEnabled(value: Boolean) {
        context.dataStore.edit { it[popupKey] = value }
    }

    suspend fun setAskToLog(value: Boolean) {
        context.dataStore.edit { it[askKey] = value }
    }

    suspend fun setScreenshotScan(value: Boolean) {
        context.dataStore.edit { it[screenshotKey] = value }
    }

    suspend fun setFoodPause(value: Boolean) {
        context.dataStore.edit { it[foodPauseKey] = value }
    }

    suspend fun setAppEnabled(pkg: String, enabled: Boolean) {
        context.dataStore.edit {
            val current = it[disabledKey] ?: emptySet()
            it[disabledKey] = if (enabled) current - pkg else current + pkg
        }
    }

    suspend fun setBudget(pkg: String, paise: Long?) {
        context.dataStore.edit { prefs ->
            val key = budgetKey(pkg)
            if (paise == null || paise <= 0) {
                prefs.remove(key)
            } else {
                prefs[key] = paise
            }
            Unit
        }
    }
}
