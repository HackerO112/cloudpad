package com.cloudpad.controller.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cloudpad.controller.model.ControllerSettings
import com.cloudpad.controller.model.ControllerSkin
import com.cloudpad.controller.model.LayoutPreset
import com.cloudpad.controller.model.MappingPreset
import com.cloudpad.controller.model.TargetPlatform
import com.cloudpad.controller.ui.theme.CloudPadTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsBottomSheet(
    settings: ControllerSettings,
    lastPacketHex: String,
    onDismiss: () -> Unit,
    onSelectSkin: (ControllerSkin) -> Unit,
    onSelectLayoutPreset: (LayoutPreset) -> Unit,
    onOpenLayoutEditor: () -> Unit,
    onSelectPlatform: (TargetPlatform) -> Unit,
    onSelectMapping: (MappingPreset) -> Unit,
    onDeadzoneChange: (Int) -> Unit,
    onSensitivityChange: (Int) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onAnalogTriggersChange: (Boolean) -> Unit,
    onDigitalTriggerFallbackChange: (Boolean) -> Unit,
    onNintendoMatchLabelsChange: (Boolean) -> Unit,
    onGyroAimChange: (Boolean) -> Unit,
    onKeepAwakeChange: (Boolean) -> Unit,
    onPracticeModeChange: (Boolean) -> Unit,
    onInspectorChange: (Boolean) -> Unit,
    onResetDefaults: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = CloudPadTokens.accentFor(settings.skin)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CloudPadTokens.SurfaceCard,
        contentColor = CloudPadTokens.TextPrimary,
        shape = RoundedCornerShape(
            topStart = CloudPadTokens.RadiusSheetTop,
            topEnd = CloudPadTokens.RadiusSheetTop
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CloudPadTokens.Space16)
                .padding(bottom = CloudPadTokens.Space24),
            verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space16)
        ) {
            Text(
                text = "Controller Settings",
                style = CloudPadTokens.TypeTitle
            )

            Column(verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)) {
                Text(text = "Controller Layout", style = CloudPadTokens.TypeLabel.copy(color = CloudPadTokens.TextSecondary))
                SkinSegmentedControl(
                    selectedSkin = settings.skin,
                    onSelectSkin = onSelectSkin,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)) {
                Text(text = "Screen Button Layout", style = CloudPadTokens.TypeLabel.copy(color = CloudPadTokens.TextSecondary))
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
                if (settings.customLayout.isNotEmpty()) {
                    Text(
                        text = "${settings.customLayout.size} custom control position(s) active",
                        style = CloudPadTokens.TypeBody
                    )
                }
                OutlinedButton(
                    onClick = onOpenLayoutEditor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = CloudPadTokens.MinTapTarget),
                    shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                    border = BorderStroke(1.dp, CloudPadTokens.BorderStrong)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(CloudPadTokens.Space8))
                    Text(
                        text = "Customize Positions on Screen",
                        style = CloudPadTokens.TypeLabel.copy(color = CloudPadTokens.TextPrimary)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)) {
                Text(text = "Target Cloud Platform", style = CloudPadTokens.TypeLabel.copy(color = CloudPadTokens.TextSecondary))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8),
                    verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)
                ) {
                    TargetPlatform.entries.forEach { platform ->
                        TactileActionChip(
                            label = platform.label,
                            icon = Icons.Rounded.Devices,
                            selected = platform == settings.targetPlatform,
                            accentColor = accent,
                            onClick = { onSelectPlatform(platform) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)) {
                Text(text = "Bluetooth HID Mapping", style = CloudPadTokens.TypeLabel.copy(color = CloudPadTokens.TextSecondary))
                MappingPreset.entries.forEach { preset ->
                    val selected = preset == settings.mappingPreset
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = CloudPadTokens.MinTapTarget)
                            .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                            .clickable { onSelectMapping(preset) },
                        color = if (selected) CloudPadTokens.SurfaceElevated else CloudPadTokens.SurfaceWell,
                        shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                        border = BorderStroke(1.dp, if (selected) accent else CloudPadTokens.BorderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(CloudPadTokens.Space12),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space12)
                        ) {
                            Icon(
                                imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (selected) accent else CloudPadTokens.TextSecondary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = preset.label, style = CloudPadTokens.TypeBodyStrong)
                                Text(text = preset.summary, style = CloudPadTokens.TypeBody)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = CloudPadTokens.BorderSubtle)

            StepperSettingRow(
                title = "Stick Deadzone",
                subtitle = "Filters center thumb drift",
                valueText = "${settings.deadzonePercent}%",
                canDecrement = settings.deadzonePercent > 0,
                canIncrement = settings.deadzonePercent < 30,
                onDecrement = { onDeadzoneChange((settings.deadzonePercent - 2).coerceAtLeast(0)) },
                onIncrement = { onDeadzoneChange((settings.deadzonePercent + 2).coerceAtMost(30)) }
            )

            StepperSettingRow(
                title = "Stick Sensitivity",
                subtitle = "Scales analog aim speed",
                valueText = "${settings.sensitivityPercent}%",
                canDecrement = settings.sensitivityPercent > 50,
                canIncrement = settings.sensitivityPercent < 150,
                onDecrement = { onSensitivityChange((settings.sensitivityPercent - 10).coerceAtLeast(50)) },
                onIncrement = { onSensitivityChange((settings.sensitivityPercent + 10).coerceAtMost(150)) }
            )

            HorizontalDivider(color = CloudPadTokens.BorderSubtle)

            ToggleSettingRow(
                title = "Gyro Motion Aim",
                subtitle = "Tilt phone in Fullscreen Mode to fine-aim Right Stick",
                checked = settings.gyroAimEnabled,
                accent = accent,
                onCheckedChange = onGyroAimChange
            )

            ToggleSettingRow(
                title = "Tactile Haptics",
                subtitle = "Vibrate on button press & D-pad step",
                checked = settings.hapticsEnabled,
                accent = accent,
                onCheckedChange = onHapticsChange
            )

            ToggleSettingRow(
                title = "Analog Triggers (LT/RT)",
                subtitle = "Slide vertically for throttle & brake feathering",
                checked = settings.analogTriggersEnabled,
                accent = accent,
                onCheckedChange = onAnalogTriggersChange
            )

            ToggleSettingRow(
                title = "Digital Trigger Bit Fallback",
                subtitle = "Also send button 9/10 on Android/Steam (always active in PC/Cloud W3C mode)",
                checked = settings.digitalTriggerFallback || settings.mappingPreset == MappingPreset.STANDARD_CLOUD_PC,
                accent = accent,
                onCheckedChange = onDigitalTriggerFallbackChange
            )

            ToggleSettingRow(
                title = "Switch Face Match Labels (A↔B, X↔Y)",
                subtitle = "For Nintendo emulators: press printed A/B/X/Y labels instead of Xbox positions",
                checked = settings.nintendoMatchLabels,
                accent = accent,
                onCheckedChange = onNintendoMatchLabelsChange
            )

            ToggleSettingRow(
                title = "Keep Screen Awake",
                subtitle = "Prevent sleep while holding controller",
                checked = settings.keepScreenAwake,
                accent = accent,
                onCheckedChange = onKeepAwakeChange
            )

            ToggleSettingRow(
                title = "Practice Mode (Offline Test)",
                subtitle = "Enable touch controls before Bluetooth pairing",
                checked = settings.practiceModeEnabled,
                accent = accent,
                onCheckedChange = onPracticeModeChange
            )

            ToggleSettingRow(
                title = "Live HID Packet Inspector",
                subtitle = "Show 14-byte raw Bluetooth report hex",
                checked = settings.showPacketInspector,
                accent = accent,
                onCheckedChange = onInspectorChange
            )

            if (settings.showPacketInspector) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                        .background(CloudPadTokens.SurfaceWell)
                        .border(1.dp, CloudPadTokens.BorderSubtle, RoundedCornerShape(CloudPadTokens.RadiusDefault))
                        .padding(CloudPadTokens.Space12),
                    verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space4)
                ) {
                    Text(
                        text = "HID Report ID 0x01 (14 bytes)",
                        style = CloudPadTokens.TypeLabel.copy(color = CloudPadTokens.TextSecondary)
                    )
                    Text(
                        text = lastPacketHex,
                        style = CloudPadTokens.TypeBodyStrong.copy(fontFamily = FontFamily.Monospace)
                    )
                }
            }

            OutlinedButton(
                onClick = onResetDefaults,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = CloudPadTokens.MinTapTarget),
                shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                border = BorderStroke(1.dp, CloudPadTokens.BorderStrong),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CloudPadTokens.TextPrimary)
            ) {
                Icon(imageVector = Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(CloudPadTokens.Space8))
                Text(text = "Reset Calibration Defaults", style = CloudPadTokens.TypeLabel)
            }
        }
    }
}

@Composable
private fun StepperSettingRow(
    title: String,
    subtitle: String,
    valueText: String,
    canDecrement: Boolean,
    canIncrement: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = CloudPadTokens.MinTapTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = CloudPadTokens.TypeBodyStrong)
            Text(text = subtitle, style = CloudPadTokens.TypeBody)
        }
        Spacer(modifier = Modifier.width(CloudPadTokens.Space12))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)
        ) {
            IconButton(
                onClick = onDecrement,
                enabled = canDecrement,
                modifier = Modifier
                    .size(CloudPadTokens.MinTapTarget)
                    .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                    .background(CloudPadTokens.SurfaceElevated)
                    .border(
                        1.dp,
                        if (canDecrement) CloudPadTokens.BorderStrong else CloudPadTokens.BorderSubtle,
                        RoundedCornerShape(CloudPadTokens.RadiusDefault)
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Decrease $title",
                    tint = if (canDecrement) CloudPadTokens.TextPrimary else CloudPadTokens.TextDisabled
                )
            }

            Text(
                text = valueText,
                style = CloudPadTokens.TypeTitle,
                modifier = Modifier.width(56.dp),
                textAlign = TextAlign.Center
            )

            IconButton(
                onClick = onIncrement,
                enabled = canIncrement,
                modifier = Modifier
                    .size(CloudPadTokens.MinTapTarget)
                    .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                    .background(CloudPadTokens.SurfaceElevated)
                    .border(
                        1.dp,
                        if (canIncrement) CloudPadTokens.BorderStrong else CloudPadTokens.BorderSubtle,
                        RoundedCornerShape(CloudPadTokens.RadiusDefault)
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase $title",
                    tint = if (canIncrement) CloudPadTokens.TextPrimary else CloudPadTokens.TextDisabled
                )
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = CloudPadTokens.MinTapTarget)
            .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = CloudPadTokens.Space4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = CloudPadTokens.TypeBodyStrong)
            Text(text = subtitle, style = CloudPadTokens.TypeBody)
        }
        Spacer(modifier = Modifier.width(CloudPadTokens.Space12))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CloudPadTokens.TextPrimary,
                checkedTrackColor = accent,
                uncheckedThumbColor = CloudPadTokens.TextSecondary,
                uncheckedTrackColor = CloudPadTokens.SurfaceWell,
                uncheckedBorderColor = CloudPadTokens.BorderStrong
            )
        )
    }
}
