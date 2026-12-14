package com.cloudpad.controller

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cloudpad.controller.model.HidStatus
import com.cloudpad.controller.ui.components.SettingsBottomSheet
import com.cloudpad.controller.ui.screens.FullControllerScreen
import com.cloudpad.controller.ui.screens.HubScreen
import com.cloudpad.controller.ui.theme.CloudPadTheme
import com.cloudpad.controller.ui.theme.CloudPadTokens
import com.cloudpad.controller.viewmodel.ControllerViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: ControllerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val hidStatus by viewModel.hidStatus.collectAsStateWithLifecycle()
            val bondedHosts by viewModel.bondedHosts.collectAsStateWithLifecycle()
            val discoveredHosts by viewModel.discoveredHosts.collectAsStateWithLifecycle()
            val isScanningHosts by viewModel.isScanningHosts.collectAsStateWithLifecycle()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val inputState by viewModel.inputState.collectAsStateWithLifecycle()
            val lastPacketHex by viewModel.lastPacketHex.collectAsStateWithLifecycle()
            val isFullscreen by viewModel.isFullscreenController.collectAsStateWithLifecycle()
            val isEditLayoutMode by viewModel.isEditLayoutMode.collectAsStateWithLifecycle()

            var showSettingsSheet by remember { mutableStateOf(false) }
            var showDisconnectDialog by remember { mutableStateOf(false) }
            var showPermissionDialog by remember { mutableStateOf(false) }

            val snackbarHostState = remember { SnackbarHostState() }
            val scope = rememberCoroutineScope()

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { results ->
                viewModel.refreshBluetoothState()
                if (results.values.any { !it }) {
                    showPermissionDialog = true
                }
            }

            val enableBtLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) {
                viewModel.refreshBluetoothState()
            }

            val discoverableLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) {
                viewModel.refreshBluetoothState()
            }

            // Manage landscape orientation & keep-screen-awake cleanly in Fullscreen Controller mode
            DisposableEffect(isFullscreen, settings.keepScreenAwake) {
                requestedOrientation = if (isFullscreen) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
                if (isFullscreen && settings.keepScreenAwake) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }

                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (isFullscreen) {
                    insetsController.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    insetsController.show(WindowInsetsCompat.Type.systemBars())
                }

                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            // Auto-clear held inputs if HID connection drops
            LaunchedEffect(hidStatus) {
                if (hidStatus !is HidStatus.Connected && !settings.practiceModeEnabled) {
                    viewModel.releaseAllInputs()
                }
            }

            BackHandler(enabled = isFullscreen) {
                if (isEditLayoutMode) {
                    viewModel.setEditLayoutMode(false)
                } else {
                    viewModel.releaseAllInputs()
                    viewModel.setFullscreenController(false)
                }
            }

            fun requestBtPermissions() {
                val perms = viewModel.requiredBluetoothPermissions()
                if (perms.isNotEmpty()) {
                    permissionLauncher.launch(perms)
                } else {
                    viewModel.refreshBluetoothState()
                }
            }

            fun requestBtEnable() {
                if (!viewModel.hasRequiredBluetoothPermissions()) {
                    requestBtPermissions()
                    return
                }
                enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            }

            fun requestDiscoverable() {
                if (!viewModel.hasRequiredBluetoothPermissions()) {
                    requestBtPermissions()
                    return
                }
                val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                    putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
                }
                discoverableLauncher.launch(intent)
            }

            CloudPadTheme(skin = settings.skin) {
                if (isFullscreen) {
                    FullControllerScreen(
                        hidStatus = hidStatus,
                        settings = settings,
                        inputState = inputState,
                        lastPacketHex = lastPacketHex,
                        isEditLayoutMode = isEditLayoutMode,
                        snackbarHostState = snackbarHostState,
                        onExitFullscreen = {
                            viewModel.setEditLayoutMode(false)
                            viewModel.releaseAllInputs()
                            viewModel.setFullscreenController(false)
                        },
                        onToggleSkin = {
                            val skins = com.cloudpad.controller.model.ControllerSkin.entries
                            val nextIndex = (skins.indexOf(settings.skin) + 1) % skins.size
                            viewModel.setSkin(skins[nextIndex])
                        },
                        onOpenSettings = { showSettingsSheet = true },
                        onToggleEditLayout = { viewModel.setEditLayoutMode(!isEditLayoutMode) },
                        onApplyLayoutPreset = viewModel::applyLayoutPreset,
                        onSaveCustomLayout = viewModel::saveCustomLayout,
                        onResetCustomLayout = viewModel::resetCustomLayout,
                        onEnablePracticeOrPair = {
                            if (hidStatus is HidStatus.Connected) {
                                showDisconnectDialog = true
                            } else if (!settings.practiceModeEnabled) {
                                viewModel.setPracticeMode(true)
                            } else {
                                viewModel.setFullscreenController(false)
                            }
                        },
                        onLeftStickMove = viewModel::setLeftStick,
                        onLeftStickRelease = { viewModel.setLeftStick(0f, 0f) },
                        onRightStickMove = viewModel::setRightStick,
                        onRightStickRelease = { viewModel.setRightStick(0f, 0f) },
                        onLeftTriggerChange = viewModel::setLeftTrigger,
                        onRightTriggerChange = viewModel::setRightTrigger,
                        onDpadChange = viewModel::setDpad,
                        onButtonChange = viewModel::setButtonPressed,
                        onReleaseAll = viewModel::releaseAllInputs
                    )
                } else {
                    HubScreen(
                        hidStatus = hidStatus,
                        bondedHosts = bondedHosts,
                        discoveredHosts = discoveredHosts,
                        isScanningHosts = isScanningHosts,
                        settings = settings,
                        inputState = inputState,
                        snackbarHostState = snackbarHostState,
                        onRequestPermissions = ::requestBtPermissions,
                        onEnableBluetooth = ::requestBtEnable,
                        onMakeDiscoverable = ::requestDiscoverable,
                        onRetryRegistration = viewModel::retryHidRegistration,
                        onStartHostScan = {
                            if (!viewModel.hasRequiredBluetoothPermissions() || !viewModel.hasScanPermission()) {
                                requestBtPermissions()
                            } else {
                                viewModel.startHostScan()
                            }
                        },
                        onStopHostScan = viewModel::stopHostScan,
                        onPairHost = viewModel::pairAndConnectHost,
                        onConnectHost = viewModel::connectToHost,
                        onCancelConnecting = viewModel::cancelConnecting,
                        onRequestDisconnectConfirm = { showDisconnectDialog = true },
                        onOpenBluetoothSettings = {
                            startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        },
                        onHideHost = { host ->
                            viewModel.hideHost(host.address)
                            scope.launch {
                                val res = snackbarHostState.showSnackbar(
                                    message = "Hidden ${host.name}",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Short
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    viewModel.restoreHost(host.address)
                                }
                            }
                        },
                        onSelectSkin = viewModel::setSkin,
                        onSelectLayoutPreset = viewModel::applyLayoutPreset,
                        onSelectPlatform = viewModel::setTargetPlatform,
                        onTogglePracticeMode = { viewModel.setPracticeMode(!settings.practiceModeEnabled) },
                        onOpenFullscreenController = {
                            viewModel.setEditLayoutMode(false)
                            viewModel.setFullscreenController(true)
                        },
                        onOpenLayoutEditor = {
                            viewModel.setFullscreenController(true)
                            viewModel.setEditLayoutMode(true)
                        },
                        onOpenSettings = { showSettingsSheet = true },
                        onDpadChange = viewModel::setDpad,
                        onFaceButtonChange = viewModel::setButtonPressed
                    )
                }

                if (showSettingsSheet) {
                    SettingsBottomSheet(
                        settings = settings,
                        lastPacketHex = lastPacketHex,
                        onDismiss = { showSettingsSheet = false },
                        onSelectSkin = viewModel::setSkin,
                        onSelectLayoutPreset = viewModel::applyLayoutPreset,
                        onOpenLayoutEditor = {
                            showSettingsSheet = false
                            viewModel.setFullscreenController(true)
                            viewModel.setEditLayoutMode(true)
                        },
                        onSelectPlatform = viewModel::setTargetPlatform,
                        onSelectMapping = viewModel::setMappingPreset,
                        onDeadzoneChange = viewModel::setDeadzonePercent,
                        onSensitivityChange = viewModel::setSensitivityPercent,
                        onHapticsChange = viewModel::setHapticsEnabled,
                        onAnalogTriggersChange = viewModel::setAnalogTriggersEnabled,
                        onDigitalTriggerFallbackChange = viewModel::setDigitalTriggerFallback,
                        onNintendoMatchLabelsChange = viewModel::setNintendoMatchLabels,
                        onGyroAimChange = viewModel::setGyroAimEnabled,
                        onKeepAwakeChange = viewModel::setKeepScreenAwake,
                        onPracticeModeChange = viewModel::setPracticeMode,
                        onInspectorChange = viewModel::setShowPacketInspector,
                        onResetDefaults = {
                            viewModel.resetCalibrationToDefaults()
                            showSettingsSheet = false
                            scope.launch {
                                val res = snackbarHostState.showSnackbar(
                                    message = "Calibration reset to defaults",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Short
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    viewModel.undoResetCalibration()
                                }
                            }
                        }
                    )
                }

                if (showDisconnectDialog) {
                    val hostName = (hidStatus as? HidStatus.Connected)?.host?.name ?: "this host"
                    AlertDialog(
                        onDismissRequest = { showDisconnectDialog = false },
                        containerColor = CloudPadTokens.SurfaceCard,
                        titleContentColor = CloudPadTokens.TextPrimary,
                        textContentColor = CloudPadTokens.TextSecondary,
                        shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                        title = {
                            Text(text = "Disconnect Controller?", style = CloudPadTokens.TypeTitle)
                        },
                        text = {
                            Text(
                                text = "This will stop sending gamepad inputs to $hostName.",
                                style = CloudPadTokens.TypeBody
                            )
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    showDisconnectDialog = false
                                    viewModel.disconnectHost()
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = CloudPadTokens.ErrorText)
                            ) {
                                Text(text = "Disconnect", style = CloudPadTokens.TypeLabel.copy(color = CloudPadTokens.ErrorText))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showDisconnectDialog = false }) {
                                Text(text = "Keep Playing", style = CloudPadTokens.TypeLabel)
                            }
                        }
                    )
                }

                if (showPermissionDialog) {
                    AlertDialog(
                        onDismissRequest = { showPermissionDialog = false },
                        containerColor = CloudPadTokens.SurfaceCard,
                        titleContentColor = CloudPadTokens.TextPrimary,
                        textContentColor = CloudPadTokens.TextSecondary,
                        shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                        title = {
                            Text(text = "Bluetooth Access Required", style = CloudPadTokens.TypeTitle)
                        },
                        text = {
                            Text(
                                text = "CloudPad needs Nearby Devices permission solely to advertise your phone as a Bluetooth HID game controller. Location is never accessed.",
                                style = CloudPadTokens.TypeBody
                            )
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    showPermissionDialog = false
                                    requestBtPermissions()
                                }
                            ) {
                                Text(text = "Grant Access", style = CloudPadTokens.TypeLabel)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showPermissionDialog = false }) {
                                Text(text = "Later", style = CloudPadTokens.TypeLabel.copy(color = CloudPadTokens.TextSecondary))
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshBluetoothState()
    }

    override fun onPause() {
        viewModel.stopHostScan()
        viewModel.releaseAllInputs()
        super.onPause()
    }
}
