package com.spendguard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.spendguard.data.AppCatalog
import com.spendguard.data.Purchase
import com.spendguard.data.PurchaseSource
import com.spendguard.util.Money
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Add (initial == null) or edit a purchase. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseDialog(
    initial: Purchase?,
    defaultPkg: String,
    onDismiss: () -> Unit,
    onSave: (Purchase) -> Unit,
) {
    val zone = ZoneId.systemDefault()
    var pkg by remember { mutableStateOf(initial?.packageName ?: defaultPkg) }
    var amount by remember { mutableStateOf(initial?.let { Money.toInput(it.amountPaise) } ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var timestamp by remember { mutableStateOf(initial?.timestamp ?: System.currentTimeMillis()) }
    var appMenu by remember { mutableStateOf(false) }
    var datePicker by remember { mutableStateOf(false) }
    var scanMessage by remember { mutableStateOf<String?>(null) }
    val scan = rememberScreenshotScanner { outcome ->
        scanMessage = when (outcome) {
            is ScanOutcome.Found -> {
                amount = Money.toInput(outcome.amountPaise)
                "Read from your screenshot. Check it, then Save."
            }
            ScanOutcome.NotFound -> "Couldn't find a total on that screenshot."
        }
    }
    val parsed = Money.parseRupees(amount)
    val date = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()

    AlertDialog(
        containerColor = GlassDialogColor,
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add purchase" else "Edit purchase") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box {
                    OutlinedButton(onClick = { appMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("App: ${AppCatalog.name(pkg)}")
                    }
                    DropdownMenu(expanded = appMenu, onDismissRequest = { appMenu = false }) {
                        AppCatalog.apps.forEach { a ->
                            DropdownMenuItem(text = { Text(a.name) }, onClick = {
                                pkg = a.packageName
                                appMenu = false
                            })
                        }
                    }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount (₹)") },
                    singleLine = true,
                    isError = amount.isNotBlank() && parsed == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = glassFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(onClick = scan, modifier = Modifier.fillMaxWidth()) { Text("Scan a screenshot") }
                scanMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = GlassColors.TextDim) }
                OutlinedButton(onClick = { datePicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Date: " + date.format(DateTimeFormatter.ofPattern("d MMM yyyy")))
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    colors = glassFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = parsed != null,
                onClick = {
                    val base = initial ?: Purchase(
                        packageName = pkg, amountPaise = 0, timestamp = timestamp, source = PurchaseSource.MANUAL,
                    )
                    onSave(base.copy(packageName = pkg, amountPaise = parsed ?: 0, timestamp = timestamp, note = note.trim()))
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    if (datePicker) {
        // DatePicker works in UTC midnight millis.
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { datePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val picked: LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        val time: LocalTime = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalTime()
                        timestamp = picked.atTime(time).atZone(zone).toInstant().toEpochMilli()
                    }
                    datePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { datePicker = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = state)
        }
    }
}
