package com.cloudpad.controller.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cloudpad.controller.model.ControllerSkin
import com.cloudpad.controller.model.DpadDirection
import com.cloudpad.controller.model.GamepadButton
import com.cloudpad.controller.model.StickPosition
import com.cloudpad.controller.ui.theme.CloudPadTokens
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private val KNURL_COS = FloatArray(24) { i -> cos((i * 15.0) * (PI / 180.0)).toFloat() }
private val KNURL_SIN = FloatArray(24) { i -> sin((i * 15.0) * (PI / 180.0)).toFloat() }

@Composable
fun AnalogThumbstick(
    stickPosition: StickPosition,
    skin: ControllerSkin,
    enabled: Boolean,
    hapticsEnabled: Boolean,
    label: String,
    size: Dp = 136.dp,
    onMove: (Float, Float) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val currentOnMove by rememberUpdatedState(onMove)
    val currentOnRelease by rememberUpdatedState(onRelease)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    var isPressed by remember { mutableStateOf(false) }

    val accent = CloudPadTokens.accentFor(skin)
    val textMeasurer = rememberTextMeasurer()
    val knurlPoints = remember { ArrayList<Offset>(48) }

    Box(
        modifier = modifier
            .size(size)
            .defaultMinSize(minWidth = CloudPadTokens.MinTapTarget, minHeight = CloudPadTokens.MinTapTarget)
            .semantics { contentDescription = "$label Thumbstick" }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isPressed = true
                    if (currentHaptics) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    val centerX = this.size.width / 2f
                    val centerY = this.size.height / 2f
                    val minDim = minOf(this.size.width, this.size.height).toFloat()
                    val maxTravel = (minDim / 2f) * 0.56f

                    fun dispatchPosition(pos: Offset) {
                        val dx = pos.x - centerX
                        val dy = pos.y - centerY
                        val dist = hypot(dx, dy)
                        val clampedDist = dist.coerceAtMost(maxTravel)
                        val nx = if (dist > 0.001f && maxTravel > 0f) (dx / dist) * (clampedDist / maxTravel) else 0f
                        val ny = if (dist > 0.001f && maxTravel > 0f) (dy / dist) * (clampedDist / maxTravel) else 0f
                        currentOnMove(nx.coerceIn(-1f, 1f), ny.coerceIn(-1f, 1f))
                    }

                    try {
                        dispatchPosition(down.position)
                        val pointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            dispatchPosition(change.position)
                        }
                    } finally {
                        isPressed = false
                        currentOnRelease()
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerRadius = this.size.minDimension / 2f - 4.dp.toPx()
            val capRadius = outerRadius * 0.54f
            val travelRadius = outerRadius - capRadius * 0.72f

            // Outer recessed well socket
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF06080B), Color(0xFF10141D), Color(0xFF1A202D)),
                    center = center,
                    radius = outerRadius
                ),
                radius = outerRadius,
                center = center
            )

            // Gate rim + active directional ring
            val rimColor = when {
                !enabled -> CloudPadTokens.BorderSubtle.copy(alpha = 0.45f)
                isPressed -> accent.copy(alpha = 0.85f)
                skin == ControllerSkin.DUALSENSE -> Color(0xFF475569)
                else -> Color(0xFF2F384A)
            }
            drawCircle(
                color = rimColor,
                radius = outerRadius,
                center = center,
                style = Stroke(width = if (isPressed && enabled) 2.5.dp.toPx() else 1.5.dp.toPx())
            )

            // Subtle cardinal gate ticks
            val tickInner = outerRadius * 0.84f
            val tickOuter = outerRadius * 0.96f
            val tickColor = CloudPadTokens.BorderStrong.copy(alpha = if (enabled) 0.5f else 0.2f)
            for (angleDeg in listOf(0f, 90f, 180f, 270f)) {
                val rad = angleDeg * (PI / 180.0)
                drawLine(
                    color = tickColor,
                    start = Offset(
                        center.x + (cos(rad) * tickInner).toFloat(),
                        center.y + (sin(rad) * tickInner).toFloat()
                    ),
                    end = Offset(
                        center.x + (cos(rad) * tickOuter).toFloat(),
                        center.y + (sin(rad) * tickOuter).toFloat()
                    ),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Cap offset
            val capCenter = Offset(
                x = center.x + stickPosition.x * travelRadius,
                y = center.y + stickPosition.y * travelRadius
            )

            // Thumbstick shaft shadow
            drawLine(
                color = Color(0xFF050609),
                start = center,
                end = capCenter,
                strokeWidth = capRadius * 0.55f,
                cap = StrokeCap.Round
            )

            // Outer rubber thumbstick skirt
            val skirtBrush = if (enabled) {
                Brush.radialGradient(
                    colors = listOf(Color(0xFF2D3546), Color(0xFF171C26), Color(0xFF0D1017)),
                    center = capCenter - Offset(capRadius * 0.18f, capRadius * 0.18f),
                    radius = capRadius * 1.15f
                )
            } else {
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1E232E), Color(0xFF141820)),
                    center = capCenter,
                    radius = capRadius
                )
            }
            drawCircle(brush = skirtBrush, radius = capRadius, center = capCenter)

            // Concave inner thumb dish
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF12161F), Color(0xFF222938)),
                    center = capCenter + Offset(capRadius * 0.12f, capRadius * 0.12f),
                    radius = capRadius * 0.72f
                ),
                radius = capRadius * 0.72f,
                center = capCenter
            )

            // Micro-textured outer ring
            drawCircle(
                color = if (isPressed && enabled) accent.copy(alpha = 0.9f) else Color(0xFF3B465C),
                radius = capRadius * 0.84f,
                center = capCenter,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Batched knurled grip ticks around Xbox thumbstick collar
            if (skin == ControllerSkin.XBOX) {
                val innerR = capRadius * 0.77f
                val outerR = capRadius * 0.94f
                knurlPoints.clear()
                for (i in 0 until 24) {
                    val c = KNURL_COS[i]
                    val s = KNURL_SIN[i]
                    knurlPoints.add(Offset(capCenter.x + c * innerR, capCenter.y + s * innerR))
                    knurlPoints.add(Offset(capCenter.x + c * outerR, capCenter.y + s * outerR))
                }
                drawPoints(
                    points = knurlPoints,
                    pointMode = PointMode.Lines,
                    color = Color(0xFF475569).copy(alpha = if (enabled) 0.55f else 0.25f),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Crisp L/R label in center dish
            val measured = textMeasurer.measure(
                text = label,
                style = CloudPadTokens.TypeLabel.copy(
                    color = if (enabled) CloudPadTokens.TextSecondary else CloudPadTokens.TextDisabled
                )
            )
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = capCenter.x - measured.size.width / 2f,
                    y = capCenter.y - measured.size.height / 2f
                )
            )
        }
    }
}

@Composable
fun ControllerDPad(
    direction: DpadDirection,
    skin: ControllerSkin,
    enabled: Boolean,
    hapticsEnabled: Boolean,
    size: Dp = 124.dp,
    onDirectionChange: (DpadDirection) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val currentOnDirection by rememberUpdatedState(onDirectionChange)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    var lastTrackedDir by remember { mutableStateOf(DpadDirection.NONE) }

    val accent = CloudPadTokens.accentFor(skin)

    Box(
        modifier = modifier
            .size(size)
            .defaultMinSize(minWidth = CloudPadTokens.MinTapTarget, minHeight = CloudPadTokens.MinTapTarget)
            .semantics { contentDescription = "D-Pad" }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val centerX = this.size.width / 2f
                    val centerY = this.size.height / 2f
                    val minDim = minOf(this.size.width, this.size.height).toFloat()
                    val deadCenter = minDim * 0.09f

                    fun resolveDirection(pos: Offset): DpadDirection {
                        val dx = pos.x - centerX
                        val dy = pos.y - centerY
                        if (hypot(dx, dy) < deadCenter) return DpadDirection.NONE
                        // Angle in degrees where 0 is North (Up), clockwise 0..360
                        val deg = ((atan2(dx.toDouble(), -dy.toDouble()) * 180.0 / PI) + 360.0) % 360.0
                        return when {
                            deg >= 337.5 || deg < 22.5 -> DpadDirection.N
                            deg < 67.5 -> DpadDirection.NE
                            deg < 112.5 -> DpadDirection.E
                            deg < 157.5 -> DpadDirection.SE
                            deg < 202.5 -> DpadDirection.S
                            deg < 247.5 -> DpadDirection.SW
                            deg < 292.5 -> DpadDirection.W
                            else -> DpadDirection.NW
                        }
                    }

                    fun updateDir(pos: Offset) {
                        val next = resolveDirection(pos)
                        if (next != lastTrackedDir) {
                            lastTrackedDir = next
                            currentOnDirection(next)
                            if (currentHaptics && next != DpadDirection.NONE) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }

                    try {
                        updateDir(down.position)
                        val pointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            updateDir(change.position)
                        }
                    } finally {
                        lastTrackedDir = DpadDirection.NONE
                        currentOnDirection(DpadDirection.NONE)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = this.size.minDimension / 2f - 4.dp.toPx()

            when (skin) {
                ControllerSkin.XBOX -> drawXboxFacetedDpad(center, radius, direction, enabled, accent)
                ControllerSkin.DUALSENSE -> drawDualSenseSegmentedDpad(center, radius, direction, enabled, accent)
                ControllerSkin.SWITCH_PRO, ControllerSkin.ARCADE -> drawClassicCrossDpad(center, radius, direction, enabled, accent)
            }
        }
    }
}

private fun DrawScope.drawClassicCrossDpad(
    center: Offset,
    radius: Float,
    direction: DpadDirection,
    enabled: Boolean,
    accent: Color
) {
    // Recessed circular bezel
    drawCircle(
        color = Color(0xFF0A0D13),
        radius = radius,
        center = center
    )
    drawCircle(
        color = if (enabled) Color(0xFF394459) else CloudPadTokens.BorderSubtle.copy(alpha = 0.4f),
        radius = radius,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )

    val armHalfW = radius * 0.27f
    val armReach = radius * 0.86f
    val crossPath = Path().apply {
        moveTo(center.x - armHalfW, center.y - armReach)
        lineTo(center.x + armHalfW, center.y - armReach)
        lineTo(center.x + armHalfW, center.y - armHalfW)
        lineTo(center.x + armReach, center.y - armHalfW)
        lineTo(center.x + armReach, center.y + armHalfW)
        lineTo(center.x + armHalfW, center.y + armHalfW)
        lineTo(center.x + armHalfW, center.y + armReach)
        lineTo(center.x - armHalfW, center.y + armReach)
        lineTo(center.x - armHalfW, center.y + armHalfW)
        lineTo(center.x - armReach, center.y + armHalfW)
        lineTo(center.x - armReach, center.y - armHalfW)
        lineTo(center.x - armHalfW, center.y - armHalfW)
        close()
    }

    drawPath(
        path = crossPath,
        brush = Brush.verticalGradient(
            colors = if (enabled) {
                listOf(Color(0xFF2B3446), Color(0xFF171C27))
            } else {
                listOf(Color(0xFF1A1E28), Color(0xFF13161F))
            }
        )
    )
    drawPath(
        path = crossPath,
        color = if (direction != DpadDirection.NONE && enabled) accent else Color(0xFF475569),
        style = Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Round)
    )

    fun drawArmTip(active: Boolean, tipOffset: Offset) {
        if (!active || !enabled) return
        drawCircle(
            color = accent.copy(alpha = 0.75f),
            radius = armHalfW * 0.52f,
            center = tipOffset
        )
    }
    drawArmTip(direction.hasUp, Offset(center.x, center.y - armReach * 0.68f))
    drawArmTip(direction.hasDown, Offset(center.x, center.y + armReach * 0.68f))
    drawArmTip(direction.hasLeft, Offset(center.x - armReach * 0.68f, center.y))
    drawArmTip(direction.hasRight, Offset(center.x + armReach * 0.68f, center.y))

    // Center recessed concave pivot
    drawCircle(
        color = Color(0xFF12161F),
        radius = armHalfW * 0.58f,
        center = center
    )
}

private fun DrawScope.drawXboxFacetedDpad(
    center: Offset,
    radius: Float,
    direction: DpadDirection,
    enabled: Boolean,
    accent: Color
) {
    // Deep circular dish well
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF07090D), Color(0xFF11151E)),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
    drawCircle(
        color = if (enabled) Color(0xFF2D3546) else CloudPadTokens.BorderSubtle.copy(alpha = 0.4f),
        radius = radius,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )

    // Faceted 8-way inner octagonal saucer
    val saucerR = radius * 0.88f
    val octPath = Path()
    for (i in 0 until 8) {
        val angle = (i * 45.0 - 22.5) * (PI / 180.0)
        val p = Offset(
            center.x + (cos(angle) * saucerR).toFloat(),
            center.y + (sin(angle) * saucerR).toFloat()
        )
        if (i == 0) octPath.moveTo(p.x, p.y) else octPath.lineTo(p.x, p.y)
    }
    octPath.close()

    drawPath(
        path = octPath,
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF232A38), Color(0xFF141822)),
            center = center - Offset(saucerR * 0.2f, saucerR * 0.2f),
            radius = saucerR * 1.2f
        )
    )
    drawPath(
        path = octPath,
        color = if (direction != DpadDirection.NONE && enabled) accent.copy(alpha = 0.65f) else Color(0xFF39445A),
        style = Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Round)
    )

    // Raised cardinal cross arms on top of faceted dish
    val armW = saucerR * 0.34f
    val armLen = saucerR * 0.86f
    val crossColor = if (enabled) Color(0xFF2B3344) else Color(0xFF1A1F29)

    // Vertical & horizontal bars
    drawRoundRect(
        color = crossColor,
        topLeft = Offset(center.x - armW / 2f, center.y - armLen),
        size = Size(armW, armLen * 2f),
        cornerRadius = CornerRadius(4.dp.toPx())
    )
    drawRoundRect(
        color = crossColor,
        topLeft = Offset(center.x - armLen, center.y - armW / 2f),
        size = Size(armLen * 2f, armW),
        cornerRadius = CornerRadius(4.dp.toPx())
    )

    // Highlight active directions cleanly
    fun drawDirGlow(active: Boolean, p: Offset) {
        if (!active || !enabled) return
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.7f), Color.Transparent),
                center = p,
                radius = radius * 0.38f
            ),
            radius = radius * 0.38f,
            center = p
        )
    }
    drawDirGlow(direction.hasUp, Offset(center.x, center.y - armLen * 0.65f))
    drawDirGlow(direction.hasDown, Offset(center.x, center.y + armLen * 0.65f))
    drawDirGlow(direction.hasLeft, Offset(center.x - armLen * 0.65f, center.y))
    drawDirGlow(direction.hasRight, Offset(center.x + armLen * 0.65f, center.y))

    // Center pivot dimple
    drawCircle(
        color = Color(0xFF141822),
        radius = armW * 0.36f,
        center = center
    )
}

private fun DrawScope.drawDualSenseSegmentedDpad(
    center: Offset,
    radius: Float,
    direction: DpadDirection,
    enabled: Boolean,
    accent: Color
) {
    // Dark recessed circular housing
    drawCircle(
        color = Color(0xFF0C0F16),
        radius = radius,
        center = center
    )
    drawCircle(
        color = if (enabled) Color(0xFF394459) else CloudPadTokens.BorderSubtle.copy(alpha = 0.4f),
        radius = radius,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )

    val outer = radius * 0.86f
    val inner = radius * 0.22f
    val halfW = radius * 0.24f

    fun drawWedge(active: Boolean, path: Path, arrowTip: Offset, arrowBaseA: Offset, arrowBaseB: Offset) {
        val fill = when {
            !enabled -> Color(0xFF191E2A)
            active -> Color(0xFF26334D)
            else -> Color(0xFF1C2230)
        }
        val stroke = when {
            !enabled -> CloudPadTokens.BorderSubtle.copy(alpha = 0.4f)
            active -> accent
            else -> Color(0xFF475569)
        }
        drawPath(path = path, color = fill)
        drawPath(path = path, color = stroke, style = Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Round))
        val arrowPath = Path().apply {
            moveTo(arrowTip.x, arrowTip.y)
            lineTo(arrowBaseA.x, arrowBaseA.y)
            lineTo(arrowBaseB.x, arrowBaseB.y)
            close()
        }
        drawPath(
            path = arrowPath,
            color = if (active && enabled) accent else CloudPadTokens.TextSecondary.copy(alpha = if (enabled) 0.7f else 0.3f)
        )
    }

    // UP wedge
    val upPath = Path().apply {
        moveTo(center.x - halfW, center.y - outer)
        lineTo(center.x + halfW, center.y - outer)
        lineTo(center.x + halfW, center.y - inner * 1.45f)
        lineTo(center.x, center.y - inner)
        lineTo(center.x - halfW, center.y - inner * 1.45f)
        close()
    }
    drawWedge(
        active = direction.hasUp,
        path = upPath,
        arrowTip = Offset(center.x, center.y - outer * 0.74f),
        arrowBaseA = Offset(center.x - halfW * 0.4f, center.y - outer * 0.56f),
        arrowBaseB = Offset(center.x + halfW * 0.4f, center.y - outer * 0.56f)
    )

    // DOWN wedge
    val downPath = Path().apply {
        moveTo(center.x - halfW, center.y + outer)
        lineTo(center.x + halfW, center.y + outer)
        lineTo(center.x + halfW, center.y + inner * 1.45f)
        lineTo(center.x, center.y + inner)
        lineTo(center.x - halfW, center.y + inner * 1.45f)
        close()
    }
    drawWedge(
        active = direction.hasDown,
        path = downPath,
        arrowTip = Offset(center.x, center.y + outer * 0.74f),
        arrowBaseA = Offset(center.x - halfW * 0.4f, center.y + outer * 0.56f),
        arrowBaseB = Offset(center.x + halfW * 0.4f, center.y + outer * 0.56f)
    )

    // LEFT wedge
    val leftPath = Path().apply {
        moveTo(center.x - outer, center.y - halfW)
        lineTo(center.x - outer, center.y + halfW)
        lineTo(center.x - inner * 1.45f, center.y + halfW)
        lineTo(center.x - inner, center.y)
        lineTo(center.x - inner * 1.45f, center.y - halfW)
        close()
    }
    drawWedge(
        active = direction.hasLeft,
        path = leftPath,
        arrowTip = Offset(center.x - outer * 0.74f, center.y),
        arrowBaseA = Offset(center.x - outer * 0.56f, center.y - halfW * 0.4f),
        arrowBaseB = Offset(center.x - outer * 0.56f, center.y + halfW * 0.4f)
    )

    // RIGHT wedge
    val rightPath = Path().apply {
        moveTo(center.x + outer, center.y - halfW)
        lineTo(center.x + outer, center.y + halfW)
        lineTo(center.x + inner * 1.45f, center.y + halfW)
        lineTo(center.x + inner, center.y)
        lineTo(center.x + inner * 1.45f, center.y - halfW)
        close()
    }
    drawWedge(
        active = direction.hasRight,
        path = rightPath,
        arrowTip = Offset(center.x + outer * 0.74f, center.y),
        arrowBaseA = Offset(center.x + outer * 0.56f, center.y - halfW * 0.4f),
        arrowBaseB = Offset(center.x + outer * 0.56f, center.y + halfW * 0.4f)
    )
}

/**
 * Multi-touch diamond cluster for ABXY (Xbox) or Triangle/Square/Circle/Cross (DualSense).
 * Tracks every pointer ID independently so simultaneous chords and thumb rolls work smoothly.
 */
@Composable
fun FaceButtonCluster(
    pressedButtons: Set<GamepadButton>,
    skin: ControllerSkin,
    enabled: Boolean,
    hapticsEnabled: Boolean,
    clusterSize: Dp = 152.dp,
    onButtonStateChange: (GamepadButton, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val currentOnButtonChange by rememberUpdatedState(onButtonStateChange)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val textMeasurer = rememberTextMeasurer()

    val semanticClusterDesc = when (skin) {
        ControllerSkin.XBOX -> "ABXY Buttons"
        ControllerSkin.DUALSENSE -> "PlayStation Face Buttons"
        ControllerSkin.SWITCH_PRO -> "Switch XYAB Buttons"
        ControllerSkin.ARCADE -> "Arcade 6-Button Deck"
    }

    Box(
        modifier = modifier
            .width(if (skin == ControllerSkin.ARCADE) clusterSize * 1.32f else clusterSize)
            .height(clusterSize)
            .defaultMinSize(minWidth = CloudPadTokens.MinTapTarget, minHeight = CloudPadTokens.MinTapTarget)
            .semantics { contentDescription = semanticClusterDesc }
            .pointerInput(enabled, skin) {
                if (!enabled) return@pointerInput
                val activePointers = mutableMapOf<PointerId, GamepadButton?>()
                val clusterButtons = if (skin == ControllerSkin.ARCADE) {
                    setOf(
                        GamepadButton.X,
                        GamepadButton.Y,
                        GamepadButton.LB,
                        GamepadButton.A,
                        GamepadButton.B,
                        GamepadButton.RB
                    )
                } else {
                    setOf(
                        GamepadButton.Y,
                        GamepadButton.X,
                        GamepadButton.B,
                        GamepadButton.A
                    )
                }

                fun resolveHitButton(pos: Offset): GamepadButton? {
                    val w = this.size.width.toFloat()
                    val h = this.size.height.toFloat()
                    val cx = w / 2f
                    val cy = h / 2f
                    val minDim = minOf(this.size.width, this.size.height).toFloat()

                    val (targets, hitRadius) = if (skin == ControllerSkin.ARCADE) {
                        val colStep = w * 0.30f
                        val rowStep = h * 0.25f
                        listOf(
                            GamepadButton.X to Offset(cx - colStep, cy - rowStep * 0.85f),
                            GamepadButton.Y to Offset(cx, cy - rowStep * 1.1f),
                            GamepadButton.LB to Offset(cx + colStep, cy - rowStep * 0.85f),
                            GamepadButton.A to Offset(cx - colStep, cy + rowStep * 0.95f),
                            GamepadButton.B to Offset(cx, cy + rowStep * 0.7f),
                            GamepadButton.RB to Offset(cx + colStep, cy + rowStep * 0.95f)
                        ) to (minDim * 0.26f)
                    } else {
                        val offset = (minDim / 2f) * 0.56f
                        listOf(
                            GamepadButton.Y to Offset(cx, cy - offset),
                            GamepadButton.X to Offset(cx - offset, cy),
                            GamepadButton.B to Offset(cx + offset, cy),
                            GamepadButton.A to Offset(cx, cy + offset)
                        ) to ((minDim / 2f) * 0.44f)
                    }

                    var best: GamepadButton? = null
                    var bestDist = Float.MAX_VALUE
                    for ((btn, center) in targets) {
                        val d = hypot(pos.x - center.x, pos.y - center.y)
                        if (d <= hitRadius && d < bestDist) {
                            best = btn
                            bestDist = d
                        }
                    }
                    return best
                }

                fun syncActiveButtons(prevButtons: Set<GamepadButton>): Set<GamepadButton> {
                    val nextButtons = activePointers.values.filterNotNull().toSet()
                    for (btn in clusterButtons) {
                        val was = btn in prevButtons
                        val now = btn in nextButtons
                        if (was != now) {
                            currentOnButtonChange(btn, now)
                            if (now && currentHaptics) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    }
                    return nextButtons
                }

                awaitEachGesture {
                    var currentClusterSet = emptySet<GamepadButton>()
                    try {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        firstDown.consume()
                        activePointers[firstDown.id] = resolveHitButton(firstDown.position)
                        currentClusterSet = syncActiveButtons(currentClusterSet)

                        while (activePointers.isNotEmpty()) {
                            val event = awaitPointerEvent()
                            for (change in event.changes) {
                                if (change.pressed) {
                                    activePointers[change.id] = resolveHitButton(change.position)
                                    change.consume()
                                } else {
                                    activePointers.remove(change.id)
                                    change.consume()
                                }
                            }
                            currentClusterSet = syncActiveButtons(currentClusterSet)
                        }
                    } finally {
                        activePointers.clear()
                        for (btn in currentClusterSet) {
                            currentOnButtonChange(btn, false)
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f

            val (specs, buttonRadius) = if (skin == ControllerSkin.ARCADE) {
                val colStep = w * 0.30f
                val rowStep = h * 0.25f
                val r = (this.size.minDimension / 2f) * 0.30f
                listOf(
                    Triple(GamepadButton.X, Offset(cx - colStep, cy - rowStep * 0.85f), CloudPadTokens.XboxFaceX),
                    Triple(GamepadButton.Y, Offset(cx, cy - rowStep * 1.1f), CloudPadTokens.XboxFaceY),
                    Triple(GamepadButton.LB, Offset(cx + colStep, cy - rowStep * 0.85f), CloudPadTokens.ArcadeAmber),
                    Triple(GamepadButton.A, Offset(cx - colStep, cy + rowStep * 0.95f), CloudPadTokens.XboxFaceA),
                    Triple(GamepadButton.B, Offset(cx, cy + rowStep * 0.7f), CloudPadTokens.XboxFaceB),
                    Triple(GamepadButton.RB, Offset(cx + colStep, cy + rowStep * 0.95f), CloudPadTokens.ArcadeAmber)
                ) to r
            } else {
                val diamondOffset = (this.size.minDimension / 2f) * 0.56f
                val r = (this.size.minDimension / 2f) * 0.34f
                val items = when (skin) {
                    ControllerSkin.XBOX -> listOf(
                        Triple(GamepadButton.Y, Offset(cx, cy - diamondOffset), CloudPadTokens.XboxFaceY),
                        Triple(GamepadButton.X, Offset(cx - diamondOffset, cy), CloudPadTokens.XboxFaceX),
                        Triple(GamepadButton.B, Offset(cx + diamondOffset, cy), CloudPadTokens.XboxFaceB),
                        Triple(GamepadButton.A, Offset(cx, cy + diamondOffset), CloudPadTokens.XboxFaceA)
                    )
                    ControllerSkin.SWITCH_PRO -> listOf(
                        Triple(GamepadButton.Y, Offset(cx, cy - diamondOffset), CloudPadTokens.SwitchNeonBlue),
                        Triple(GamepadButton.X, Offset(cx - diamondOffset, cy), CloudPadTokens.XboxFaceY),
                        Triple(GamepadButton.B, Offset(cx + diamondOffset, cy), CloudPadTokens.SwitchNeonRed),
                        Triple(GamepadButton.A, Offset(cx, cy + diamondOffset), CloudPadTokens.XboxFaceA)
                    )
                    else -> listOf(
                        Triple(GamepadButton.Y, Offset(cx, cy - diamondOffset), CloudPadTokens.DualSenseTriangle),
                        Triple(GamepadButton.X, Offset(cx - diamondOffset, cy), CloudPadTokens.DualSenseSquare),
                        Triple(GamepadButton.B, Offset(cx + diamondOffset, cy), CloudPadTokens.DualSenseCircle),
                        Triple(GamepadButton.A, Offset(cx, cy + diamondOffset), CloudPadTokens.DualSenseCross)
                    )
                }
                items to r
            }

            for ((btn, center, glyphColor) in specs) {
                val isPressed = enabled && btn in pressedButtons
                val effectiveRadius = if (isPressed) buttonRadius * 0.91f else buttonRadius

                // Outer recessed well bezel highlight
                drawCircle(
                    color = Color.White.copy(alpha = if (enabled) 0.06f else 0.02f),
                    radius = buttonRadius + 3.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Recessed bezel ring
                drawCircle(
                    color = Color(0xFF07090D),
                    radius = buttonRadius + 2.5.dp.toPx(),
                    center = center
                )

                // Glossy domed cap
                val capBrush = if (enabled) {
                    Brush.radialGradient(
                        colors = if (isPressed) {
                            listOf(Color(0xFF283244), Color(0xFF141822))
                        } else {
                            listOf(Color(0xFF252D3D), Color(0xFF12161F), Color(0xFF0A0D12))
                        },
                        center = center - Offset(effectiveRadius * 0.25f, effectiveRadius * 0.25f),
                        radius = effectiveRadius * 1.25f
                    )
                } else {
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF1A1E27), Color(0xFF12151C)),
                        center = center,
                        radius = effectiveRadius
                    )
                }
                drawCircle(brush = capBrush, radius = effectiveRadius, center = center)

                // Outer rim ring
                drawCircle(
                    color = when {
                        !enabled -> CloudPadTokens.BorderSubtle.copy(alpha = 0.4f)
                        isPressed -> glyphColor
                        else -> Color(0xFF3E495F)
                    },
                    radius = effectiveRadius,
                    center = center,
                    style = Stroke(width = if (isPressed) 2.5.dp.toPx() else 1.5.dp.toPx())
                )

                // Subtle top-left acrylic gloss crescent
                if (enabled && !isPressed) {
                    drawArc(
                        color = Color.White.copy(alpha = 0.16f),
                        startAngle = 205f,
                        sweepAngle = 95f,
                        useCenter = false,
                        topLeft = Offset(
                            center.x - effectiveRadius * 0.72f,
                            center.y - effectiveRadius * 0.72f
                        ),
                        size = Size(effectiveRadius * 1.44f, effectiveRadius * 1.44f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                val tint = if (enabled) glyphColor else glyphColor.copy(alpha = 0.35f)
                if (skin == ControllerSkin.DUALSENSE) {
                    drawPlayStationSymbol(btn, center, effectiveRadius * 0.44f, tint)
                } else {
                    val letter = when (skin) {
                        ControllerSkin.SWITCH_PRO -> when (btn) {
                            GamepadButton.Y -> "X"
                            GamepadButton.X -> "Y"
                            GamepadButton.B -> "A"
                            GamepadButton.A -> "B"
                            else -> ""
                        }
                        ControllerSkin.ARCADE -> when (btn) {
                            GamepadButton.Y -> "Y"
                            GamepadButton.X -> "X"
                            GamepadButton.B -> "B"
                            GamepadButton.A -> "A"
                            GamepadButton.LB -> "L1"
                            GamepadButton.RB -> "R1"
                            else -> ""
                        }
                        else -> when (btn) {
                            GamepadButton.Y -> "Y"
                            GamepadButton.X -> "X"
                            GamepadButton.B -> "B"
                            GamepadButton.A -> "A"
                            else -> ""
                        }
                    }
                    val layout = textMeasurer.measure(
                        text = letter,
                        style = (if (letter.length > 1) CloudPadTokens.TypeLabel else CloudPadTokens.TypeTitle).copy(
                            fontWeight = FontWeight.Bold,
                            color = tint
                        )
                    )
                    drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(
                            center.x - layout.size.width / 2f,
                            center.y - layout.size.height / 2f
                        )
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawPlayStationSymbol(
    button: GamepadButton,
    center: Offset,
    symbolRadius: Float,
    color: Color
) {
    val stroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (button) {
        GamepadButton.Y -> {
            // Triangle
            val p = Path().apply {
                moveTo(center.x, center.y - symbolRadius * 0.95f)
                lineTo(center.x + symbolRadius * 0.9f, center.y + symbolRadius * 0.72f)
                lineTo(center.x - symbolRadius * 0.9f, center.y + symbolRadius * 0.72f)
                close()
            }
            drawPath(path = p, color = color, style = stroke)
        }
        GamepadButton.X -> {
            // Square
            val half = symbolRadius * 0.78f
            drawRoundRect(
                color = color,
                topLeft = Offset(center.x - half, center.y - half),
                size = Size(half * 2f, half * 2f),
                cornerRadius = CornerRadius(2.dp.toPx()),
                style = stroke
            )
        }
        GamepadButton.B -> {
            // Circle
            drawCircle(
                color = color,
                radius = symbolRadius * 0.85f,
                center = center,
                style = stroke
            )
        }
        GamepadButton.A -> {
            // Cross
            val d = symbolRadius * 0.76f
            drawLine(
                color = color,
                start = Offset(center.x - d, center.y - d),
                end = Offset(center.x + d, center.y + d),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(center.x + d, center.y - d),
                end = Offset(center.x - d, center.y + d),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        else -> Unit
    }
}

@Composable
fun AnalogTriggerButton(
    label: String,
    value: Float,
    skin: ControllerSkin,
    enabled: Boolean,
    analogEnabled: Boolean,
    hapticsEnabled: Boolean,
    isLeft: Boolean,
    buttonWidth: Dp = 96.dp,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val currentOnValue by rememberUpdatedState(onValueChange)
    val currentAnalog by rememberUpdatedState(analogEnabled)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val textMeasurer = rememberTextMeasurer()
    val accent = CloudPadTokens.accentFor(skin)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
            .height(52.dp)
            .width(buttonWidth)
            .semantics { contentDescription = "$label Trigger" }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    if (currentHaptics) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }

                    fun computePull(y: Float): Float {
                        if (!currentAnalog) return 1f
                        val h = this.size.height.toFloat().coerceAtLeast(1f)
                        val ratio = (y / h).coerceIn(0f, 1f)
                        // Lower 55% or quick center tap -> full pull 1.0; upper region allows smooth feathering
                        return if (ratio >= 0.45f) 1f else (0.35f + (ratio / 0.45f) * 0.65f).coerceIn(0f, 1f)
                    }

                    try {
                        currentOnValue(computePull(down.position.y))
                        val pointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            change.consume()
                            if (currentAnalog) {
                                val h = this.size.height.toFloat().coerceAtLeast(1f)
                                val dragPull = (change.position.y / h).coerceIn(0.15f, 1f)
                                currentOnValue(dragPull)
                            }
                        }
                    } finally {
                        currentOnValue(0f)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val pressDip = value * 3.dp.toPx()
            val topInset = pressDip
            val corner = 12.dp.toPx()

            val triggerPath = Path().apply {
                if (isLeft) {
                    moveTo(0f, topInset + corner)
                    quadraticTo(0f, topInset, corner, topInset)
                    lineTo(w - 4.dp.toPx(), topInset)
                    quadraticTo(w, topInset, w, topInset + corner * 0.6f)
                    lineTo(w, h - corner * 0.6f)
                    quadraticTo(w, h, w - corner * 0.6f, h)
                    lineTo(corner, h)
                    quadraticTo(0f, h, 0f, h - corner)
                    close()
                } else {
                    moveTo(4.dp.toPx(), topInset)
                    lineTo(w - corner, topInset)
                    quadraticTo(w, topInset, w, topInset + corner)
                    lineTo(w, h - corner)
                    quadraticTo(w, h, w - corner, h)
                    lineTo(corner * 0.6f, h)
                    quadraticTo(0f, h, 0f, h - corner * 0.6f)
                    lineTo(0f, topInset + corner * 0.6f)
                    quadraticTo(0f, topInset, 4.dp.toPx(), topInset)
                    close()
                }
            }

            drawPath(
                path = triggerPath,
                brush = Brush.verticalGradient(
                    colors = if (enabled) {
                        listOf(Color(0xFF283142), Color(0xFF151923))
                    } else {
                        listOf(Color(0xFF1A1E27), Color(0xFF12151C))
                    }
                )
            )

            // Live analog pull fill indicator
            if (enabled && value > 0.02f) {
                drawRoundRect(
                    color = accent.copy(alpha = 0.25f + value * 0.25f),
                    topLeft = Offset(3.dp.toPx(), topInset + 3.dp.toPx()),
                    size = Size((w - 6.dp.toPx()) * value, h - topInset - 6.dp.toPx()),
                    cornerRadius = CornerRadius(8.dp.toPx())
                )
            }

            drawPath(
                path = triggerPath,
                color = when {
                    !enabled -> CloudPadTokens.BorderSubtle.copy(alpha = 0.45f)
                    value > 0.05f -> accent
                    else -> Color(0xFF424E66)
                },
                style = Stroke(width = if (value > 0.05f && enabled) 2.dp.toPx() else 1.5.dp.toPx())
            )

            // Tactile grip grooves
            val grooveColor = Color(0xFF374155).copy(alpha = if (enabled) 0.7f else 0.25f)
            for (idx in 0..2) {
                val y = topInset + 8.dp.toPx() + idx * 4.dp.toPx()
                drawLine(
                    color = grooveColor,
                    start = Offset(w * 0.22f, y),
                    end = Offset(w * 0.78f, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val measured = textMeasurer.measure(
                text = label,
                style = CloudPadTokens.TypeBodyStrong.copy(
                    color = when {
                        !enabled -> CloudPadTokens.TextDisabled
                        value > 0.05f -> CloudPadTokens.TextPrimary
                        else -> CloudPadTokens.TextSecondary
                    }
                )
            )
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = w / 2f - measured.size.width / 2f,
                    y = h * 0.64f - measured.size.height / 2f
                )
            )
        }
    }
}

@Composable
fun ShoulderBumperButton(
    label: String,
    pressed: Boolean,
    skin: ControllerSkin,
    enabled: Boolean,
    hapticsEnabled: Boolean,
    buttonWidth: Dp = 96.dp,
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val currentOnPressed by rememberUpdatedState(onPressedChange)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val textMeasurer = rememberTextMeasurer()
    val accent = CloudPadTokens.accentFor(skin)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = CloudPadTokens.MinTapTarget)
            .height(44.dp)
            .width(buttonWidth)
            .semantics { contentDescription = "$label Bumper" }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    try {
                        currentOnPressed(true)
                        if (currentHaptics) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
            val dip = if (pressed && enabled) 2.dp.toPx() else 0f
            val h = this.size.height - dip
            val w = this.size.width
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = when {
                        !enabled -> listOf(Color(0xFF181C24), Color(0xFF12151C))
                        pressed -> listOf(accent.copy(alpha = 0.35f), Color(0xFF19202D))
                        else -> listOf(Color(0xFF2B3446), Color(0xFF171C27))
                    }
                ),
                topLeft = Offset(0f, dip),
                size = Size(w, h),
                cornerRadius = CornerRadius(12.dp.toPx())
            )
            drawRoundRect(
                color = when {
                    !enabled -> CloudPadTokens.BorderSubtle.copy(alpha = 0.4f)
                    pressed -> accent
                    else -> Color(0xFF47546E)
                },
                topLeft = Offset(0f, dip),
                size = Size(w, h),
                cornerRadius = CornerRadius(12.dp.toPx()),
                style = Stroke(width = if (pressed && enabled) 2.dp.toPx() else 1.5.dp.toPx())
            )

            val measured = textMeasurer.measure(
                text = label,
                style = CloudPadTokens.TypeLabel.copy(
                    color = when {
                        !enabled -> CloudPadTokens.TextDisabled
                        pressed -> CloudPadTokens.TextPrimary
                        else -> CloudPadTokens.TextSecondary
                    }
                )
            )
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    w / 2f - measured.size.width / 2f,
                    dip + h / 2f - measured.size.height / 2f
                )
            )
        }
    }
}

enum class UtilityIconKind {
    VIEW_OR_CREATE,
    GUIDE_HOME,
    MENU_OR_OPTIONS,
    SHARE_CAPTURE,
    L3_TEXT,
    R3_TEXT
}

@Composable
fun UtilityHardwareButton(
    iconKind: UtilityIconKind,
    pressed: Boolean,
    skin: ControllerSkin,
    isConnected: Boolean,
    enabled: Boolean,
    hapticsEnabled: Boolean,
    onPressedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val currentOnPressed by rememberUpdatedState(onPressedChange)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val textMeasurer = rememberTextMeasurer()
    val accent = CloudPadTokens.accentFor(skin)
    val isGuide = iconKind == UtilityIconKind.GUIDE_HOME

    val semanticLabel = when (iconKind) {
        UtilityIconKind.VIEW_OR_CREATE -> when (skin) {
            ControllerSkin.XBOX -> "View Button"
            ControllerSkin.DUALSENSE -> "Create Button"
            ControllerSkin.SWITCH_PRO -> "Minus Button"
            ControllerSkin.ARCADE -> "Select Button"
        }
        UtilityIconKind.GUIDE_HOME -> when (skin) {
            ControllerSkin.XBOX -> "Xbox Guide Button"
            ControllerSkin.DUALSENSE -> "PS Button"
            ControllerSkin.SWITCH_PRO, ControllerSkin.ARCADE -> "Home Button"
        }
        UtilityIconKind.MENU_OR_OPTIONS -> when (skin) {
            ControllerSkin.XBOX -> "Menu Button"
            ControllerSkin.DUALSENSE -> "Options Button"
            ControllerSkin.SWITCH_PRO -> "Plus Button"
            ControllerSkin.ARCADE -> "Start Button"
        }
        UtilityIconKind.SHARE_CAPTURE -> if (skin == ControllerSkin.SWITCH_PRO) "Capture Button" else "Share Button"
        UtilityIconKind.L3_TEXT -> "L3 Stick Click"
        UtilityIconKind.R3_TEXT -> "R3 Stick Click"
    }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = CloudPadTokens.MinTapTarget, minHeight = CloudPadTokens.MinTapTarget)
            .size(if (isGuide) 52.dp else 44.dp)
            .semantics { contentDescription = semanticLabel }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    try {
                        currentOnPressed(true)
                        if (currentHaptics) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = (this.size.minDimension / 2f - 3.dp.toPx()) * if (pressed && enabled) 0.92f else 1f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = when {
                        !enabled -> listOf(Color(0xFF1A1E26), Color(0xFF12151B))
                        isGuide && isConnected -> listOf(Color(0xFF283546), Color(0xFF131820))
                        pressed -> listOf(Color(0xFF2E384B), Color(0xFF161B25))
                        else -> listOf(Color(0xFF242B3A), Color(0xFF141821))
                    },
                    center = center - Offset(radius * 0.2f, radius * 0.2f),
                    radius = radius * 1.2f
                ),
                radius = radius,
                center = center
            )

            drawCircle(
                color = when {
                    !enabled -> CloudPadTokens.BorderSubtle.copy(alpha = 0.4f)
                    pressed -> accent
                    isGuide && isConnected -> accent.copy(alpha = 0.85f)
                    else -> Color(0xFF3E4A61)
                },
                radius = radius,
                center = center,
                style = Stroke(width = if (pressed || (isGuide && isConnected)) 2.dp.toPx() else 1.5.dp.toPx())
            )

            val fg = when {
                !enabled -> CloudPadTokens.TextDisabled
                isGuide && (isConnected || pressed) -> accent
                pressed -> CloudPadTokens.TextPrimary
                else -> CloudPadTokens.TextSecondary
            }

            when (iconKind) {
                UtilityIconKind.GUIDE_HOME -> {
                    val r = radius * 0.48f
                    when (skin) {
                        ControllerSkin.XBOX -> {
                            if (isConnected || pressed) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                                        center = center,
                                        radius = radius
                                    ),
                                    radius = radius,
                                    center = center
                                )
                            }
                            // Curved dual-arc Xbox sphere emblem
                            val armA = Path().apply {
                                moveTo(center.x - r * 0.78f, center.y - r * 0.72f)
                                quadraticTo(center.x, center.y - r * 0.08f, center.x + r * 0.78f, center.y + r * 0.78f)
                            }
                            val armB = Path().apply {
                                moveTo(center.x + r * 0.78f, center.y - r * 0.72f)
                                quadraticTo(center.x, center.y - r * 0.08f, center.x - r * 0.78f, center.y + r * 0.78f)
                            }
                            drawPath(armA, fg, style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round))
                            drawPath(armB, fg, style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round))
                        }
                        ControllerSkin.DUALSENSE -> {
                            val psPillar = Path().apply {
                                moveTo(center.x - r * 0.16f, center.y + r * 0.80f)
                                lineTo(center.x - r * 0.16f, center.y - r * 0.78f)
                                quadraticTo(center.x + r * 0.56f, center.y - r * 0.72f, center.x + r * 0.52f, center.y - r * 0.20f)
                                quadraticTo(center.x + r * 0.48f, center.y + r * 0.16f, center.x - r * 0.16f, center.y + r * 0.14f)
                            }
                            val psSweep = Path().apply {
                                moveTo(center.x - r * 0.85f, center.y + r * 0.42f)
                                quadraticTo(center.x - r * 0.18f, center.y + r * 0.15f, center.x + r * 0.76f, center.y + r * 0.46f)
                                quadraticTo(center.x + r * 0.24f, center.y + r * 0.86f, center.x - r * 0.85f, center.y + r * 0.42f)
                            }
                            drawPath(
                                path = psPillar,
                                color = fg,
                                style = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                            drawPath(
                                path = psSweep,
                                color = fg.copy(alpha = 0.9f),
                                style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        ControllerSkin.SWITCH_PRO, ControllerSkin.ARCADE -> {
                            // Crisp Home house emblem
                            val house = Path().apply {
                                moveTo(center.x, center.y - r * 0.85f)
                                lineTo(center.x + r * 0.85f, center.y - r * 0.05f)
                                lineTo(center.x + r * 0.55f, center.y - r * 0.05f)
                                lineTo(center.x + r * 0.55f, center.y + r * 0.72f)
                                lineTo(center.x - r * 0.55f, center.y + r * 0.72f)
                                lineTo(center.x - r * 0.55f, center.y - r * 0.05f)
                                lineTo(center.x - r * 0.85f, center.y - r * 0.05f)
                                close()
                            }
                            drawPath(
                                path = house,
                                color = fg,
                                style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }
                }
                UtilityIconKind.VIEW_OR_CREATE -> {
                    when (skin) {
                        ControllerSkin.XBOX, ControllerSkin.ARCADE -> {
                            val s = radius * 0.46f
                            drawRect(
                                color = fg,
                                topLeft = Offset(center.x - s, center.y - s),
                                size = Size(s * 1.25f, s * 1.25f),
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                            drawRect(
                                color = fg,
                                topLeft = Offset(center.x - s * 0.25f, center.y - s * 0.25f),
                                size = Size(s * 1.25f, s * 1.25f),
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                        }
                        ControllerSkin.DUALSENSE -> {
                            val r = radius * 0.46f
                            drawLine(fg, Offset(center.x, center.y + r), Offset(center.x, center.y - r), 1.8.dp.toPx(), StrokeCap.Round)
                            drawLine(fg, Offset(center.x - r * 0.7f, center.y + r * 0.8f), Offset(center.x - r, center.y - r * 0.4f), 1.8.dp.toPx(), StrokeCap.Round)
                            drawLine(fg, Offset(center.x + r * 0.7f, center.y + r * 0.8f), Offset(center.x + r, center.y - r * 0.4f), 1.8.dp.toPx(), StrokeCap.Round)
                        }
                        ControllerSkin.SWITCH_PRO -> {
                            // Minus (-) bar
                            val w = radius * 0.52f
                            drawLine(fg, Offset(center.x - w, center.y), Offset(center.x + w, center.y), 2.4.dp.toPx(), StrokeCap.Round)
                        }
                    }
                }
                UtilityIconKind.MENU_OR_OPTIONS -> {
                    if (skin == ControllerSkin.SWITCH_PRO) {
                        // Plus (+) cross
                        val r = radius * 0.52f
                        drawLine(fg, Offset(center.x - r, center.y), Offset(center.x + r, center.y), 2.4.dp.toPx(), StrokeCap.Round)
                        drawLine(fg, Offset(center.x, center.y - r), Offset(center.x, center.y + r), 2.4.dp.toPx(), StrokeCap.Round)
                    } else {
                        val w = radius * 0.56f
                        val gap = radius * 0.32f
                        for (row in -1..1) {
                            val y = center.y + row * gap
                            drawLine(
                                color = fg,
                                start = Offset(center.x - w, y),
                                end = Offset(center.x + w, y),
                                strokeWidth = 1.8.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
                UtilityIconKind.SHARE_CAPTURE -> {
                    if (skin == ControllerSkin.SWITCH_PRO) {
                        val s = radius * 0.52f
                        drawRoundRect(
                            color = fg,
                            topLeft = Offset(center.x - s, center.y - s),
                            size = Size(s * 2f, s * 2f),
                            cornerRadius = CornerRadius(2.dp.toPx()),
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                        drawCircle(color = fg, radius = s * 0.42f, center = center)
                    } else {
                        val r = radius * 0.44f
                        drawLine(
                            color = fg,
                            start = Offset(center.x, center.y + r * 0.4f),
                            end = Offset(center.x, center.y - r * 0.8f),
                            strokeWidth = 1.8.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = fg,
                            start = Offset(center.x - r * 0.45f, center.y - r * 0.35f),
                            end = Offset(center.x, center.y - r * 0.8f),
                            strokeWidth = 1.8.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = fg,
                            start = Offset(center.x + r * 0.45f, center.y - r * 0.35f),
                            end = Offset(center.x, center.y - r * 0.8f),
                            strokeWidth = 1.8.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        val tray = Path().apply {
                            moveTo(center.x - r * 0.75f, center.y + r * 0.2f)
                            lineTo(center.x - r * 0.75f, center.y + r * 0.75f)
                            lineTo(center.x + r * 0.75f, center.y + r * 0.75f)
                            lineTo(center.x + r * 0.75f, center.y + r * 0.2f)
                        }
                        drawPath(tray, fg, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
                UtilityIconKind.L3_TEXT, UtilityIconKind.R3_TEXT -> {
                    val label = if (iconKind == UtilityIconKind.L3_TEXT) "L3" else "R3"
                    val measured = textMeasurer.measure(
                        text = label,
                        style = CloudPadTokens.TypeLabel.copy(color = fg)
                    )
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(
                            center.x - measured.size.width / 2f,
                            center.y - measured.size.height / 2f
                        )
                    )
                }
            }
        }
    }
}
