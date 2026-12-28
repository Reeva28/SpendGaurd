package com.spendguard.ui

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.spendguard.SpendGuardApp
import com.spendguard.data.AppCatalog
import com.spendguard.data.Purchase
import com.spendguard.data.PurchaseSource
import com.spendguard.service.Notifications
import com.spendguard.util.Money
import kotlinx.coroutines.launch

/** Translucent glass sheet opened from the "Did you order?" pop-up or notification. */
class QuickLogActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pkg = intent.getStringExtra(EXTRA_PKG) ?: AppCatalog.apps.first().packageName
        val prefill = intent.getLongExtra(EXTRA_AMOUNT, 0L).takeIf { it > 0 }
        Notifications.cancelAsk(this, pkg)
        val repo = (application as SpendGuardApp).repository
        setContent {
            SpendGuardTheme {
                val scope = rememberCoroutineScope()
                QuickLogSheet(
                    appName = AppCatalog.name(pkg),
                    prefillPaise = prefill,
                    onCancel = { finish() },
                    onSave = { paise, note, fromScreenshot ->
                        scope.launch {
                            repo.insert(
                                Purchase(
                                    packageName = pkg,
                                    amountPaise = paise,
                                    timestamp = System.currentTimeMillis(),
                                    source = if (fromScreenshot) PurchaseSource.SCREENSHOT else PurchaseSource.PROMPT,
                                    note = note,
                                )
                            )
                            finish()
                        }
                    },
                )
            }
        }
    }

    companion object {
        private const val EXTRA_PKG = "pkg"
        private const val EXTRA_AMOUNT = "amount"

        /** [amountPaise] pre-fills the amount (e.g. read from a screenshot). */
        fun intent(context: Context, pkg: String, amountPaise: Long? = null): Intent =
            Intent(context, QuickLogActivity::class.java)
                .putExtra(EXTRA_PKG, pkg)
                .apply { if (amountPaise != null) putExtra(EXTRA_AMOUNT, amountPaise) }
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

        fun pendingIntent(context: Context, pkg: String, amountPaise: Long? = null): PendingIntent =
            PendingIntent.getActivity(
                context, pkg.hashCode(), intent(context, pkg, amountPaise),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
    }
}

@Composable
private fun QuickLogSheet(
    appName: String,
    prefillPaise: Long?,
    onCancel: () -> Unit,
    onSave: (paise: Long, note: String, fromScreenshot: Boolean) -> Unit,
) {
    var amount by remember { mutableStateOf(prefillPaise?.let { Money.toInput(it) } ?: "") }
    var scannedPaise by remember { mutableStateOf(prefillPaise) }
    var scanMessage by remember { mutableStateOf(if (prefillPaise != null) "Read from your screenshot. Check it, then Save." else null) }
    val scan = rememberScreenshotScanner { outcome ->
        when (outcome) {
            is ScanOutcome.Found -> {
                amount = Money.toInput(outcome.amountPaise)
                scannedPaise = outcome.amountPaise
                scanMessage = "Read from your screenshot. Check it, then Save."
            }
            ScanOutcome.NotFound -> scanMessage = "Couldn't find a total on that screenshot. Please type it."
        }
    }
    var note by remember { mutableStateOf("") }
    val parsed = Money.parseRupees(amount)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99160C06))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onCancel)
            .imePadding(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        GlassPanel(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            strong = true,
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Log your $appName order", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount paid (₹)") },
                    singleLine = true,
                    isError = amount.isNotBlank() && parsed == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { parsed?.let { onSave(it, note.trim(), it == scannedPaise) } }),
                    colors = glassFieldColors(),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
                scanMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = GlassColors.TextDim) }
                GlassButton("Scan a screenshot", filled = false, modifier = Modifier.fillMaxWidth(), onClick = scan)
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    colors = glassFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton("Not now", filled = false, modifier = Modifier.weight(1f), onClick = onCancel)
                    GlassButton(
                        "Save",
                        filled = true,
                        enabled = parsed != null,
                        modifier = Modifier.weight(1f),
                        onClick = { parsed?.let { onSave(it, note.trim(), it == scannedPaise) } },
                    )
                }
            }
        }
    }
}
