package com.cloudpad.controller.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import com.cloudpad.controller.model.ControllerSkin

private val CloudPadDarkScheme = darkColorScheme(
    primary = CloudPadTokens.XboxGreen,
    onPrimary = CloudPadTokens.XboxOnGreen,
    secondary = CloudPadTokens.DualSenseBlue,
    onSecondary = CloudPadTokens.DualSenseOnBlue,
    background = CloudPadTokens.BgObsidian,
    onBackground = CloudPadTokens.TextPrimary,
    surface = CloudPadTokens.SurfaceCard,
    onSurface = CloudPadTokens.TextPrimary,
    surfaceVariant = CloudPadTokens.SurfaceElevated,
    onSurfaceVariant = CloudPadTokens.TextSecondary,
    outline = CloudPadTokens.BorderSubtle,
    error = CloudPadTokens.ErrorBorder,
    onError = CloudPadTokens.TextPrimary
)

private val CloudPadTypography = Typography(
    displaySmall = CloudPadTokens.TypeDisplay,
    titleLarge = CloudPadTokens.TypeTitle,
    titleMedium = CloudPadTokens.TypeTitle,
    bodyLarge = CloudPadTokens.TypeBodyStrong,
    bodyMedium = CloudPadTokens.TypeBody,
    labelLarge = CloudPadTokens.TypeLabel,
    labelMedium = CloudPadTokens.TypeLabel,
    labelSmall = CloudPadTokens.TypeLabel
)

private val CloudPadShapes = Shapes(
    small = RoundedCornerShape(CloudPadTokens.RadiusDefault),
    medium = RoundedCornerShape(CloudPadTokens.RadiusDefault),
    large = RoundedCornerShape(CloudPadTokens.RadiusDefault),
    extraLarge = RoundedCornerShape(CloudPadTokens.RadiusSheetTop)
)

@Composable
fun CloudPadTheme(
    skin: ControllerSkin = ControllerSkin.XBOX,
    content: @Composable () -> Unit
) {
    val accentPrimary = when (skin) {
        ControllerSkin.XBOX -> CloudPadTokens.XboxGreen
        ControllerSkin.DUALSENSE -> CloudPadTokens.DualSenseBlue
        ControllerSkin.SWITCH_PRO -> CloudPadTokens.SwitchNeonRed
        ControllerSkin.ARCADE -> CloudPadTokens.ArcadeAmber
    }
    val onAccentPrimary = when (skin) {
        ControllerSkin.XBOX -> CloudPadTokens.XboxOnGreen
        ControllerSkin.DUALSENSE -> CloudPadTokens.BgObsidian
        ControllerSkin.SWITCH_PRO -> CloudPadTokens.BgObsidian
        ControllerSkin.ARCADE -> CloudPadTokens.BgObsidian
    }

    MaterialTheme(
        colorScheme = CloudPadDarkScheme.copy(
            primary = accentPrimary,
            onPrimary = onAccentPrimary
        ),
        typography = CloudPadTypography,
        shapes = CloudPadShapes,
        content = content
    )
}
