package com.skray9403.spacetravellink.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.skray9403.spacetravellink.IncomingEqHook
import com.skray9403.spacetravellink.protocol.ConnectionStatus
import com.skray9403.spacetravellink.ui.components.FloatingPillTopChrome
import com.skray9403.spacetravellink.ui.components.MorphingBottomDock
import com.skray9403.spacetravellink.ui.components.RootTab
import com.skray9403.spacetravellink.ui.screens.ControlsScreen
import com.skray9403.spacetravellink.ui.screens.DeviceScreen
import com.skray9403.spacetravellink.ui.screens.GaiaDebugScreen
import com.skray9403.spacetravellink.ui.screens.PeqScreen
import kotlinx.coroutines.CancellationException
import kotlin.math.min
import kotlin.math.pow

@Composable
fun SpaceTravelApp(
    pendingEqHook: IncomingEqHook? = null,
    onEqHookConsumed: () -> Unit = {},
    vm: SpaceTravelViewModel = viewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val isRinging by vm.isRinging.collectAsStateWithLifecycle()
    val finderChannel by vm.finderChannel.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableStateOf(RootTab.DEVICE) }
    var isLabOpen by remember { mutableStateOf(false) }
    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    vm.setForegroundActive(true)
                    vm.autoDetectAndConnect()
                }
                Lifecycle.Event.ON_PAUSE -> vm.setForegroundActive(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            vm.setForegroundActive(false)
        }
    }

    DisposableEffect(isLabOpen) {
        vm.setLoggingEnabled(isLabOpen)
        onDispose { vm.setLoggingEnabled(false) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { vm.autoDetectAndConnect() }

    LaunchedEffect(pendingEqHook) {
        val hook = pendingEqHook ?: return@LaunchedEffect
        val imported = vm.importAutoEq(hook.apoText)
        if (imported) {
            isLabOpen = false
            selectedTab = RootTab.PEQ
            if (hook.autoApply && state.connectionStatus == ConnectionStatus.CONNECTED) {
                vm.applyPeqToDevice()
            }
        }
        onEqHookConsumed()
    }

    LaunchedEffect(Unit) {
        val needed = listOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
        ).filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        } else {
            vm.autoDetectAndConnect()
        }
    }

    PredictiveBackHandler(enabled = isLabOpen) { flow ->
        try {
            flow.collect { event ->
                predictiveBackProgress = event.progress
            }
            isLabOpen = false
        } catch (_: CancellationException) {
        } finally {
            predictiveBackProgress = 0f
        }
    }

    val spatialOffsetSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val spatialFloatSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val effectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        if (!isLabOpen || predictiveBackProgress > 0.002f) {
            val p = predictiveBackProgress
            val e = 1f - (1f - p).pow(1.45f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (isLabOpen) {
                            val s = 0.94f + e * 0.06f
                            scaleX = s
                            scaleY = s
                            alpha = 0.72f + e * 0.28f
                        }
                    },
            ) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        val enterOffset: (Int) -> Int = { w -> if (forward) w / 9 else -w / 9 }
                        val exitOffset: (Int) -> Int = { w -> if (forward) -w / 12 else w / 12 }
                        (slideInHorizontally(animationSpec = spatialOffsetSpec, initialOffsetX = enterOffset) +
                            fadeIn(animationSpec = effectsSpec) +
                            scaleIn(initialScale = 0.97f, animationSpec = spatialFloatSpec)) togetherWith
                            (slideOutHorizontally(animationSpec = spatialOffsetSpec, targetOffsetX = exitOffset) +
                                fadeOut(animationSpec = effectsSpec) +
                                scaleOut(targetScale = 0.97f, animationSpec = spatialFloatSpec))
                    },
                    label = "root_tab_transition",
                ) { tab ->
                    when (tab) {
                        RootTab.DEVICE -> DeviceScreen(
                            state = state,
                            pairedDevicesProvider = vm::pairedDevices,
                            onSelectProfile = vm::selectProfile,
                            onConnect = vm::connect,
                            onDisconnect = vm::disconnect,
                            onEnableDemo = vm::enableDemoMode,
                            onRefresh = vm::refreshAll,
                            onSelectAnc = vm::setAncMode,
                            onSelectJblVoiceAware = vm::setJblVoiceAware,
                            onSelectPreset = vm::selectPreset,
                        )
                        RootTab.PEQ -> PeqScreen(
                            state = state,
                            onUpdateBand = vm::updateBand,
                            onSetAutoPreGain = vm::setAutoPreGain,
                            onSetManualPreGain = vm::setManualPreGain,
                            onResetFlat = vm::resetPeqFlat,
                            onImportAutoEq = vm::importAutoEq,
                            onExportAutoEq = vm::exportAutoEq,
                            onApply = vm::applyPeqToDevice,
                        )
                        RootTab.CONTROLS -> ControlsScreen(
                            state = state,
                            isRinging = isRinging,
                            finderChannel = finderChannel,
                            onStartRinging = vm::startRinging,
                            onStopRinging = vm::stopRinging,
                            onSelectGain = vm::setGainLevel,
                            onUpdateAncCycleConfig = vm::setAncCycleConfig,
                            onToggleGameMode = vm::setGameMode,
                            onToggleDualDevice = vm::setDualDevice,
                            onSelectJblSmartAudio = vm::setJblSmartAudioMode,
                            onToggleJblVoicePrompts = vm::setJblVoicePrompts,
                            onSetJblAutoPowerOff = vm::setJblAutoPowerOff,
                            onSetJblLrBalance = vm::setJblLrBalance,
                            onRefresh = vm::refreshAll,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isLabOpen,
            enter = slideInHorizontally(animationSpec = spatialOffsetSpec) { it / 5 } +
                fadeIn(animationSpec = effectsSpec) +
                scaleIn(initialScale = 0.96f, animationSpec = spatialFloatSpec),
            exit = slideOutHorizontally(animationSpec = spatialOffsetSpec) { it / 5 } +
                fadeOut(animationSpec = effectsSpec) +
                scaleOut(targetScale = 0.96f, animationSpec = spatialFloatSpec),
        ) {
            val logs by vm.logs.collectAsStateWithLifecycle()
            val p = predictiveBackProgress
            val e = 1f - (1f - p).pow(1.45f)
            val corner = min(28f, e * 32f).dp
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1f - e * 0.11f
                        scaleX = s
                        scaleY = s
                        translationX = e * 26.dp.toPx()
                        alpha = if (p < 0.62f) 1f - p * 0.12f else (1f - (p - 0.52f) * 2.1f).coerceAtLeast(0f)
                    }
                    .clip(RoundedCornerShape(corner))
                    .background(MaterialTheme.colorScheme.surface),
            ) {
                GaiaDebugScreen(
                    state = state,
                    logs = logs,
                    onSendRaw = vm::sendRawGaia,
                )
            }
        }

        FloatingPillTopChrome(
            status = state.connectionStatus,
            activeProfile = state.activeProfile,
            deviceName = state.deviceName,
            deviceAddress = state.deviceAddress,
            connectedDevices = state.connectedDevices,
            isLabOpen = isLabOpen,
            onSelectDevice = vm::connect,
            onSelectProfile = vm::selectProfile,
            onEnableDemo = vm::enableDemoMode,
            onOpenLab = { isLabOpen = true },
            modifier = Modifier.align(Alignment.TopCenter),
        )

        MorphingBottomDock(
            selectedTab = selectedTab,
            isLabOpen = isLabOpen,
            predictiveBackProgress = predictiveBackProgress,
            onSelectTab = { selectedTab = it },
            onBackFromLab = { isLabOpen = false },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
