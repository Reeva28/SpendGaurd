package com.spendguard.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.spendguard.SpendGuardApp
import com.spendguard.service.MonitorService
import com.spendguard.service.PermissionState
import com.spendguard.service.Permissions
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var permissions by mutableStateOf(PermissionState())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SpendGuardTheme {
                SpendGuardNav(permissions = permissions, onPermissionsChanged = ::refresh)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    /** Re-read permissions (user may have just come back from Settings) and (re)start the monitor. */
    private fun refresh() {
        permissions = Permissions.read(this)
        lifecycleScope.launch {
            val settings = (application as SpendGuardApp).settings.flow.first()
            if (settings.monitoringEnabled && permissions.canMonitor) MonitorService.start(this@MainActivity)
        }
    }
}

@Composable
fun SpendGuardTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = GlassColorScheme) {
        // Screens sit on a transparent Scaffold over the glass background, so set light text explicitly.
        CompositionLocalProvider(LocalContentColor provides GlassColors.Text, content = content)
    }
}
