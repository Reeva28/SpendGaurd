package com.spendguard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spendguard.data.AppCatalog
import com.spendguard.data.Purchase
import com.spendguard.data.PurchaseSource
import com.spendguard.util.Money
import com.spendguard.util.Months
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDetailScreen(vm: MainViewModel, pkg: String, month: YearMonth, onBack: () -> Unit) {
    val purchases by remember(pkg, month) { vm.purchasesFor(pkg, month) }.collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<Purchase?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Purchase?>(null) }
    val fmt = remember { DateTimeFormatter.ofPattern("EEE d MMM, h:mm a") }
    val zone = ZoneId.systemDefault()

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("${AppCatalog.name(pkg)} · ${Months.label(month)}", fontWeight = FontWeight.Bold) },
                colors = glassTopBarColors(),
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { adding = true },
                containerColor = FabContainer,
                contentColor = FabContent,
                shape = CircleShape,
            ) { Icon(Icons.Filled.Add, contentDescription = "Add") }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Column(Modifier.padding(16.dp)) {
                    Text(Money.format(purchases.sumOf { it.amountPaise }), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("${purchases.size} orders", style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (purchases.isEmpty()) {
                item {
                    Text(
                        "No purchases recorded this month.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            items(purchases, key = { it.id }) { p ->
                GlassPanel(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(Money.format(p.amountPaise), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(Instant.ofEpochMilli(p.timestamp).atZone(zone).format(fmt), style = MaterialTheme.typography.bodySmall, color = GlassColors.TextDim)
                            if (p.note.isNotBlank()) Text(p.note, style = MaterialTheme.typography.bodySmall)
                        }
                        AssistChip(
                            onClick = {},
                            label = {
                                Text(
                                    when (p.source) {
                                        PurchaseSource.AUTO -> "Auto"
                                        PurchaseSource.SCREENSHOT -> "Screenshot"
                                        PurchaseSource.PROMPT -> "Prompt"
                                        PurchaseSource.MANUAL -> "Manual"
                                    }
                                )
                            },
                        )
                        IconButton(onClick = { editing = p }) { Icon(Icons.Filled.Edit, contentDescription = "Edit") }
                        IconButton(onClick = { deleting = p }) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
                    }
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }

    if (adding || editing != null) {
        PurchaseDialog(
            initial = editing,
            defaultPkg = pkg,
            onDismiss = {
                adding = false
                editing = null
            },
            onSave = {
                vm.save(it)
                adding = false
                editing = null
            },
        )
    }

    deleting?.let { p ->
        AlertDialog(
            containerColor = GlassDialogColor,
            onDismissRequest = { deleting = null },
            title = { Text("Delete purchase?") },
            text = { Text("${Money.format(p.amountPaise)} will be removed from your tracker.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(p)
                    deleting = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}
