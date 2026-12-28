package com.spendguard.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spendguard.data.AppCatalog
import com.spendguard.data.AppTotal
import com.spendguard.service.PermissionState
import com.spendguard.service.Permissions
import com.spendguard.util.Budget
import com.spendguard.util.BudgetStatus
import com.spendguard.util.Money
import com.spendguard.util.Months
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: MainViewModel,
    permissions: PermissionState,
    onPermissionsChanged: () -> Unit,
    onOpenApp: (String, YearMonth) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val month by vm.month.collectAsStateWithLifecycle()
    val totals by vm.totals.collectAsStateWithLifecycle()
    val chart by vm.chart.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }

    val byPkg = totals.associateBy { it.packageName }
    val monthTotal = totals.sumOf { it.totalPaise }
    val monthCount = totals.sumOf { it.count }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("SpendGuard", fontWeight = FontWeight.Bold) },
                colors = glassTopBarColors(),
                actions = {
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, contentDescription = "Settings") }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = FabContainer,
                contentColor = FabContent,
                shape = CircleShape,
            ) { Icon(Icons.Filled.Add, contentDescription = "Add purchase") }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!permissions.allRequired) {
                item { SetupPanel(permissions, onPermissionsChanged) }
            }
            item {
                MonthSwitcher(month = month, onPrev = vm::previousMonth, onNext = vm::nextMonth)
            }
            item {
                // Headline card: the light "latte" glass card, like the cream card in ui_inspo.jpg.
                GlassPanel(Modifier.fillMaxWidth().padding(horizontal = 16.dp), cream = true) {
                    Column(Modifier.padding(22.dp)) {
                        Text("Spent in ${Months.monthName(month)}", style = MaterialTheme.typography.labelLarge, color = GlassColors.InkOnCreamDim)
                        Text(Money.format(monthTotal), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                        Text(
                            if (monthCount == 1) "1 order across your apps" else "$monthCount orders across your apps",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GlassColors.InkOnCreamDim,
                        )
                        Spacer(Modifier.height(18.dp))
                        BarChart(data = chart, selected = month, barColor = Mocha.Coffee)
                    }
                }
            }
            items(AppCatalog.apps, key = { it.packageName }) { app ->
                val t = byPkg[app.packageName] ?: AppTotal(app.packageName, 0, 0)
                AppRow(
                    name = app.name,
                    color = Color(app.color),
                    total = t,
                    budget = settings.budgets[app.packageName],
                    disabled = app.packageName in settings.disabledApps,
                    onClick = { onOpenApp(app.packageName, month) },
                )
            }
            item { Spacer(Modifier.height(88.dp)) }
        }
    }

    if (showAdd) {
        PurchaseDialog(
            initial = null,
            defaultPkg = AppCatalog.apps.first().packageName,
            onDismiss = { showAdd = false },
            onSave = {
                vm.save(it)
                showAdd = false
            },
        )
    }
}

@Composable
fun MonthSwitcher(month: YearMonth, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = onPrev) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
        }
        Text(Months.label(month), style = MaterialTheme.typography.titleMedium)
        IconButton(onClick = onNext, enabled = month < YearMonth.now()) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
        }
    }
}

@Composable
private fun AppRow(
    name: String,
    color: Color,
    total: AppTotal,
    budget: Long?,
    disabled: Boolean,
    onClick: () -> Unit,
) {
    GlassPanel(Modifier.fillMaxWidth().padding(horizontal = 16.dp), onClick = onClick) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Round "avatar" with the app's initial, tinted with its brand colour.
                Box(
                    Modifier.size(40.dp).clip(CircleShape)
                        .background(color.copy(alpha = 0.85f))
                        .border(1.dp, Color(0x59F3E9DD), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(name.take(1), color = Mocha.Cream, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    val orders = if (total.count == 1) "1 order" else "${total.count} orders"
                    Text(
                        if (disabled) "$orders · tracking off" else orders,
                        style = MaterialTheme.typography.bodySmall,
                        color = GlassColors.TextDim,
                    )
                }
                Text(Money.format(total.totalPaise), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            if (budget != null) {
                Spacer(Modifier.height(10.dp))
                val barColor = when (Budget.status(total.totalPaise, budget)) {
                    BudgetStatus.OVER -> GlassColors.Red
                    BudgetStatus.NEAR -> GlassColors.Amber
                    else -> GlassColors.Green
                }
                Box(
                    Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0x26F3E9DD))
                ) {
                    Box(
                        Modifier.fillMaxWidth(Budget.fraction(total.totalPaise, budget)).height(6.dp)
                            .clip(RoundedCornerShape(3.dp)).background(barColor)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "${Money.format(total.totalPaise)} of ${Money.format(budget)} budget",
                    style = MaterialTheme.typography.bodySmall,
                    color = GlassColors.TextDim,
                )
            }
        }
    }
}

/** One-time setup: three ordinary permissions (no Accessibility, no restricted settings). */
@Composable
private fun SetupPanel(p: PermissionState, onChanged: () -> Unit) {
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // If Android no longer shows the dialog (denied before), send the user to the app's notification settings.
        if (!granted) context.startActivity(Permissions.appNotificationSettingsIntent(context))
        onChanged()
    }
    val photoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) context.startActivity(Permissions.appDetailsIntent(context))
        onChanged()
    }
    GlassPanel(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Finish setup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "SpendGuard only needs to know which app is open. It never reads your screen, so payment apps keep working normally.",
                style = MaterialTheme.typography.bodySmall,
                color = GlassColors.TextDim,
            )
            SetupStep("Allow notifications", "Monthly spend alerts and 'did you order?' reminders", p.notifications) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    context.startActivity(Permissions.appNotificationSettingsIntent(context))
                }
            }
            SetupStep("Allow usage access", "Find SpendGuard in the list and switch it on", p.usageAccess) {
                context.startActivity(Permissions.usageAccessIntent())
            }
            SetupStep("Display over other apps", "Needed for the glass pop-up on top of Swiggy, Amazon…", p.overlay) {
                context.startActivity(Permissions.overlayIntent(context))
            }
            SetupStep(
                "Allow photo access",
                "Reads the amount from screenshots you take in Swiggy, Amazon… (choose 'Allow all')",
                p.screenshots,
            ) {
                photoLauncher.launch(Permissions.screenshotPermission)
            }
            SetupStep("Don't restrict battery (recommended)", "Stops the phone from closing SpendGuard in the background", p.batteryUnrestricted) {
                runCatching { context.startActivity(Permissions.batteryIntent(context)) }
            }
        }
    }
}

@Composable
private fun SetupStep(title: String, subtitle: String, done: Boolean, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = GlassColors.TextDim)
        }
        Spacer(Modifier.width(10.dp))
        if (done) {
            Icon(Icons.Filled.Check, contentDescription = "Done", tint = GlassColors.Green)
        } else {
            GlassButton("Allow", filled = true, onClick = onClick)
        }
    }
}
