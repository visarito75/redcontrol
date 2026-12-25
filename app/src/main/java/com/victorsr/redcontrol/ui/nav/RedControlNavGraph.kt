package com.victorsr.redcontrol.ui.nav

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.victorsr.redcontrol.ui.MainViewModel
import com.victorsr.redcontrol.ui.connection.ConnectionScreen
import com.victorsr.redcontrol.ui.dashboard.IpMapScreen
import com.victorsr.redcontrol.ui.devices.DeviceFormScreen
import com.victorsr.redcontrol.ui.scanner.ScannerScreen

object Routes {
    const val CONNECTION = "connection"
    const val DASHBOARD = "dashboard"
    const val DEVICE_FORM = "device_form"          // ?ip=..&mac=..
    const val SCANNER = "scanner"
}

@Composable
fun RedControlNavGraph(viewModel: MainViewModel) {
    val nav = rememberNavController()
    val start = if (viewModel.isLinked()) Routes.DASHBOARD else Routes.CONNECTION

    NavHost(navController = nav, startDestination = start) {
        composable(Routes.CONNECTION) {
            ConnectionScreen(
                viewModel = viewModel,
                onLinked = {
                    nav.navigate(Routes.DASHBOARD) {
                        popUpTo(Routes.CONNECTION) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.DASHBOARD) {
            IpMapScreen(
                viewModel = viewModel,
                onAddDevice = { nav.navigate("${Routes.DEVICE_FORM}?ip=&mac=") },
                onScanner = { nav.navigate(Routes.SCANNER) },
                onSettings = { nav.navigate(Routes.CONNECTION) },
            )
        }
        composable("${Routes.DEVICE_FORM}?ip={ip}&mac={mac}") { entry ->
            DeviceFormScreen(
                viewModel = viewModel,
                prefillIp = entry.arguments?.getString("ip").orEmpty(),
                prefillMac = entry.arguments?.getString("mac").orEmpty(),
                onDone = { nav.popBackStack() },
            )
        }
        composable(Routes.SCANNER) {
            ScannerScreen(
                viewModel = viewModel,
                onRegister = { ip, mac -> nav.navigate("${Routes.DEVICE_FORM}?ip=$ip&mac=$mac") },
                onBack = { nav.popBackStack() },
            )
        }
    }
}
