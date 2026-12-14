package com.cloudpad.controller.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.cloudpad.controller.model.ControllerSkin
import com.cloudpad.controller.ui.theme.CloudPadTokens

@Composable
fun ErrorRecoveryCard(
    title: String,
    explanation: String,
    ctaLabel: String,
    onRetry: () -> Unit,
    secondaryCtaLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
            .background(CloudPadTokens.ErrorBg)
            .border(
                width = 1.dp,
                color = CloudPadTokens.ErrorBorder,
                shape = RoundedCornerShape(CloudPadTokens.RadiusDefault)
            )
            .padding(CloudPadTokens.Space16),
        verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space12)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space12)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = CloudPadTokens.ErrorText,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = title,
                style = CloudPadTokens.TypeTitle.copy(color = CloudPadTokens.TextPrimary)
            )
        }
        Text(
            text = explanation,
            style = CloudPadTokens.TypeBody.copy(color = CloudPadTokens.ErrorText)
        )
        Button(
            onClick = onRetry,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = CloudPadTokens.MinTapTarget),
            shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
            colors = ButtonDefaults.buttonColors(
                containerColor = CloudPadTokens.ErrorActionBg,
                contentColor = CloudPadTokens.TextPrimary
            )
        ) {
            Text(text = ctaLabel, style = CloudPadTokens.TypeLabel.copy(color = CloudPadTokens.TextPrimary))
        }
        if (secondaryCtaLabel != null && onSecondaryAction != null) {
            OutlinedButton(
                onClick = onSecondaryAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = CloudPadTokens.MinTapTarget),
                shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                border = BorderStroke(1.dp, CloudPadTokens.ErrorBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CloudPadTokens.TextPrimary)
            ) {
                Text(
                    text = secondaryCtaLabel,
                    style = CloudPadTokens.TypeLabel.copy(color = CloudPadTokens.TextPrimary)
                )
            }
        }
    }
}

@Composable
fun EmptyHostsCard(
    ctaLabel: String,
    onAction: () -> Unit,
    actionEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
            .background(CloudPadTokens.SurfaceCard)
            .border(
                width = 1.dp,
                color = CloudPadTokens.BorderSubtle,
                shape = RoundedCornerShape(CloudPadTokens.RadiusDefault)
            )
            .padding(CloudPadTokens.Space24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space12)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.BluetoothSearching,
            contentDescription = null,
            tint = CloudPadTokens.TextSecondary,
            modifier = Modifier.size(32.dp)
        )
        Text(
            text = "No paired PC, TV, or phone found yet.",
            style = CloudPadTokens.TypeBody
        )
        OutlinedButton(
            onClick = onAction,
            enabled = actionEnabled,
            modifier = Modifier.defaultMinSize(
                minWidth = CloudPadTokens.MinTapTarget,
                minHeight = CloudPadTokens.MinTapTarget
            ),
            shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
            border = BorderStroke(
                1.dp,
                if (actionEnabled) CloudPadTokens.BorderStrong else CloudPadTokens.BorderSubtle
            ),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = CloudPadTokens.TextPrimary,
                disabledContentColor = CloudPadTokens.TextDisabled
            )
        ) {
            Text(
                text = ctaLabel,
                style = CloudPadTokens.TypeLabel.copy(
                    color = if (actionEnabled) CloudPadTokens.TextPrimary else CloudPadTokens.TextDisabled
                )
            )
        }
    }
}

@Composable
fun SkinSegmentedControl(
    selectedSkin: ControllerSkin,
    onSelectSkin: (ControllerSkin) -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = remember { ControllerSkin.entries.chunked(2) }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
            .background(CloudPadTokens.SurfaceWell)
            .border(
                width = 1.dp,
                color = CloudPadTokens.BorderSubtle,
                shape = RoundedCornerShape(CloudPadTokens.RadiusDefault)
            )
            .padding(CloudPadTokens.Space4),
        verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space4)
    ) {
        rows.forEach { rowSkins ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space4)
            ) {
                rowSkins.forEach { skin ->
                    val selected = skin == selectedSkin
                    val skinAccent = CloudPadTokens.accentFor(skin)
                    val activeBg = if (selected) CloudPadTokens.chipFillFor(skin) else CloudPadTokens.SurfaceCard.copy(alpha = 0.55f)
                    val borderColor = if (selected) skinAccent else CloudPadTokens.BorderSubtle

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(
                                minWidth = CloudPadTokens.MinTapTarget,
                                minHeight = CloudPadTokens.MinTapTarget
                            )
                            .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                            .clickable { onSelectSkin(skin) },
                        color = activeBg,
                        shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = CloudPadTokens.Space12, vertical = CloudPadTokens.Space8),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(CloudPadTokens.Space8)
                                    .clip(CircleShape)
                                    .background(if (selected) CloudPadTokens.TextPrimary else skinAccent)
                            )
                            Spacer(modifier = Modifier.width(CloudPadTokens.Space8))
                            Text(
                                text = skin.label,
                                style = CloudPadTokens.TypeLabel.copy(
                                    color = if (selected) CloudPadTokens.TextPrimary else CloudPadTokens.TextSecondary
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SetupGuideAccordion(
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
            .background(CloudPadTokens.SurfaceCard)
            .border(
                width = 1.dp,
                color = CloudPadTokens.BorderSubtle,
                shape = RoundedCornerShape(CloudPadTokens.RadiusDefault)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = CloudPadTokens.MinTapTarget)
                .clickable { expanded = !expanded }
                .padding(horizontal = CloudPadTokens.Space16, vertical = CloudPadTokens.Space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = CloudPadTokens.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Cloud Gaming Setup Guide",
                    style = CloudPadTokens.TypeBodyStrong
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse guide" else "Expand guide",
                tint = CloudPadTokens.TextSecondary
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = CloudPadTokens.Space16,
                        end = CloudPadTokens.Space16,
                        bottom = CloudPadTokens.Space16
                    ),
                verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)
            ) {
                Text(
                    text = "1. Tap Scan Nearby below to pair directly with your PC, Smart TV, or second phone—or tap Make Phone Discoverable to pair from the host's Bluetooth menu.",
                    style = CloudPadTokens.TypeBody
                )
                Text(
                    text = "2. Always connect from CloudPad (tapping your PC inside Android's system Bluetooth list tries Phone Audio instead of Gamepad HID and shows Cannot connect).",
                    style = CloudPadTokens.TypeBody
                )
                Text(
                    text = "3. If a host rejects connection after clicking Forget, remove the stale entry on BOTH this phone and the host PC/TV, then pair fresh.",
                    style = CloudPadTokens.TypeBody
                )
                Text(
                    text = "4. Launch Xbox Cloud Gaming, GeForce NOW, Boosteroid, Luna, or Steam Link on the host and open Fullscreen Controller.",
                    style = CloudPadTokens.TypeBody
                )
                Spacer(modifier = Modifier.height(CloudPadTokens.Space4))
                Text(
                    text = "Xiaomi / HyperOS Tip: Set CloudPad Battery Saver to No Restrictions if pairing drops while switching screens.",
                    style = CloudPadTokens.TypeLabel.copy(color = CloudPadTokens.TextSecondary)
                )
            }
        }
    }
}

@Composable
fun TactileActionChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean = true,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = when {
        !enabled -> CloudPadTokens.SurfaceWell
        selected -> accentColor.copy(alpha = 0.20f)
        else -> CloudPadTokens.SurfaceElevated
    }
    val border = when {
        !enabled -> CloudPadTokens.BorderSubtle
        selected -> accentColor
        else -> CloudPadTokens.BorderStrong
    }
    val fg = when {
        !enabled -> CloudPadTokens.TextDisabled
        selected -> CloudPadTokens.TextPrimary
        else -> CloudPadTokens.TextSecondary
    }

    Surface(
        modifier = modifier
            .defaultMinSize(minWidth = CloudPadTokens.MinTapTarget, minHeight = CloudPadTokens.MinTapTarget)
            .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
            .clickable(enabled = enabled, onClick = onClick),
        color = bg,
        shape = RoundedCornerShape(CloudPadTokens.RadiusDefault),
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = CloudPadTokens.Space12, vertical = CloudPadTokens.Space8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = CloudPadTokens.TypeLabel.copy(color = fg),
                maxLines = 1
            )
        }
    }
}
