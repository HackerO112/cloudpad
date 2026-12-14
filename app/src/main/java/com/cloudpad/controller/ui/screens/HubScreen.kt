package com.cloudpad.controller.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.cloudpad.controller.model.BondedHost
import com.cloudpad.controller.model.ControllerSettings
import com.cloudpad.controller.model.ControllerSkin
import com.cloudpad.controller.model.DpadDirection
import com.cloudpad.controller.model.ErrorRecoveryAction
import com.cloudpad.controller.model.GamepadButton
import com.cloudpad.controller.model.GamepadInputState
import com.cloudpad.controller.model.HidStatus
import com.cloudpad.controller.model.HostDeviceKind
import com.cloudpad.controller.model.LayoutPreset
import com.cloudpad.controller.model.TargetPlatform
import com.cloudpad.controller.ui.components.ControllerDPad
import com.cloudpad.controller.ui.components.EmptyHostsCard
import com.cloudpad.controller.ui.components.ErrorRecoveryCard
import com.cloudpad.controller.ui.components.FaceButtonCluster
import com.cloudpad.controller.ui.components.SetupGuideAccordion
import com.cloudpad.controller.ui.components.SkeletonHostRows
import com.cloudpad.controller.ui.components.SkinSegmentedControl
import com.cloudpad.controller.ui.components.TactileActionChip
import com.cloudpad.controller.ui.theme.CloudPadTokens
import com.cloudpad.controller.ui.theme.WindowBreakpoint

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HubScreen(
    hidStatus: HidStatus,
    bondedHosts: List<BondedHost>,
    discoveredHosts: List<BondedHost>,
    isScanningHosts: Boolean,
    settings: ControllerSettings,
    inputState: GamepadInputState,
    snackbarHostState: SnackbarHostState,
    onRequestPermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onRetryRegistration: () -> Unit,
    onStartHostScan: () -> Unit,
    onStopHostScan: () -> Unit,
    onPairHost: (BondedHost) -> Unit,
    onConnectHost: (BondedHost) -> Unit,
    onCancelConnecting: () -> Unit,
    onRequestDisconnectConfirm: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onHideHost: (BondedHost) -> Unit,
    onSelectSkin: (ControllerSkin) -> Unit,
    onSelectLayoutPreset: (LayoutPreset) -> Unit,
    onSelectPlatform: (TargetPlatform) -> Unit,
    onTogglePracticeMode: () -> Unit,
    onOpenFullscreenController: () -> Unit,
    onOpenLayoutEditor: () -> Unit,
    onOpenSettings: () -> Unit,
    onDpadChange: (DpadDirection) -> Unit,
    onFaceButtonChange: (GamepadButton, Boolean) -> Unit
) {
    val accent = CloudPadTokens.accentFor(settings.skin)
    val onAccent = CloudPadTokens.onAccentFor(settings.skin)
    val controlsInteractive = hidStatus is HidStatus.Connected || settings.practiceModeEnabled

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(CloudPadTokens.BgObsidian),
        containerColor = CloudPadTokens.BgObsidian,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CloudPadTokens.BgObsidian,
                    titleContentColor = CloudPadTokens.TextPrimary
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space12)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            tint = accent
                        )
                        Text(text = "CloudPad", style = CloudPadTokens.TypeTitle)
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(CloudPadTokens.MinTapTarget)
                            .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Controller Settings",
                            tint = CloudPadTokens.TextPrimary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val breakpoint = WindowBreakpoint.fromWidth(maxWidth)
            val horizontalPad = if (breakpoint == WindowBreakpoint.COMPACT) {
                CloudPadTokens.Space12
            } else {
                CloudPadTokens.Space16
            }

            if (breakpoint == WindowBreakpoint.EXPANDED) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = horizontalPad, vertical = CloudPadTokens.Space12),
                    horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space16)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space16)
                    ) {
                        StatusAndActionsSection(
                            hidStatus = hidStatus,
                            accent = accent,
                            onAccent = onAccent,
                            onRequestPermissions = onRequestPermissions,
                            onEnableBluetooth = onEnableBluetooth,
                            onMakeDiscoverable = onMakeDiscoverable,
                            onRetryRegistration = onRetryRegistration,
                            onCancelConnecting = onCancelConnecting,
                            onOpenBluetoothSettings = onOpenBluetoothSettings,
                            onRequestDisconnectConfirm = onRequestDisconnectConfirm
                        )
                        TargetPlatformCard(
                            selectedPlatform = settings.targetPlatform,
                            accent = accent,
                            onSelectPlatform = onSelectPlatform
                        )
                        HostsListSection(
                            hidStatus = hidStatus,
                            bondedHosts = bondedHosts,
                            discoveredHosts = discoveredHosts,
                            isScanningHosts = isScanningHosts,
                            accent = accent,
                            onStartHostScan = onStartHostScan,
                            onStopHostScan = onStopHostScan,
                            onPairHost = onPairHost,
                            onConnectHost = onConnectHost,
                            onRequestDisconnectConfirm = onRequestDisconnectConfirm,
                            onMakeDiscoverable = onMakeDiscoverable,
                            onHideHost = onHideHost
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space16)
                    ) {
                        LaunchAndPreviewCard(
                            breakpoint = breakpoint,
                            settings = settings,
                            hidStatus = hidStatus,
                            inputState = inputState,
                            controlsInteractive = controlsInteractive,
                            accent = accent,
                            onAccent = onAccent,
                            onSelectSkin = onSelectSkin,
                            onSelectLayoutPreset = onSelectLayoutPreset,
                            onTogglePracticeMode = onTogglePracticeMode,
                            onOpenFullscreenController = onOpenFullscreenController,
                            onOpenLayoutEditor = onOpenLayoutEditor,
                            onDpadChange = onDpadChange,
                            onFaceButtonChange = onFaceButtonChange
                        )
                        SetupGuideAccordion()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = horizontalPad, vertical = CloudPadTokens.Space12),
                    verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space16)
                ) {
                    StatusAndActionsSection(
                        hidStatus = hidStatus,
                        accent = accent,
                        onAccent = onAccent,
                        onRequestPermissions = onRequestPermissions,
                        onEnableBluetooth = onEnableBluetooth,
                        onMakeDiscoverable = onMakeDiscoverable,
                        onRetryRegistration = onRetryRegistration,
                        onCancelConnecting = onCancelConnecting,
                        onOpenBluetoothSettings = onOpenBluetoothSettings,
                        onRequestDisconnectConfirm = onRequestDisconnectConfirm
                    )

                    LaunchAndPreviewCard(
                        breakpoint = breakpoint,
                        settings = settings,
                        hidStatus = hidStatus,
                        inputState = inputState,
                        controlsInteractive = controlsInteractive,
                        accent = accent,
                        onAccent = onAccent,
                        onSelectSkin = onSelectSkin,
                        onSelectLayoutPreset = onSelectLayoutPreset,
                        onTogglePracticeMode = onTogglePracticeMode,
                        onOpenFullscreenController = onOpenFullscreenController,
                        onOpenLayoutEditor = onOpenLayoutEditor,
                        onDpadChange = onDpadChange,
                        onFaceButtonChange = onFaceButtonChange
                    )

                    TargetPlatformCard(
                        selectedPlatform = settings.targetPlatform,
                        accent = accent,
                        onSelectPlatform = onSelectPlatform
                    )

                    HostsListSection(
                        hidStatus = hidStatus,
                        bondedHosts = bondedHosts,
                        discoveredHosts = discoveredHosts,
                        isScanningHosts = isScanningHosts,
                        accent = accent,
                        onStartHostScan = onStartHostScan,
                        onStopHostScan = onStopHostScan,
                        onPairHost = onPairHost,
                        onConnectHost = onConnectHost,
                        onRequestDisconnectConfirm = onRequestDisconnectConfirm,
                        onMakeDiscoverable = onMakeDiscoverable,
                        onHideHost = onHideHost
                    )

                    SetupGuideAccordion()
                    Spacer(modifier = Modifier.height(CloudPadTokens.Space16))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TargetPlatformCard(
    selectedPlatform: TargetPlatform,
    accent: Color,
    onSelectPlatform: (TargetPlatform) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
            .background(CloudPadTokens.SurfaceCard)
            .border(1.dp, CloudPadTokens.BorderSubtle, RoundedCornerShape(CloudPadTokens.RadiusDefault))
            .padding(CloudPadTokens.Space16),
        verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space12)
    ) {
        Text(text = "Target Platform Profile", style = CloudPadTokens.TypeTitle)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8),
            verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)
        ) {
            TargetPlatform.entries.forEach { platform ->
                TactileActionChip(
                    label = platform.label,
                    icon = Icons.Rounded.Devices,
                    selected = platform == selectedPlatform,
                    accentColor = accent,
                    onClick = { onSelectPlatform(platform) }
                )
            }
        }
        Text(
            text = "${selectedPlatform.recommendedPreset.label} HID profile: ${selectedPlatform.connectionTip}",
            style = CloudPadTokens.TypeBody
        )
    }
}

@Composable
private fun StatusAndActionsSection(
    hidStatus: HidStatus,
    accent: Color,
    onAccent: Color,
    onRequestPermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onRetryRegistration: () -> Unit,
    onCancelConnecting: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onRequestDisconnectConfirm: () -> Unit
) {
    fun actionFor(recoveryAction: ErrorRecoveryAction): () -> Unit = when (recoveryAction) {
        ErrorRecoveryAction.GRANT_PERMISSIONS -> onRequestPermissions
        ErrorRecoveryAction.ENABLE_BLUETOOTH -> onEnableBluetooth
        ErrorRecoveryAction.RETRY_HID_REGISTRATION -> onRetryRegistration
        ErrorRecoveryAction.MAKE_DISCOVERABLE -> onMakeDiscoverable
        ErrorRecoveryAction.OPEN_BLUETOOTH_SETTINGS -> onOpenBluetoothSettings
    }

    fun labelFor(recoveryAction: ErrorRecoveryAction): String = when (recoveryAction) {
        ErrorRecoveryAction.GRANT_PERMISSIONS -> "Grant Permissions"
        ErrorRecoveryAction.ENABLE_BLUETOOTH -> "Turn On Bluetooth"
        ErrorRecoveryAction.RETRY_HID_REGISTRATION -> "Retry HID Setup"
        ErrorRecoveryAction.MAKE_DISCOVERABLE -> "Make Phone Discoverable"
        ErrorRecoveryAction.OPEN_BLUETOOTH_SETTINGS -> "Open Bluetooth Settings"
    }

    when (hidStatus) {
        is HidStatus.BluetoothUnsupported -> {
            ErrorRecoveryCard(
                title = "Bluetooth Unavailable",
                explanation = "This hardware does not expose a Bluetooth adapter for HID gamepad emulation.",
                ctaLabel = "Refresh Hardware Check",
                onRetry = onRetryRegistration
            )
        }
        is HidStatus.PermissionRequired -> {
            ErrorRecoveryCard(
                title = "Bluetooth Permission Needed",
                explanation = "Android 12+ requires Nearby Devices permission to advertise and pair as a wireless game controller.",
                ctaLabel = "Grant Bluetooth Permission",
                onRetry = onRequestPermissions
            )
        }
        is HidStatus.BluetoothOff -> {
            ErrorRecoveryCard(
                title = "Bluetooth Is Off",
                explanation = "Turn on Bluetooth to register CloudPad as a wireless HID controller for your PC, TV, or second phone.",
                ctaLabel = "Turn On Bluetooth",
                onRetry = onEnableBluetooth
            )
        }
        is HidStatus.Error -> {
            ErrorRecoveryCard(
                title = hidStatus.title,
                explanation = hidStatus.message,
                ctaLabel = labelFor(hidStatus.recoveryAction),
                onRetry = actionFor(hidStatus.recoveryAction),
                secondaryCtaLabel = hidStatus.secondaryAction?.let(::labelFor),
                onSecondaryAction = hidStatus.secondaryAction?.let(::actionFor)
            )
        }
        is HidStatus.Loading -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                    .background(CloudPadTokens.SurfaceCard)
                    .border(1.dp, CloudPadTokens.BorderSubtle, RoundedCornerShape(CloudPadTokens.RadiusDefault))
                    .padding(CloudPadTokens.Space16),
                verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)
            ) {
                Text(text = "Initializing Bluetooth Gamepad", style = CloudPadTokens.TypeTitle)
                Text(
                    text = "Registering HID descriptor and scanning bonded gaming hosts...",
                    style = CloudPadTokens.TypeBody
                )
            }
        }
        is HidStatus.Ready -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                    .background(CloudPadTokens.SurfaceCard)
                    .border(1.dp, CloudPadTokens.BorderSubtle, RoundedCornerShape(CloudPadTokens.RadiusDefault))
                    .padding(CloudPadTokens.Space16),
                verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space12)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space12)
                ) {
                    Icon(
                        imageVector = if (hidStatus.isDiscoverable) Icons.AutoMirrored.Rounded.BluetoothSearching else Icons.Rounded.Bluetooth,
                        contentDescription = null,
                        tint = accent
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hidStatus.isDiscoverable) "Visible as Wireless Gamepad" else "Bluetooth Gamepad Ready",
                            style = CloudPadTokens.TypeTitle
                        )
                        Text(
                            text = if (hidStatus.isDiscoverable) {
                                "Select this phone from Bluetooth settings on your PC, TV, or tablet."
                            } else {
                                "Pair a new host or tap Connect on a saved device below."
                            },
                            style = CloudPadTokens.TypeBody
                        )
                    }
                }
                Button(
                    onClick = onMakeDiscoverable,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = CloudPadTokens.MinTapTarget),
                    shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = onAccent
                    )
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Rounded.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(CloudPadTokens.Space8))
                    Text(
                        text = if (hidStatus.isDiscoverable) "Extend Discoverable Window" else "Make Phone Discoverable",
                        style = CloudPadTokens.TypeLabel.copy(color = onAccent)
                    )
                }
            }
        }
        is HidStatus.Connecting -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                    .background(CloudPadTokens.WarningBg)
                    .border(1.dp, CloudPadTokens.WarningBorder, RoundedCornerShape(CloudPadTokens.RadiusDefault))
                    .padding(CloudPadTokens.Space16),
                verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space12)
            ) {
                Text(
                    text = "Connecting to ${hidStatus.host.name}",
                    style = CloudPadTokens.TypeTitle.copy(color = CloudPadTokens.WarningText)
                )
                Text(
                    text = if (hidStatus.host.isBonded) {
                        "Opening Bluetooth HID channel. Accept any prompt on ${hidStatus.host.name}."
                    } else {
                        "Confirm pairing passkey on BOTH this phone and ${hidStatus.host.name}."
                    },
                    style = CloudPadTokens.TypeBody.copy(color = CloudPadTokens.WarningText)
                )
                OutlinedButton(
                    onClick = onCancelConnecting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = CloudPadTokens.MinTapTarget),
                    shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                    border = BorderStroke(1.dp, CloudPadTokens.WarningBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CloudPadTokens.WarningText)
                ) {
                    Text(
                        text = "Cancel Connection",
                        style = CloudPadTokens.TypeLabel.copy(color = CloudPadTokens.WarningText)
                    )
                }
            }
        }
        is HidStatus.Connected -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                    .background(CloudPadTokens.SuccessBg)
                    .border(1.dp, CloudPadTokens.SuccessBorder, RoundedCornerShape(CloudPadTokens.RadiusDefault))
                    .padding(CloudPadTokens.Space16),
                verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space12)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space12)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BluetoothConnected,
                        contentDescription = null,
                        tint = CloudPadTokens.SuccessText
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Connected: ${hidStatus.host.name}",
                            style = CloudPadTokens.TypeTitle.copy(color = CloudPadTokens.TextPrimary)
                        )
                        Text(
                            text = "Live Bluetooth HID gamepad stream active.",
                            style = CloudPadTokens.TypeBody.copy(color = CloudPadTokens.SuccessText)
                        )
                    }
                }
                OutlinedButton(
                    onClick = onRequestDisconnectConfirm,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = CloudPadTokens.MinTapTarget),
                    shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                    border = BorderStroke(1.dp, CloudPadTokens.SuccessBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CloudPadTokens.TextPrimary)
                ) {
                    Text(text = "Disconnect Host", style = CloudPadTokens.TypeLabel)
                }
            }
        }
    }
}

@Composable
private fun LaunchAndPreviewCard(
    breakpoint: WindowBreakpoint,
    settings: ControllerSettings,
    hidStatus: HidStatus,
    inputState: GamepadInputState,
    controlsInteractive: Boolean,
    accent: Color,
    onAccent: Color,
    onSelectSkin: (ControllerSkin) -> Unit,
    onSelectLayoutPreset: (LayoutPreset) -> Unit,
    onTogglePracticeMode: () -> Unit,
    onOpenFullscreenController: () -> Unit,
    onOpenLayoutEditor: () -> Unit,
    onDpadChange: (DpadDirection) -> Unit,
    onFaceButtonChange: (GamepadButton, Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
            .background(CloudPadTokens.SurfaceCard)
            .border(1.dp, CloudPadTokens.BorderSubtle, RoundedCornerShape(CloudPadTokens.RadiusDefault))
            .padding(CloudPadTokens.Space16),
        verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space12)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = "Controller Layouts", style = CloudPadTokens.TypeTitle)
            TactileActionChip(
                label = if (settings.practiceModeEnabled) "Practice On" else "Practice",
                icon = Icons.Rounded.Gamepad,
                selected = settings.practiceModeEnabled,
                accentColor = accent,
                onClick = onTogglePracticeMode
            )
        }

        SkinSegmentedControl(
            selectedSkin = settings.skin,
            onSelectSkin = onSelectSkin,
            modifier = Modifier.fillMaxWidth()
        )

        Column(verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Screen Auto-Layout",
                    style = CloudPadTokens.TypeLabel.copy(color = CloudPadTokens.TextSecondary)
                )
                if (settings.customLayout.isNotEmpty()) {
                    Text(
                        text = "${settings.customLayout.size} custom",
                        style = CloudPadTokens.TypeLabel.copy(color = accent)
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8),
                verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)
            ) {
                LayoutPreset.entries.forEach { preset ->
                    TactileActionChip(
                        label = preset.label,
                        icon = Icons.Rounded.Tune,
                        selected = preset == settings.layoutPreset && settings.customLayout.isEmpty(),
                        accentColor = accent,
                        onClick = { onSelectLayoutPreset(preset) }
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                .background(CloudPadTokens.SurfaceWell)
                .border(1.dp, CloudPadTokens.BorderSubtle, RoundedCornerShape(CloudPadTokens.RadiusDefault))
                .padding(CloudPadTokens.Space12)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val previewDpadSize = when {
                    breakpoint == WindowBreakpoint.COMPACT && settings.skin == ControllerSkin.ARCADE -> 84.dp
                    breakpoint == WindowBreakpoint.COMPACT -> 96.dp
                    settings.skin == ControllerSkin.ARCADE -> 100.dp
                    else -> 112.dp
                }
                val previewFaceSize = when {
                    breakpoint == WindowBreakpoint.COMPACT && settings.skin == ControllerSkin.ARCADE -> 96.dp
                    breakpoint == WindowBreakpoint.COMPACT -> 112.dp
                    settings.skin == ControllerSkin.ARCADE -> 116.dp
                    else -> 128.dp
                }
                ControllerDPad(
                    direction = inputState.dpad,
                    skin = settings.skin,
                    enabled = controlsInteractive,
                    hapticsEnabled = settings.hapticsEnabled,
                    size = previewDpadSize,
                    onDirectionChange = onDpadChange
                )
                FaceButtonCluster(
                    pressedButtons = inputState.pressedButtons,
                    skin = settings.skin,
                    enabled = controlsInteractive,
                    hapticsEnabled = settings.hapticsEnabled,
                    clusterSize = previewFaceSize,
                    onButtonStateChange = onFaceButtonChange
                )
            }
        }

        if (!controlsInteractive) {
            Text(
                text = "Controls stay disabled until a host connects or Practice is enabled.",
                style = CloudPadTokens.TypeBody
            )
        }

        val canOpenFullscreen = controlsInteractive ||
            hidStatus is HidStatus.Ready ||
            (hidStatus is HidStatus.Error && hidStatus.recoveryAction == ErrorRecoveryAction.MAKE_DISCOVERABLE)
        Button(
            onClick = onOpenFullscreenController,
            enabled = canOpenFullscreen,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = CloudPadTokens.MinTapTarget),
            shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = onAccent,
                disabledContainerColor = CloudPadTokens.SurfaceElevated,
                disabledContentColor = CloudPadTokens.TextDisabled
            )
        ) {
            Icon(imageVector = Icons.Rounded.SportsEsports, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(CloudPadTokens.Space8))
            Text(
                text = "Open Fullscreen Controller",
                style = CloudPadTokens.TypeLabel.copy(
                    color = if (canOpenFullscreen) onAccent else CloudPadTokens.TextDisabled
                )
            )
        }

        OutlinedButton(
            onClick = onOpenLayoutEditor,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = CloudPadTokens.MinTapTarget),
            shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
            border = androidx.compose.foundation.BorderStroke(1.dp, CloudPadTokens.BorderStrong)
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(CloudPadTokens.Space8))
            Text(
                text = "Customize Button Positions",
                style = CloudPadTokens.TypeLabel.copy(color = CloudPadTokens.TextPrimary)
            )
        }
    }
}

@Composable
private fun HostsListSection(
    hidStatus: HidStatus,
    bondedHosts: List<BondedHost>,
    discoveredHosts: List<BondedHost>,
    isScanningHosts: Boolean,
    accent: Color,
    onStartHostScan: () -> Unit,
    onStopHostScan: () -> Unit,
    onPairHost: (BondedHost) -> Unit,
    onConnectHost: (BondedHost) -> Unit,
    onRequestDisconnectConfirm: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onHideHost: (BondedHost) -> Unit
) {
    val canOperateBt = hidStatus is HidStatus.Ready ||
        hidStatus is HidStatus.Connected ||
        (hidStatus is HidStatus.Error &&
            (hidStatus.recoveryAction == ErrorRecoveryAction.MAKE_DISCOVERABLE ||
                hidStatus.recoveryAction == ErrorRecoveryAction.OPEN_BLUETOOTH_SETTINGS))

    Column(verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space12)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = "Paired Gaming Hosts", style = CloudPadTokens.TypeTitle)
            TactileActionChip(
                label = if (isScanningHosts) "Stop Scan" else "Scan Nearby",
                icon = Icons.AutoMirrored.Rounded.BluetoothSearching,
                selected = isScanningHosts,
                enabled = canOperateBt && hidStatus !is HidStatus.Connecting,
                accentColor = accent,
                onClick = { if (isScanningHosts) onStopHostScan() else onStartHostScan() }
            )
        }

        when {
            hidStatus is HidStatus.Loading -> {
                SkeletonHostRows(rowCount = 3)
            }
            bondedHosts.isEmpty() -> {
                EmptyHostsCard(
                    ctaLabel = if (isScanningHosts) "Scanning Nearby..." else "Make Phone Discoverable",
                    onAction = onMakeDiscoverable,
                    actionEnabled = canOperateBt && !isScanningHosts
                )
            }
            else -> {
                val canConnect = canOperateBt
                Column(verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)) {
                    bondedHosts.forEach { host ->
                        HostDeviceRow(
                            host = host,
                            accent = accent,
                            connectEnabled = canConnect && hidStatus !is HidStatus.Connecting,
                            actionLabel = "Connect",
                            onConnect = { onConnectHost(host) },
                            onDisconnect = onRequestDisconnectConfirm,
                            onHide = { onHideHost(host) }
                        )
                    }
                }
            }
        }

        if (isScanningHosts || discoveredHosts.isNotEmpty()) {
            Text(
                text = if (isScanningHosts) "Nearby Devices (Scanning...)" else "Nearby Devices",
                style = CloudPadTokens.TypeLabel.copy(color = CloudPadTokens.TextSecondary)
            )
            if (isScanningHosts && discoveredHosts.isEmpty()) {
                SkeletonHostRows(rowCount = 2)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)) {
                    discoveredHosts.forEach { host ->
                        HostDeviceRow(
                            host = host,
                            accent = accent,
                            connectEnabled = canOperateBt && hidStatus !is HidStatus.Connecting,
                            actionLabel = "Pair",
                            onConnect = { onPairHost(host) },
                            onDisconnect = onRequestDisconnectConfirm,
                            onHide = null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HostDeviceRow(
    host: BondedHost,
    accent: Color,
    connectEnabled: Boolean,
    actionLabel: String = "Connect",
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onHide: (() -> Unit)?
) {
    val icon = when (host.kind) {
        HostDeviceKind.COMPUTER -> Icons.Rounded.Computer
        HostDeviceKind.PHONE -> Icons.Rounded.PhoneAndroid
        HostDeviceKind.TV_OR_MEDIA -> Icons.Rounded.Tv
        HostDeviceKind.OTHER -> Icons.Rounded.Bluetooth
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault)),
        color = CloudPadTokens.SurfaceCard,
        shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
        border = BorderStroke(
            width = 1.dp,
            color = if (host.isConnected) CloudPadTokens.SuccessBorder else CloudPadTokens.BorderSubtle
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CloudPadTokens.Space16, vertical = CloudPadTokens.Space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (host.isConnected) CloudPadTokens.SuccessText else CloudPadTokens.TextSecondary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(CloudPadTokens.Space12))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = host.name, style = CloudPadTokens.TypeBodyStrong, maxLines = 1)
                Text(
                    text = if (host.isConnected) "Active Gamepad Host" else host.address,
                    style = CloudPadTokens.TypeLabel.copy(
                        color = if (host.isConnected) CloudPadTokens.SuccessText else CloudPadTokens.TextSecondary
                    )
                )
            }
            Spacer(modifier = Modifier.width(CloudPadTokens.Space8))
            if (host.isConnected) {
                OutlinedButton(
                    onClick = onDisconnect,
                    modifier = Modifier.defaultMinSize(minWidth = CloudPadTokens.MinTapTarget, minHeight = CloudPadTokens.MinTapTarget),
                    shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                    border = BorderStroke(1.dp, CloudPadTokens.SuccessBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CloudPadTokens.TextPrimary)
                ) {
                    Text(text = "Disconnect", style = CloudPadTokens.TypeLabel)
                }
            } else {
                OutlinedButton(
                    onClick = onConnect,
                    enabled = connectEnabled,
                    modifier = Modifier.defaultMinSize(minWidth = CloudPadTokens.MinTapTarget, minHeight = CloudPadTokens.MinTapTarget),
                    shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                    border = BorderStroke(1.dp, if (connectEnabled) accent else CloudPadTokens.BorderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = CloudPadTokens.TextPrimary,
                        disabledContentColor = CloudPadTokens.TextDisabled
                    )
                ) {
                    Text(
                        text = actionLabel,
                        style = CloudPadTokens.TypeLabel.copy(
                            color = if (connectEnabled) CloudPadTokens.TextPrimary else CloudPadTokens.TextDisabled
                        )
                    )
                }
                if (onHide != null) {
                    Spacer(modifier = Modifier.width(CloudPadTokens.Space4))
                    IconButton(
                        onClick = onHide,
                        modifier = Modifier.size(CloudPadTokens.MinTapTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Hide host ${host.name}",
                            tint = CloudPadTokens.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
