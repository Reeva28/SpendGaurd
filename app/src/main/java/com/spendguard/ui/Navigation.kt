package com.spendguard.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.spendguard.service.PermissionState
import java.time.YearMonth

@Composable
fun SpendGuardNav(permissions: PermissionState, onPermissionsChanged: () -> Unit) {
    val nav = rememberNavController()
    val vm: MainViewModel = viewModel()
    GlassBackground {
        NavHost(navController = nav, startDestination = "home") {
            composable("home") {
                HomeScreen(
                    vm = vm,
                    permissions = permissions,
                    onPermissionsChanged = onPermissionsChanged,
                    onOpenApp = { pkg, month -> nav.navigate("app/$pkg/$month") },
                    onOpenSettings = { nav.navigate("settings") },
                )
            }
            composable(
                "app/{pkg}/{month}",
                arguments = listOf(
                    navArgument("pkg") { type = NavType.StringType },
                    navArgument("month") { type = NavType.StringType },
                ),
            ) { entry ->
                val pkg = entry.arguments?.getString("pkg").orEmpty()
                val month = entry.arguments?.getString("month")?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
                    ?: YearMonth.now()
                AppDetailScreen(vm = vm, pkg = pkg, month = month, onBack = { nav.popBackStack() })
            }
            composable("settings") {
                SettingsScreen(vm = vm, permissions = permissions, onBack = { nav.popBackStack() })
            }
        }
    }
}
