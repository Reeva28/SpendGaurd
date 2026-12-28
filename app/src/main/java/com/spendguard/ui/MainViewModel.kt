package com.spendguard.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.spendguard.SpendGuardApp
import com.spendguard.data.AppSettings
import com.spendguard.data.AppTotal
import com.spendguard.data.Purchase
import com.spendguard.service.MonitorService
import com.spendguard.util.Csv
import com.spendguard.util.Months
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SpendGuardApp
    private val repo = app.repository
    private val settingsStore = app.settings

    private val _month = MutableStateFlow(YearMonth.now())
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    val totals: StateFlow<List<AppTotal>> = _month
        .flatMapLatest { repo.totalsByApp(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Total per month for the 6 months ending at the selected month (oldest first). */
    val chart: StateFlow<List<Pair<YearMonth, Long>>> = _month
        .flatMapLatest { end ->
            val months = Months.lastN(end, CHART_MONTHS)
            repo.purchasesBetween(months.first(), end).map { Months.totalsPerMonth(it, months, ZoneId.systemDefault()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<AppSettings> = settingsStore.flow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun purchasesFor(pkg: String, month: YearMonth): Flow<List<Purchase>> = repo.purchasesFor(pkg, month)

    fun previousMonth() {
        _month.value = _month.value.minusMonths(1)
    }

    fun nextMonth() {
        if (_month.value < YearMonth.now()) _month.value = _month.value.plusMonths(1)
    }

    fun save(p: Purchase) = viewModelScope.launch {
        if (p.id == 0L) repo.insert(p) else repo.update(p)
    }

    fun delete(p: Purchase) = viewModelScope.launch { repo.delete(p.id) }

    fun setMonitoringEnabled(v: Boolean) = viewModelScope.launch {
        settingsStore.setMonitoringEnabled(v)
        if (v) MonitorService.start(app) else MonitorService.stop(app)
    }

    fun setPopupEnabled(v: Boolean) = viewModelScope.launch { settingsStore.setPopupEnabled(v) }
    fun setAskToLog(v: Boolean) = viewModelScope.launch { settingsStore.setAskToLog(v) }
    fun setFoodPause(v: Boolean) = viewModelScope.launch { settingsStore.setFoodPause(v) }
    fun setScreenshotScan(v: Boolean) = viewModelScope.launch { settingsStore.setScreenshotScan(v) }
    fun setAppEnabled(pkg: String, v: Boolean) = viewModelScope.launch { settingsStore.setAppEnabled(pkg, v) }
    fun setBudget(pkg: String, paise: Long?) = viewModelScope.launch { settingsStore.setBudget(pkg, paise) }

    /** Shows the real glass pop-up for [pkg] right now, to check it works on this phone. */
    fun testPopup(pkg: String) = MonitorService.testPopup(app, pkg)

    /** Writes all purchases as CSV to a user-chosen document. Calls [done] with success flag. */
    fun exportCsv(uri: Uri, done: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = runCatching {
            val csv = Csv.purchases(repo.all(), ZoneId.systemDefault())
            withContext(Dispatchers.IO) {
                app.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                    ?: error("Cannot open output")
            }
        }.isSuccess
        done(ok)
    }

    companion object {
        const val CHART_MONTHS = 6
    }
}
