package com.cloudpad.controller.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cloudpad.controller.model.ControllerSkin

enum class WindowBreakpoint {
    COMPACT,  // < 360dp
    MEDIUM,   // 360..599dp
    EXPANDED; // >= 600dp

    companion object {
        fun fromWidth(widthDp: Dp): WindowBreakpoint = when {
            widthDp < 360.dp -> COMPACT
            widthDp < 600.dp -> MEDIUM
            else -> EXPANDED
        }
    }
}

/**
 * Mandatory single-source design tokens:
 * - Spacing: ONLY {4, 8, 12, 16, 24, 32} dp
 * - Radius: 12.dp default, 24.dp bottom-sheet top corners
 * - Type Scale: ONLY {13, 14, 20, 28} sp
 */
object CloudPadTokens {
    // Spacing scale
    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space12 = 12.dp
    val Space16 = 16.dp
    val Space24 = 24.dp
    val Space32 = 32.dp

    // Corner radii
    val RadiusDefault = 12.dp
    val RadiusSheetTop = 24.dp

    // Touch targets
    val MinTapTarget = 44.dp

    // Surface & Ink Palette (Dark Mode High Contrast >= 4.5:1 WCAG AA)
    val BgObsidian = Color(0xFF0B0D12)
    val SurfaceCard = Color(0xFF141821)
    val SurfaceElevated = Color(0xFF1C2230)
    val SurfaceWell = Color(0xFF0E1118)
    val BorderSubtle = Color(0xFF2B3447)
    val BorderStrong = Color(0xFF3E4B66)

    val TextPrimary = Color(0xFFF4F6FA)
    val TextSecondary = Color(0xFFB8C2D4)
    val TextDisabled = Color(0xFF778399)

    // Xbox Series Hardware Palette
    val XboxGreen = Color(0xFF22C55E)
    val XboxGreenDark = Color(0xFF15803D)
    val XboxOnGreen = Color(0xFF041C0D)
    val XboxFaceY = Color(0xFFFACC15)
    val XboxFaceX = Color(0xFF38BDF8)
    val XboxFaceB = Color(0xFFF87171)
    val XboxFaceA = Color(0xFF4ADE80)
    val XboxShell = Color(0xFF171B24)
    val XboxShellRim = Color(0xFF2C3445)

    // DualSense PS5 Hardware Palette
    val DualSenseBlue = Color(0xFF60A5FA)
    val DualSenseBlueDeep = Color(0xFF1D4ED8)
    val DualSenseOnBlue = Color(0xFFFFFFFF)
    val DualSenseShell = Color(0xFFE6EAF2)
    val DualSenseShellLower = Color(0xFF161A23)
    val DualSenseTriangle = Color(0xFF34D399)
    val DualSenseSquare = Color(0xFFF472B6)
    val DualSenseCircle = Color(0xFFFB7185)
    val DualSenseCross = Color(0xFF60A5FA)

    // Switch Pro & Classic Arcade Palette
    val SwitchNeonBlue = Color(0xFF38BDF8)
    val SwitchNeonRed = Color(0xFFFB7185)
    val SwitchRedDeep = Color(0xFFBE123C)
    val ArcadeAmber = Color(0xFFF59E0B)
    val ArcadeAmberDeep = Color(0xFFB45309)

    fun accentFor(skin: ControllerSkin): Color = when (skin) {
        ControllerSkin.XBOX -> XboxGreen
        ControllerSkin.DUALSENSE -> DualSenseBlue
        ControllerSkin.SWITCH_PRO -> SwitchNeonRed
        ControllerSkin.ARCADE -> ArcadeAmber
    }

    fun onAccentFor(skin: ControllerSkin): Color = when (skin) {
        ControllerSkin.XBOX -> XboxOnGreen
        ControllerSkin.DUALSENSE -> BgObsidian
        ControllerSkin.SWITCH_PRO -> BgObsidian
        ControllerSkin.ARCADE -> BgObsidian
    }

    fun chipFillFor(skin: ControllerSkin): Color = when (skin) {
        ControllerSkin.XBOX -> XboxGreenDark
        ControllerSkin.DUALSENSE -> DualSenseBlueDeep
        ControllerSkin.SWITCH_PRO -> SwitchRedDeep
        ControllerSkin.ARCADE -> ArcadeAmberDeep
    }

    // Semantic Status Colors
    val SuccessBg = Color(0xFF0D2818)
    val SuccessBorder = Color(0xFF22C55E)
    val SuccessText = Color(0xFF86EFAC)

    val WarningBg = Color(0xFF291D0B)
    val WarningBorder = Color(0xFFF59E0B)
    val WarningText = Color(0xFFFDE68A)

    val ErrorBg = Color(0xFF2B1115)
    val ErrorBorder = Color(0xFFEF4444)
    val ErrorText = Color(0xFFFCA5A5)
    val ErrorActionBg = Color(0xFFDC2626)

    // Fixed Type Scale: ONLY {13, 14, 20, 28} sp
    val TypeDisplay = TextStyle(
        fontSize = 28.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 34.sp,
        color = TextPrimary
    )
    val TypeTitle = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 26.sp,
        color = TextPrimary
    )
    val TypeBody = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp,
        color = TextSecondary
    )
    val TypeBodyStrong = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 20.sp,
        color = TextPrimary
    )
    val TypeLabel = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = 18.sp,
        color = TextPrimary
    )
}
