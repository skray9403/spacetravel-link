package com.skray9403.spacetravellink.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.skray9403.spacetravellink.ui.screens.ControlsScreen
import com.skray9403.spacetravellink.ui.screens.DeviceScreen
import com.skray9403.spacetravellink.ui.screens.GaiaDebugScreen
import com.skray9403.spacetravellink.ui.screens.PeqScreen

private enum class NavDestination(val label: String, val icon: ImageVector) {
    DEVICE("Device", Icons.Rounded.Headphones),
    PEQ("PEQ", Icons.Rounded.GraphicEq),
    CONTROLS("Controls", Icons.Rounded.Tune),
    LAB("GAIA Lab", Icons.Rounded.BugReport),
}

@Composable
fun SpaceTravelApp(vm: SpaceTravelViewModel = viewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    var currentDest by remember { mutableStateOf(NavDestination.DEVICE) }
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val needed = listOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
            ).filter {
                ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
            }
            if (needed.isNotEmpty()) {
                permissionLauncher.launch(needed.toTypedArray())
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("SpaceTravel Link") },
            )
        },
        bottomBar = {
            NavigationBar {
                NavDestination.entries.forEach { dest ->
                    NavigationBarItem(
                        selected = currentDest == dest,
                        onClick = { currentDest = dest },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            AnimatedContent(targetState = currentDest, label = "tab_transition") { dest ->
                when (dest) {
                    NavDestination.DEVICE -> DeviceScreen(
                        state = state,
                        pairedDevicesProvider = vm::pairedDevices,
                        onConnect = vm::connect,
                        onDisconnect = vm::disconnect,
                        onEnableDemo = vm::enableDemoMode,
                        onRefresh = vm::refreshAll,
                        onSelectAnc = vm::setAncMode,
                        onSelectPreset = vm::selectPreset,
                    )
                    NavDestination.PEQ -> PeqScreen(
                        state = state,
                        onUpdateBand = vm::updateBand,
                        onSetAutoPreGain = vm::setAutoPreGain,
                        onSetManualPreGain = vm::setManualPreGain,
                        onResetFlat = vm::resetPeqFlat,
                        onImportAutoEq = vm::importAutoEq,
                        onExportAutoEq = vm::exportAutoEq,
                        onApply = vm::applyPeqToDevice,
                    )
                    NavDestination.CONTROLS -> ControlsScreen(
                        state = state,
                        onSelectGain = vm::setGainLevel,
                        onToggleGameMode = vm::setGameMode,
                        onToggleDualDevice = vm::setDualDevice,
                    )
                    NavDestination.LAB -> GaiaDebugScreen(
                        state = state,
                        onSendRaw = vm::sendRawGaia,
                    )
                }
            }
        }
    }
}
