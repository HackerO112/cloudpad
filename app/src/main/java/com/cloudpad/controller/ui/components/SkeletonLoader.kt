package com.cloudpad.controller.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.cloudpad.controller.ui.theme.CloudPadTokens

/**
 * Structured Skeleton Loading rows for Bluetooth HID registration & paired host scanning.
 * Never uses circular spinners.
 */
@Composable
fun SkeletonHostRows(
    rowCount: Int = 3,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "skeleton_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeleton_alpha"
    )
    val shimmerColor = CloudPadTokens.SurfaceElevated.copy(alpha = alpha)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)
    ) {
        repeat(rowCount) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                    .background(CloudPadTokens.SurfaceCard)
                    .border(
                        width = 1.dp,
                        color = CloudPadTokens.BorderSubtle,
                        shape = RoundedCornerShape(CloudPadTokens.RadiusDefault)
                    )
                    .padding(CloudPadTokens.Space16),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(CloudPadTokens.Space32)
                        .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                        .background(shimmerColor)
                )
                Spacer(modifier = Modifier.width(CloudPadTokens.Space12))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(CloudPadTokens.Space8)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(CloudPadTokens.Space16)
                            .clip(RoundedCornerShape(CloudPadTokens.Space4))
                            .background(shimmerColor)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.35f)
                            .height(CloudPadTokens.Space12)
                            .clip(RoundedCornerShape(CloudPadTokens.Space4))
                            .background(shimmerColor)
                    )
                }
                Spacer(modifier = Modifier.width(CloudPadTokens.Space12))
                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .height(CloudPadTokens.MinTapTarget)
                        .clip(RoundedCornerShape(CloudPadTokens.RadiusDefault))
                        .background(shimmerColor)
                )
            }
        }
    }
}
