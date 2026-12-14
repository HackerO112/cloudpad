package com.cloudpad.controller.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface as AndroidSurface
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.cloudpad.controller.model.ControlPlacement
import com.cloudpad.controller.model.ControllerSettings
import com.cloudpad.controller.model.ControllerSkin
import com.cloudpad.controller.model.DpadDirection
import com.cloudpad.controller.model.EditableControl
import com.cloudpad.controller.model.GamepadButton
import com.cloudpad.controller.model.GamepadInputState
import com.cloudpad.controller.model.HidStatus
import com.cloudpad.controller.model.LayoutEngine
import com.cloudpad.controller.model.LayoutPreset
import com.cloudpad.controller.ui.components.AnalogThumbstick
import com.cloudpad.controller.ui.components.AnalogTriggerButton
import com.cloudpad.controller.ui.components.ControllerDPad
import com.cloudpad.controller.ui.components.FaceButtonCluster
import com.cloudpad.controller.ui.components.ShoulderBumperButton
import com.cloudpad.controller.ui.components.UtilityHardwareButton
import com.cloudpad.controller.ui.components.UtilityIconKind
import com.cloudpad.controller.ui.theme.CloudPadTokens
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun FullControllerScreen(
    hidStatus: HidStatus,
    settings: ControllerSettings,
    inputState: GamepadInputState,
    lastPacketHex: String,
    isEditLayoutMode: Boolean,
    snackbarHostState: SnackbarHostState,
    onExitFullscreen: () -> Unit,
    onToggleSkin: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleEditLayout: () -> Unit,
    onApplyLayoutPreset: (LayoutPreset) -> Unit,
    onSaveCustomLayout: (Map<EditableControl, ControlPlacement>) -> Unit,
    onResetCustomLayout: () -> Unit,
    onEnablePracticeOrPair: () -> Unit,
    onLeftStickMove: (Float, Float) -> Unit,
    onLeftStickRelease: () -> Unit,
    onRightStickMove: (Float, Float) -> Unit,
    onRightStickRelease: () -> Unit,
    onLeftTriggerChange: (Float) -> Unit,
    onRightTriggerChange: (Float) -> Unit,
    onDpadChange: (DpadDirection) -> Unit,
    onButtonChange: (GamepadButton, Boolean) -> Unit,
    onReleaseAll: () -> Unit
) {
    val context = LocalContext.current
    var isRightThumbDragging by remember { mutableStateOf(false) }
    val currentOnRightStickMove by rememberUpdatedState(onRightStickMove)
    val currentSensitivity by rememberUpdatedState(settings.sensitivityPercent)

    DisposableEffect(Unit) {
        onDispose { onReleaseAll() }
    }

    val isConnected = hidStatus is HidStatus.Connected
    val controlsEnabled = !isEditLayoutMode && (isConnected || settings.practiceModeEnabled)
    val controlsBright = controlsEnabled || isEditLayoutMode
    val dispatchButton: (GamepadButton, Boolean) -> Unit = { btn, down ->
        if (controlsEnabled) onButtonChange(btn, down)
    }
    val dispatchDpad: (DpadDirection) -> Unit = { dir ->
        if (controlsEnabled) onDpadChange(dir)
    }
    val dispatchLeftStick: (Float, Float) -> Unit = { x, y ->
        if (controlsEnabled) onLeftStickMove(x, y)
    }
    val dispatchRightStick: (Float, Float) -> Unit = { x, y ->
        if (controlsEnabled) onRightStickMove(x, y)
    }
    val dispatchLeftTrigger: (Float) -> Unit = { v ->
        if (controlsEnabled) onLeftTriggerChange(v)
    }
    val dispatchRightTrigger: (Float) -> Unit = { v ->
        if (controlsEnabled) onRightTriggerChange(v)
    }

    // Optional Gyroscope motion aim: registers ONLY when enabled, active, and not editing layout.
    DisposableEffect(settings.gyroAimEnabled, controlsEnabled) {
        if (!settings.gyroAimEnabled || !controlsEnabled) {
            return@DisposableEffect onDispose { }
        }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val gyro = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        if (sensorManager == null || gyro == null) {
            return@DisposableEffect onDispose { }
        }
        val listener = object : SensorEventListener {
            @Suppress("DEPRECATION")
            override fun onSensorChanged(event: SensorEvent) {
                if (isRightThumbDragging) return
                val rotation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    context.display?.rotation ?: AndroidSurface.ROTATION_90
                } else {
                    val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                    wm?.defaultDisplay?.rotation ?: AndroidSurface.ROTATION_90
                }
                val sign = if (rotation == AndroidSurface.ROTATION_270) -1f else 1f
                val sens = currentSensitivity / 100f
                val rawX = (-event.values[0] * sign * sens) / 3.0f
                val rawY = (-event.values[1] * sign * sens) / 3.0f
                val gx = if (abs(rawX) < 0.04f) 0f else rawX.coerceIn(-1f, 1f)
                val gy = if (abs(rawY) < 0.04f) 0f else rawY.coerceIn(-1f, 1f)
                currentOnRightStickMove(gx, gy)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensorManager.registerListener(listener, gyro, SensorManager.SENSOR_DELAY_GAME)
        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    val skin = settings.skin
    val accent = CloudPadTokens.accentFor(skin)
    val onAccent = CloudPadTokens.onAccentFor(skin)
    val (ltLabel, lbLabel, rbLabel, rtLabel) = when (skin) {
        ControllerSkin.XBOX -> listOf("LT", "LB", "RB", "RT")
        ControllerSkin.DUALSENSE -> listOf("L2", "L1", "R1", "R2")
        ControllerSkin.SWITCH_PRO -> listOf("ZL", "L", "R", "ZR")
        ControllerSkin.ARCADE -> listOf("LT", "L1", "R1", "RT")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CloudPadTokens.BgObsidian)
    ) {
        ControllerChassisBackdrop(
            skin = skin,
            isConnected = isConnected,
            modifier = Modifier.fillMaxSize()
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = CloudPadTokens.Space12, vertical = CloudPadTokens.Space8)
        ) {
            val density = LocalDensity.current
            val compactHeight = maxHeight < 390.dp
            val compactWidth = maxWidth < 860.dp

            val baseStickSize = if (compactHeight) 114.dp else 138.dp
            val baseDpadSize = if (compactHeight) 106.dp else 128.dp
            val baseFaceSize = if (compactHeight) 128.dp else 148.dp
            val baseShoulderWidth = when {
                maxWidth < 740.dp -> 68.dp
                compactWidth -> 80.dp
                else -> 96.dp
            }

            val deckWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val deckHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

            var selectedControl by remember { mutableStateOf(EditableControl.FACE_CLUSTER) }
            var dockEditorTop by remember { mutableStateOf(false) }
            val draftPlacements = remember { mutableStateMapOf<EditableControl, ControlPlacement>() }

            // Sync local smooth-drag draft map whenever settings preset, customLayout, or skin changes.
            LaunchedEffect(settings.layoutPreset, settings.customLayout, skin, compactWidth, compactHeight) {
                val baseMap = LayoutEngine.defaultPlacements(
                    preset = settings.layoutPreset,
                    skin = skin,
                    compactWidth = compactWidth,
                    compactHeight = compactHeight
                )
                draftPlacements.clear()
                EditableControl.entries.forEach { ctrl ->
                    draftPlacements[ctrl] = (settings.customLayout[ctrl] ?: baseMap[ctrl] ?: ControlPlacement(0.5f, 0.5f)).clamped()
                }
            }

            fun resolvedPlacement(control: EditableControl): ControlPlacement =
                draftPlacements[control] ?: settings.resolvePlacement(control, compactWidth, compactHeight)

            fun persistDraftMap() {
                onSaveCustomLayout(draftPlacements.toMap())
            }

            // All 11 movable, independently scalable hardware controls
            DraggableControlSlot(
                control = EditableControl.LT,
                placement = resolvedPlacement(EditableControl.LT),
                deckWidthPx = deckWidthPx,
                deckHeightPx = deckHeightPx,
                isEditMode = isEditLayoutMode,
                isSelected = selectedControl == EditableControl.LT,
                accentColor = accent,
                onSelect = { selectedControl = EditableControl.LT },
                onDragDelta = { dx, dy -> draftPlacements[EditableControl.LT] = ControlPlacement(dx, dy, resolvedPlacement(EditableControl.LT).scale).clamped() },
                onDragCommit = ::persistDraftMap
            ) { scale ->
                AnalogTriggerButton(
                    label = ltLabel,
                    value = inputState.leftTrigger,
                    skin = skin,
                    enabled = controlsBright,
                    analogEnabled = settings.analogTriggersEnabled,
                    hapticsEnabled = settings.hapticsEnabled,
                    isLeft = true,
                    buttonWidth = (baseShoulderWidth * scale).coerceAtLeast(56.dp),
                    onValueChange = dispatchLeftTrigger
                )
            }

            DraggableControlSlot(
                control = EditableControl.LB,
                placement = resolvedPlacement(EditableControl.LB),
                deckWidthPx = deckWidthPx,
                deckHeightPx = deckHeightPx,
                isEditMode = isEditLayoutMode,
                isSelected = selectedControl == EditableControl.LB,
                accentColor = accent,
                onSelect = { selectedControl = EditableControl.LB },
                onDragDelta = { dx, dy -> draftPlacements[EditableControl.LB] = ControlPlacement(dx, dy, resolvedPlacement(EditableControl.LB).scale).clamped() },
                onDragCommit = ::persistDraftMap
            ) { scale ->
                ShoulderBumperButton(
                    label = lbLabel,
                    pressed = GamepadButton.LB in inputState.pressedButtons,
                    skin = skin,
                    enabled = controlsBright,
                    hapticsEnabled = settings.hapticsEnabled,
                    buttonWidth = (baseShoulderWidth * scale).coerceAtLeast(56.dp),
                    onPressedChange = { dispatchButton(GamepadButton.LB, it) }
                )
            }

            DraggableControlSlot(
                control = EditableControl.RB,
                placement = resolvedPlacement(EditableControl.RB),
                deckWidthPx = deckWidthPx,
                deckHeightPx = deckHeightPx,
                isEditMode = isEditLayoutMode,
                isSelected = selectedControl == EditableControl.RB,
                accentColor = accent,
                onSelect = { selectedControl = EditableControl.RB },
                onDragDelta = { dx, dy -> draftPlacements[EditableControl.RB] = ControlPlacement(dx, dy, resolvedPlacement(EditableControl.RB).scale).clamped() },
                onDragCommit = ::persistDraftMap
            ) { scale ->
                ShoulderBumperButton(
                    label = rbLabel,
                    pressed = GamepadButton.RB in inputState.pressedButtons,
                    skin = skin,
                    enabled = controlsBright,
                    hapticsEnabled = settings.hapticsEnabled,
                    buttonWidth = (baseShoulderWidth * scale).coerceAtLeast(56.dp),
                    onPressedChange = { dispatchButton(GamepadButton.RB, it) }
                )
            }

            DraggableControlSlot(
                control = EditableControl.RT,
                placement = resolvedPlacement(EditableControl.RT),
                deckWidthPx = deckWidthPx,
                deckHeightPx = deckHeightPx,
                isEditMode = isEditLayoutMode,
                isSelected = selectedControl == EditableControl.RT,
                accentColor = accent,
                onSelect = { selectedControl = EditableControl.RT },
                onDragDelta = { dx, dy -> draftPlacements[EditableControl.RT] = ControlPlacement(dx, dy, resolvedPlacement(EditableControl.RT).scale).clamped() },
                onDragCommit = ::persistDraftMap
            ) { scale ->
                AnalogTriggerButton(
                    label = rtLabel,
                    value = inputState.rightTrigger,
                    skin = skin,
                    enabled = controlsBright,
                    analogEnabled = settings.analogTriggersEnabled,
                    hapticsEnabled = settings.hapticsEnabled,
                    isLeft = false,
                    buttonWidth = (baseShoulderWidth * scale).coerceAtLeast(56.dp),
                    onValueChange = dispatchRightTrigger
                )
            }

            DraggableControlSlot(
                control = EditableControl.LEFT_STICK,
                placement = resolvedPlacement(EditableControl.LEFT_STICK),
                deckWidthPx = deckWidthPx,
                deckHeightPx = deckHeightPx,
                isEditMode = isEditLayoutMode,
                isSelected = selectedControl == EditableControl.LEFT_STICK,
                accentColor = accent,
                onSelect = { selectedControl = EditableControl.LEFT_STICK },
                onDragDelta = { dx, dy -> draftPlacements[EditableControl.LEFT_STICK] = ControlPlacement(dx, dy, resolvedPlacement(EditableControl.LEFT_STICK).scale).clamped() },
                onDragCommit = ::persistDraftMap
            ) { scale ->
                val targetSize = if (skin == ControllerSkin.ARCADE) (baseStickSize - 8.dp) else baseStickSize
                AnalogThumbstick(
                    stickPosition = inputState.leftStick,
                    skin = skin,
                    enabled = controlsBright,
                    hapticsEnabled = settings.hapticsEnabled,
                    label = "L",
                    size = (targetSize * scale).coerceIn(84.dp, 180.dp),
                    onMove = dispatchLeftStick,
                    onRelease = { if (controlsEnabled) onLeftStickRelease() }
                )
            }

            DraggableControlSlot(
                control = EditableControl.DPAD,
                placement = resolvedPlacement(EditableControl.DPAD),
                deckWidthPx = deckWidthPx,
                deckHeightPx = deckHeightPx,
                isEditMode = isEditLayoutMode,
                isSelected = selectedControl == EditableControl.DPAD,
                accentColor = accent,
                onSelect = { selectedControl = EditableControl.DPAD },
                onDragDelta = { dx, dy -> draftPlacements[EditableControl.DPAD] = ControlPlacement(dx, dy, resolvedPlacement(EditableControl.DPAD).scale).clamped() },
                onDragCommit = ::persistDraftMap
            ) { scale ->
                val targetSize = if (skin == ControllerSkin.ARCADE) (baseDpadSize + 10.dp) else baseDpadSize
                ControllerDPad(
                    direction = inputState.dpad,
                    skin = skin,
                    enabled = controlsBright,
                    hapticsEnabled = settings.hapticsEnabled,
                    size = (targetSize * scale).coerceIn(84.dp, 176.dp),
                    onDirectionChange = dispatchDpad
                )
            }

            DraggableControlSlot(
                control = EditableControl.L3,
                placement = resolvedPlacement(EditableControl.L3),
                deckWidthPx = deckWidthPx,
                deckHeightPx = deckHeightPx,
                isEditMode = isEditLayoutMode,
                isSelected = selectedControl == EditableControl.L3,
                accentColor = accent,
                onSelect = { selectedControl = EditableControl.L3 },
                onDragDelta = { dx, dy -> draftPlacements[EditableControl.L3] = ControlPlacement(dx, dy, resolvedPlacement(EditableControl.L3).scale).clamped() },
                onDragCommit = ::persistDraftMap
            ) {
                UtilityHardwareButton(
                    iconKind = UtilityIconKind.L3_TEXT,
                    pressed = GamepadButton.L3 in inputState.pressedButtons,
                    skin = skin,
                    isConnected = isConnected,
                    enabled = controlsBright,
                    hapticsEnabled = settings.hapticsEnabled,
                    onPressedChange = { dispatchButton(GamepadButton.L3, it) }
                )
            }

            DraggableControlSlot(
                control = EditableControl.CENTER_UTILITY,
                placement = resolvedPlacement(EditableControl.CENTER_UTILITY),
                deckWidthPx = deckWidthPx,
                deckHeightPx = deckHeightPx,
                isEditMode = isEditLayoutMode,
                isSelected = selectedControl == EditableControl.CENTER_UTILITY,
                accentColor = accent,
                onSelect = { selectedControl = EditableControl.CENTER_UTILITY },
                onDragDelta = { dx, dy -> draftPlacements[EditableControl.CENTER_UTILITY] = ControlPlacement(dx, dy, resolvedPlacement(EditableControl.CENTER_UTILITY).scale).clamped() },
                onDragCommit = ::persistDraftMap
            ) { scale ->
                Column(
                    modifier = Modifier.width((196.dp * scale).coerceIn(160.dp, 240.dp)),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (skin == ControllerSkin.DUALSENSE) {
                        DualSenseTouchpadPlate(
                            enabled = controlsBright,
                            isConnected = isConnected,
                            pressed = GamepadButton.SHARE in inputState.pressedButtons,
                            hapticsEnabled = settings.hapticsEnabled,
                            height = if (compactHeight) 38.dp else 48.dp,
                            onPressedChange = { dispatchButton(GamepadButton.SHARE, it) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = CloudPadTokens.Space12)
                        )
                        Spacer(modifier = Modifier.height(if (compactHeight) CloudPadTokens.Space8 else CloudPadTokens.Space12))
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space12),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UtilityHardwareButton(
                            iconKind = UtilityIconKind.VIEW_OR_CREATE,
                            pressed = GamepadButton.VIEW in inputState.pressedButtons,
                            skin = skin,
                            isConnected = isConnected,
                            enabled = controlsBright,
                            hapticsEnabled = settings.hapticsEnabled,
                            onPressedChange = { dispatchButton(GamepadButton.VIEW, it) }
                        )
                        UtilityHardwareButton(
                            iconKind = UtilityIconKind.GUIDE_HOME,
                            pressed = GamepadButton.GUIDE in inputState.pressedButtons,
                            skin = skin,
                            isConnected = isConnected,
                            enabled = controlsBright,
                            hapticsEnabled = settings.hapticsEnabled,
                            onPressedChange = { dispatchButton(GamepadButton.GUIDE, it) }
                        )
                        UtilityHardwareButton(
                            iconKind = UtilityIconKind.MENU_OR_OPTIONS,
                            pressed = GamepadButton.MENU in inputState.pressedButtons,
                            skin = skin,
                            isConnected = isConnected,
                            enabled = controlsBright,
                            hapticsEnabled = settings.hapticsEnabled,
                            onPressedChange = { dispatchButton(GamepadButton.MENU, it) }
                        )
                    }

                    Spacer(modifier = Modifier.height(CloudPadTokens.Space8))

                    UtilityHardwareButton(
                        iconKind = UtilityIconKind.SHARE_CAPTURE,
                        pressed = GamepadButton.SHARE in inputState.pressedButtons,
                        skin = skin,
                        isConnected = isConnected,
                        enabled = controlsBright,
                        hapticsEnabled = settings.hapticsEnabled,
                        onPressedChange = { dispatchButton(GamepadButton.SHARE, it) }
                    )

                    if (settings.showPacketInspector && !isEditLayoutMode) {
                        Spacer(modifier = Modifier.height(CloudPadTokens.Space8))
                        Text(
                            text = lastPacketHex,
                            style = CloudPadTokens.TypeLabel.copy(
                                fontFamily = FontFamily.Monospace,
                                color = CloudPadTokens.TextSecondary
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            DraggableControlSlot(
                control = EditableControl.FACE_CLUSTER,
                placement = resolvedPlacement(EditableControl.FACE_CLUSTER),
                deckWidthPx = deckWidthPx,
                deckHeightPx = deckHeightPx,
                isEditMode = isEditLayoutMode,
                isSelected = selectedControl == EditableControl.FACE_CLUSTER,
                accentColor = accent,
                onSelect = { selectedControl = EditableControl.FACE_CLUSTER },
                onDragDelta = { dx, dy -> draftPlacements[EditableControl.FACE_CLUSTER] = ControlPlacement(dx, dy, resolvedPlacement(EditableControl.FACE_CLUSTER).scale).clamped() },
                onDragCommit = ::persistDraftMap
            ) { scale ->
                FaceButtonCluster(
                    pressedButtons = inputState.pressedButtons,
                    skin = skin,
                    enabled = controlsBright,
                    hapticsEnabled = settings.hapticsEnabled,
                    clusterSize = (baseFaceSize * scale).coerceIn(96.dp, 196.dp),
                    onButtonStateChange = dispatchButton
                )
            }

            DraggableControlSlot(
                control = EditableControl.RIGHT_STICK,
                placement = resolvedPlacement(EditableControl.RIGHT_STICK),
                deckWidthPx = deckWidthPx,
                deckHeightPx = deckHeightPx,
                isEditMode = isEditLayoutMode,
                isSelected = selectedControl == EditableControl.RIGHT_STICK,
                accentColor = accent,
                onSelect = { selectedControl = EditableControl.RIGHT_STICK },
                onDragDelta = { dx, dy -> draftPlacements[EditableControl.RIGHT_STICK] = ControlPlacement(dx, dy, resolvedPlacement(EditableControl.RIGHT_STICK).scale).clamped() },
                onDragCommit = ::persistDraftMap
            ) { scale ->
                val targetSize = if (skin == ControllerSkin.ARCADE) (baseStickSize - 8.dp) else baseStickSize
                AnalogThumbstick(
                    stickPosition = inputState.rightStick,
                    skin = skin,
                    enabled = controlsBright,
                    hapticsEnabled = settings.hapticsEnabled,
                    label = "R",
                    size = (targetSize * scale).coerceIn(84.dp, 180.dp),
                    onMove = { rx, ry ->
                        if (controlsEnabled) {
                            isRightThumbDragging = true
                            dispatchRightStick(rx, ry)
                        }
                    },
                    onRelease = {
                        isRightThumbDragging = false
                        if (controlsEnabled) onRightStickRelease()
                    }
                )
            }

            DraggableControlSlot(
                control = EditableControl.R3,
                placement = resolvedPlacement(EditableControl.R3),
                deckWidthPx = deckWidthPx,
                deckHeightPx = deckHeightPx,
                isEditMode = isEditLayoutMode,
                isSelected = selectedControl == EditableControl.R3,
                accentColor = accent,
                onSelect = { selectedControl = EditableControl.R3 },
                onDragDelta = { dx, dy -> draftPlacements[EditableControl.R3] = ControlPlacement(dx, dy, resolvedPlacement(EditableControl.R3).scale).clamped() },
                onDragCommit = ::persistDraftMap
            ) {
                UtilityHardwareButton(
                    iconKind = UtilityIconKind.R3_TEXT,
                    pressed = GamepadButton.R3 in inputState.pressedButtons,
                    skin = skin,
                    isConnected = isConnected,
                    enabled = controlsBright,
                    hapticsEnabled = settings.hapticsEnabled,
                    onPressedChange = { dispatchButton(GamepadButton.R3, it) }
                )
            }

            // Compact Top HUD Bar sized to clear LB/RB even on 640dp compact phones
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = CloudPadTokens.Space4),
                horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space4),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (isEditLayoutMode) {
                            onToggleEditLayout()
                        } else {
                            onExitFullscreen()
                        }
                    },
                    modifier = Modifier
                        .size(CloudPadTokens.MinTapTarget)
                        .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                        .background(CloudPadTokens.SurfaceCard.copy(alpha = 0.92f))
                        .border(1.dp, CloudPadTokens.BorderStrong, RoundedCornerShape(CloudPadTokens.RadiusDefault))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Pairing Hub",
                        tint = CloudPadTokens.TextPrimary
                    )
                }

                val statusText = when {
                    isEditLayoutMode -> "Drag"
                    hidStatus is HidStatus.Connected -> hidStatus.host.name
                    settings.practiceModeEnabled -> "Practice"
                    else -> "Offline"
                }
                Surface(
                    modifier = Modifier
                        .widthIn(min = CloudPadTokens.MinTapTarget, max = 104.dp)
                        .defaultMinSize(minHeight = CloudPadTokens.MinTapTarget)
                        .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                        .clickable(enabled = !isEditLayoutMode) { onEnablePracticeOrPair() },
                    color = when {
                        isEditLayoutMode -> accent.copy(alpha = 0.22f)
                        isConnected -> CloudPadTokens.SuccessBg
                        else -> CloudPadTokens.SurfaceCard.copy(alpha = 0.92f)
                    },
                    shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                    border = BorderStroke(
                        1.dp,
                        when {
                            isEditLayoutMode -> accent
                            isConnected -> CloudPadTokens.SuccessBorder
                            else -> CloudPadTokens.BorderStrong
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = CloudPadTokens.Space8, vertical = CloudPadTokens.Space8),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space4)
                    ) {
                        Icon(
                            imageVector = when {
                                isEditLayoutMode -> Icons.Rounded.Tune
                                isConnected -> Icons.Rounded.BluetoothConnected
                                else -> Icons.Rounded.BluetoothDisabled
                            },
                            contentDescription = null,
                            tint = when {
                                isEditLayoutMode -> accent
                                isConnected -> CloudPadTokens.SuccessText
                                else -> CloudPadTokens.TextSecondary
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = statusText,
                            style = CloudPadTokens.TypeLabel.copy(
                                color = if (isConnected && !isEditLayoutMode) CloudPadTokens.SuccessText else CloudPadTokens.TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .defaultMinSize(minWidth = CloudPadTokens.MinTapTarget, minHeight = CloudPadTokens.MinTapTarget)
                        .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                        .clickable { onToggleSkin() },
                    color = CloudPadTokens.SurfaceCard.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                    border = BorderStroke(1.dp, accent)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = CloudPadTokens.Space8, vertical = CloudPadTokens.Space8),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space4)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(text = skin.label, style = CloudPadTokens.TypeLabel, maxLines = 1)
                    }
                }

                IconButton(
                    onClick = onToggleEditLayout,
                    modifier = Modifier
                        .size(CloudPadTokens.MinTapTarget)
                        .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                        .background(if (isEditLayoutMode) accent else CloudPadTokens.SurfaceCard.copy(alpha = 0.92f))
                        .border(
                            1.dp,
                            if (isEditLayoutMode) accent else CloudPadTokens.BorderStrong,
                            RoundedCornerShape(CloudPadTokens.RadiusDefault)
                        )
                ) {
                    Icon(
                        imageVector = if (isEditLayoutMode) Icons.Rounded.Check else Icons.Rounded.Tune,
                        contentDescription = if (isEditLayoutMode) "Finish Layout Edit" else "Customize Layout",
                        tint = if (isEditLayoutMode) onAccent else CloudPadTokens.TextPrimary
                    )
                }

                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .size(CloudPadTokens.MinTapTarget)
                        .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                        .background(CloudPadTokens.SurfaceCard.copy(alpha = 0.92f))
                        .border(1.dp, CloudPadTokens.BorderStrong, RoundedCornerShape(CloudPadTokens.RadiusDefault))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Controller Settings",
                        tint = CloudPadTokens.TextPrimary
                    )
                }
            }

            // Dockable Floating Layout Customization Deck (flips Top / Bottom so zero buttons are obscured)
            AnimatedVisibility(
                visible = isEditLayoutMode,
                modifier = Modifier.align(if (dockEditorTop) Alignment.TopCenter else Alignment.BottomCenter)
            ) {
                val activePlacement = resolvedPlacement(selectedControl)
                val scalePct = (activePlacement.scale * 100f).roundToInt()

                Surface(
                    modifier = Modifier
                        .widthIn(max = 448.dp)
                        .padding(
                            top = if (dockEditorTop) 52.dp else 0.dp,
                            bottom = if (dockEditorTop) 0.dp else CloudPadTokens.Space4
                        ),
                    color = CloudPadTokens.SurfaceCard.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.85f))
                ) {
                    Column(
                        modifier = Modifier.padding(CloudPadTokens.Space8),
                        verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)
                    ) {
                        // 1-Tap Automatic Layout Adjuster Presets
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space4)
                        ) {
                            LayoutPreset.entries.forEach { preset ->
                                val isPresetActive = preset == settings.layoutPreset && settings.customLayout.isEmpty()
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = CloudPadTokens.MinTapTarget)
                                        .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                                        .clickable { onApplyLayoutPreset(preset) },
                                    color = if (isPresetActive) accent.copy(alpha = 0.22f) else CloudPadTokens.SurfaceWell,
                                    shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isPresetActive) accent else CloudPadTokens.BorderSubtle
                                    )
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = CloudPadTokens.Space4, vertical = CloudPadTokens.Space8)
                                    ) {
                                        Text(
                                            text = preset.label,
                                            style = CloudPadTokens.TypeLabel.copy(
                                                color = if (isPresetActive) CloudPadTokens.TextPrimary else CloudPadTokens.TextSecondary
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Selected Control Resizer + Dock Flip + Reset + Done
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${selectedControl.label} · $scalePct%",
                                style = CloudPadTokens.TypeBodyStrong,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space4),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        val nextScale = (activePlacement.scale - 0.05f).coerceAtLeast(0.75f)
                                        draftPlacements[selectedControl] = activePlacement.copy(scale = nextScale).clamped()
                                        persistDraftMap()
                                    },
                                    enabled = activePlacement.scale > 0.76f,
                                    modifier = Modifier
                                        .size(CloudPadTokens.MinTapTarget)
                                        .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                                        .background(CloudPadTokens.SurfaceWell)
                                        .border(1.dp, CloudPadTokens.BorderStrong, RoundedCornerShape(CloudPadTokens.RadiusDefault))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
                                        contentDescription = "Shrink Control",
                                        tint = CloudPadTokens.TextPrimary
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        val nextScale = (activePlacement.scale + 0.05f).coerceAtMost(1.35f)
                                        draftPlacements[selectedControl] = activePlacement.copy(scale = nextScale).clamped()
                                        persistDraftMap()
                                    },
                                    enabled = activePlacement.scale < 1.34f,
                                    modifier = Modifier
                                        .size(CloudPadTokens.MinTapTarget)
                                        .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                                        .background(CloudPadTokens.SurfaceWell)
                                        .border(1.dp, CloudPadTokens.BorderStrong, RoundedCornerShape(CloudPadTokens.RadiusDefault))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Enlarge Control",
                                        tint = CloudPadTokens.TextPrimary
                                    )
                                }

                                IconButton(
                                    onClick = { dockEditorTop = !dockEditorTop },
                                    modifier = Modifier
                                        .size(CloudPadTokens.MinTapTarget)
                                        .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                                        .background(CloudPadTokens.SurfaceWell)
                                        .border(1.dp, CloudPadTokens.BorderStrong, RoundedCornerShape(CloudPadTokens.RadiusDefault))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SwapVert,
                                        contentDescription = if (dockEditorTop) "Dock Editor Bottom" else "Dock Editor Top",
                                        tint = CloudPadTokens.TextPrimary
                                    )
                                }

                                IconButton(
                                    onClick = onResetCustomLayout,
                                    modifier = Modifier
                                        .size(CloudPadTokens.MinTapTarget)
                                        .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                                        .background(CloudPadTokens.SurfaceWell)
                                        .border(1.dp, CloudPadTokens.BorderStrong, RoundedCornerShape(CloudPadTokens.RadiusDefault))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RestartAlt,
                                        contentDescription = "Reset Layout",
                                        tint = CloudPadTokens.TextPrimary
                                    )
                                }

                                Button(
                                    onClick = onToggleEditLayout,
                                    modifier = Modifier.defaultMinSize(minWidth = CloudPadTokens.MinTapTarget, minHeight = CloudPadTokens.MinTapTarget),
                                    shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accent,
                                        contentColor = onAccent
                                    )
                                ) {
                                    Icon(imageVector = Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(CloudPadTokens.Space4))
                                    Text(text = "Done", style = CloudPadTokens.TypeLabel.copy(color = onAccent))
                                }
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(CloudPadTokens.Space12)
        )
    }
}

@Composable
private fun DraggableControlSlot(
    control: EditableControl,
    placement: ControlPlacement,
    deckWidthPx: Float,
    deckHeightPx: Float,
    isEditMode: Boolean,
    isSelected: Boolean,
    accentColor: Color,
    onSelect: () -> Unit,
    onDragDelta: (Float, Float) -> Unit,
    onDragCommit: () -> Unit,
    content: @Composable (scale: Float) -> Unit
) {
    var slotSize by remember { mutableStateOf(IntSize.Zero) }
    val currentPlacement by rememberUpdatedState(placement)
    val availW = (deckWidthPx - slotSize.width).coerceAtLeast(1f)
    val availH = (deckHeightPx - slotSize.height).coerceAtLeast(1f)
    val posX = (placement.xFrac * availW).roundToInt()
    val posY = (placement.yFrac * availH).roundToInt()

    Box(
        modifier = Modifier
            .offset { IntOffset(posX, posY) }
            .onSizeChanged { slotSize = it }
    ) {
        content(placement.scale)

        if (isEditMode) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                    .background(
                        if (isSelected) accentColor.copy(alpha = 0.14f) else CloudPadTokens.BgObsidian.copy(alpha = 0.12f)
                    )
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) accentColor else CloudPadTokens.BorderStrong,
                        shape = RoundedCornerShape(CloudPadTokens.RadiusDefault)
                    )
                    .pointerInput(control, availW, availH) {
                        detectTapGestures { onSelect() }
                    }
                    .pointerInput(control, availW, availH) {
                        detectDragGestures(
                            onDragStart = { onSelect() },
                            onDragEnd = { onDragCommit() },
                            onDragCancel = { onDragCommit() }
                        ) { change, dragAmount ->
                            change.consume()
                            val cur = currentPlacement
                            val nextX = ((cur.xFrac * availW + dragAmount.x) / availW).coerceIn(0f, 1f)
                            val nextY = ((cur.yFrac * availH + dragAmount.y) / availH).coerceIn(0f, 1f)
                            onDragDelta(nextX, nextY)
                        }
                    }
            )
        }
    }
}

@Composable
private fun DualSenseTouchpadPlate(
    enabled: Boolean,
    isConnected: Boolean,
    pressed: Boolean,
    hapticsEnabled: Boolean,
    height: Dp = 48.dp,
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val currentOnPressed by rememberUpdatedState(onPressedChange)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val dotPoints = remember { ArrayList<Offset>(28) }

    Box(
        modifier = modifier
            .height(height)
            .defaultMinSize(minHeight = CloudPadTokens.MinTapTarget)
            .semantics { contentDescription = "DualSense Touchpad" }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    try {
                        currentOnPressed(true)
                        if (currentHaptics) {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        }
                        val pointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                        }
                    } finally {
                        currentOnPressed(false)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val dip = if (pressed && enabled) 2.dp.toPx() else 0f
            val lightbar = when {
                !enabled -> CloudPadTokens.BorderSubtle
                pressed -> Color(0xFF93C5FD)
                isConnected -> CloudPadTokens.DualSenseBlue
                else -> CloudPadTokens.DualSenseBlue.copy(alpha = 0.65f)
            }

            val path = Path().apply {
                moveTo(10.dp.toPx(), dip)
                lineTo(w - 10.dp.toPx(), dip)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    colors = if (pressed && enabled) {
                        listOf(Color(0xFF28334A), Color(0xFF171D2B))
                    } else {
                        listOf(Color(0xFF1F2636), Color(0xFF131722))
                    }
                )
            )
            drawPath(
                path = path,
                color = if (pressed && enabled) lightbar else Color(0xFF39445B),
                style = Stroke(width = if (pressed && enabled) 2.dp.toPx() else 1.5.dp.toPx())
            )

            // Batched DualSense touchpad micro-dot grid
            dotPoints.clear()
            for (row in 1..3) {
                val py = dip + h * (row / 4f)
                for (col in 1..7) {
                    dotPoints.add(Offset(w * (col / 8f), py))
                }
            }
            drawPoints(
                points = dotPoints,
                pointMode = PointMode.Points,
                color = Color.White.copy(alpha = if (enabled) 0.14f else 0.05f),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )

            drawLine(
                color = lightbar,
                start = Offset(2.dp.toPx(), dip + 4.dp.toPx()),
                end = Offset(0.dp.toPx(), h - 4.dp.toPx()),
                strokeWidth = if (pressed) 4.dp.toPx() else 3.dp.toPx()
            )
            drawLine(
                color = lightbar,
                start = Offset(w - 2.dp.toPx(), dip + 4.dp.toPx()),
                end = Offset(w, h - 4.dp.toPx()),
                strokeWidth = if (pressed) 4.dp.toPx() else 3.dp.toPx()
            )
        }
    }
}

@Composable
private fun ControllerChassisBackdrop(
    skin: ControllerSkin,
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = CloudPadTokens.accentFor(skin)
    Canvas(modifier = modifier) {
        val w = this.size.width
        val h = this.size.height
        val padX = 12.dp.toPx()
        val padY = 16.dp.toPx()
        val shellRect = Size(w - padX * 2f, h - padY * 1.6f)

        when (skin) {
            ControllerSkin.XBOX -> {
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF1B212E), Color(0xFF0E121A), Color(0xFF080A0F)),
                        center = Offset(w / 2f, h * 0.42f),
                        radius = w * 0.65f
                    ),
                    topLeft = Offset(padX, padY),
                    size = shellRect,
                    cornerRadius = CornerRadius(44.dp.toPx())
                )
                // Ergonomic Xbox grip contour highlights
                drawLine(
                    color = Color.White.copy(alpha = 0.06f),
                    start = Offset(w * 0.22f, padY + 4.dp.toPx()),
                    end = Offset(w * 0.78f, padY + 4.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )
                drawRoundRect(
                    color = if (isConnected) accent.copy(alpha = 0.34f) else CloudPadTokens.XboxShellRim,
                    topLeft = Offset(padX, padY),
                    size = shellRect,
                    cornerRadius = CornerRadius(44.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
            ControllerSkin.DUALSENSE -> {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF283042), Color(0xFF11151E))
                    ),
                    topLeft = Offset(padX, padY),
                    size = shellRect,
                    cornerRadius = CornerRadius(44.dp.toPx())
                )
                val leftWing = Path().apply {
                    moveTo(w * 0.30f, padY)
                    lineTo(56.dp.toPx(), padY)
                    quadraticTo(padX, padY, padX, 60.dp.toPx())
                    lineTo(padX, h - 56.dp.toPx())
                    quadraticTo(padX, h - 12.dp.toPx(), 56.dp.toPx(), h - 12.dp.toPx())
                    lineTo(w * 0.22f, h - 12.dp.toPx())
                    quadraticTo(w * 0.26f, h * 0.55f, w * 0.30f, padY)
                    close()
                }
                drawPath(path = leftWing, color = CloudPadTokens.DualSenseShell.copy(alpha = 0.16f))

                val rightWing = Path().apply {
                    moveTo(w * 0.70f, padY)
                    lineTo(w - 56.dp.toPx(), padY)
                    quadraticTo(w - padX, padY, w - padX, 60.dp.toPx())
                    lineTo(w - padX, h - 56.dp.toPx())
                    quadraticTo(w - padX, h - 12.dp.toPx(), w - 56.dp.toPx(), h - 12.dp.toPx())
                    lineTo(w * 0.78f, h - 12.dp.toPx())
                    quadraticTo(w * 0.74f, h * 0.55f, w * 0.70f, padY)
                    close()
                }
                drawPath(path = rightWing, color = CloudPadTokens.DualSenseShell.copy(alpha = 0.16f))

                drawRoundRect(
                    color = if (isConnected) accent.copy(alpha = 0.38f) else Color(0xFF475569),
                    topLeft = Offset(padX, padY),
                    size = shellRect,
                    cornerRadius = CornerRadius(44.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
            ControllerSkin.SWITCH_PRO -> {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF202531), Color(0xFF10131B))
                    ),
                    topLeft = Offset(padX, padY),
                    size = shellRect,
                    cornerRadius = CornerRadius(44.dp.toPx())
                )
                drawRoundRect(
                    color = CloudPadTokens.SwitchNeonBlue.copy(alpha = 0.18f),
                    topLeft = Offset(padX, padY),
                    size = Size(w * 0.14f, shellRect.height),
                    cornerRadius = CornerRadius(32.dp.toPx())
                )
                drawRoundRect(
                    color = CloudPadTokens.SwitchNeonRed.copy(alpha = 0.18f),
                    topLeft = Offset(w - padX - w * 0.14f, padY),
                    size = Size(w * 0.14f, shellRect.height),
                    cornerRadius = CornerRadius(32.dp.toPx())
                )
                drawRoundRect(
                    color = if (isConnected) accent.copy(alpha = 0.36f) else Color(0xFF3E485E),
                    topLeft = Offset(padX, padY),
                    size = shellRect,
                    cornerRadius = CornerRadius(44.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
            ControllerSkin.ARCADE -> {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF1D222D), Color(0xFF0E1118))
                    ),
                    topLeft = Offset(padX, padY),
                    size = shellRect,
                    cornerRadius = CornerRadius(24.dp.toPx())
                )
                // Brushed deck corner fasteners for authentic fight-stick cabinet look
                val screwR = 4.dp.toPx()
                val inset = 28.dp.toPx()
                for (pt in listOf(
                    Offset(padX + inset, padY + inset),
                    Offset(w - padX - inset, padY + inset),
                    Offset(padX + inset, padY + shellRect.height - inset),
                    Offset(w - padX - inset, padY + shellRect.height - inset)
                )) {
                    drawCircle(color = Color(0xFF2E3648), radius = screwR, center = pt)
                    drawCircle(color = Color(0xFF0B0D12), radius = screwR * 0.45f, center = pt)
                }
                drawRoundRect(
                    color = if (isConnected) CloudPadTokens.ArcadeAmber.copy(alpha = 0.48f) else CloudPadTokens.ArcadeAmber.copy(alpha = 0.24f),
                    topLeft = Offset(padX, padY),
                    size = shellRect,
                    cornerRadius = CornerRadius(24.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
    }
}
