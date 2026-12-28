package com.spendguard.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.spendguard.SpendGuardApp
import kotlinx.coroutines.launch

/** Result of scanning a picked screenshot. */
sealed interface ScanOutcome {
    data class Found(val amountPaise: Long) : ScanOutcome
    data object NotFound : ScanOutcome
}

/**
 * Returns a function that opens the system photo picker (no permission needed), reads the chosen
 * screenshot on the phone and reports the amount found.
 */
@Composable
fun rememberScreenshotScanner(onResult: (ScanOutcome) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val callback by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val reader = (context.applicationContext as SpendGuardApp).screenshotReader
        scope.launch {
            val amount = runCatching { reader.scan(uri)?.amountPaise }.getOrNull()
            callback(if (amount != null) ScanOutcome.Found(amount) else ScanOutcome.NotFound)
        }
    }
    return { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}
