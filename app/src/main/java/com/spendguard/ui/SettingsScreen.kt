package com.spendguard.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spendguard.data.AppCatalog
import com.spendguard.service.PermissionState
import com.spendguard.service.Permissions
import com.spendguard.util.Money
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel, permissions: PermissionState, onBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            vm.exportCsv(uri) { ok ->
                Toast.makeText(context, if (ok) "Exported" else "Export failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
                colors = glassTopBarColors(),
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Section("Pop-ups") {
                ToggleRow("SpendGuard on", "Watch your food and shopping apps", settings.monitoringEnabled) {
                    vm.setMonitoringEnabled(it)
                }
                ToggleRow("Spend card when an app opens", "Glass pop-up with this month's spend", settings.popupEnabled) {
                    vm.setPopupEnabled(it)
                }
                ToggleRow(
                    "Read amounts from screenshots",
                    "Screenshot the cart or 'Order placed' screen and SpendGuard offers the amount to save",
                    settings.screenshotScan,
                ) { vm.setScreenshotScan(it) }
                ToggleRow("Ask 'Did you order?' after I leave", "Quick way to log the amount you paid", settings.askToLog) {
                    vm.setAskToLog(it)
                }
                ToggleRow(
                    "5-minute pause on food apps",
                    "Full-screen countdown when Swiggy, Zomato, Toing or EatSure opens. Type 'guests' to skip when ordering for others.",
                    settings.foodPause,
                ) { vm.setFoodPause(it) }
                Spacer(Modifier.height(4.dp))
                GlassButton(
                    "Test pop-up now",
                    filled = true,
                    enabled = permissions.overlay || permissions.notifications,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { vm.testPopup(AppCatalog.apps.first().packageName) },
                )
                if (!permissions.overlay) {
                    Text(
                        "'Display over other apps' is off, so you'll get a normal notification instead of the glass pop-up.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GlassColors.Amber,
                    )
                }
            }

            Section("Permissions") {
                PermissionRow("Notifications", permissions.notifications) {
                    context.startActivity(Permissions.appNotificationSettingsIntent(context))
                }
                PermissionRow("Usage access", permissions.usageAccess) {
                    context.startActivity(Permissions.usageAccessIntent())
                }
                PermissionRow("Display over other apps", permissions.overlay) {
                    context.startActivity(Permissions.overlayIntent(context))
                }
                PermissionRow("Photos (screenshots)", permissions.screenshots) {
                    context.startActivity(Permissions.appDetailsIntent(context))
                }
                PermissionRow("Battery unrestricted", permissions.batteryUnrestricted) {
                    runCatching { context.startActivity(Permissions.batteryIntent(context)) }
                }
            }

            Section("Apps & monthly budgets") {
                AppCatalog.apps.forEach { app ->
                    ToggleRow(app.name, null, app.packageName !in settings.disabledApps) {
                        vm.setAppEnabled(app.packageName, it)
                    }
                    BudgetField(
                        current = settings.budgets[app.packageName],
                        onChange = { vm.setBudget(app.packageName, it) },
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }

            Section("Data") {
                GlassButton(
                    "Export all purchases (CSV)",
                    filled = false,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { exportLauncher.launch("spendguard-${LocalDate.now()}.csv") },
                )
                Text(
                    "Everything stays on this phone. SpendGuard has no internet permission. Screenshots are read on the phone, only when taken in a tracked app, and are never copied.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GlassColors.TextDim,
                )
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun PermissionRow(title: String, granted: Boolean, onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                if (granted) "Allowed" else "Not allowed",
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) GlassColors.Green else GlassColors.Amber,
            )
        }
        GlassButton("Open", filled = false, onClick = onOpen)
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = GlassColors.TextDim)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun BudgetField(current: Long?, onChange: (Long?) -> Unit) {
    var text by remember { mutableStateOf(current?.let { Money.toInput(it) } ?: "") }
    // Sync when the stored value changes from elsewhere (e.g. first load), without fighting the user's typing.
    LaunchedEffect(current) {
        val typed = if (text.isBlank()) null else Money.parseRupees(text)
        if (typed != current) text = current?.let { Money.toInput(it) } ?: ""
    }
    OutlinedTextField(
        value = text,
        onValueChange = { v ->
            text = v
            if (v.isBlank()) onChange(null) else Money.parseRupees(v)?.let(onChange)
        },
        label = { Text("Monthly budget (₹, optional)") },
        singleLine = true,
        colors = glassFieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}
