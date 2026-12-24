package com.ahhhhhchiu.craftcompanion.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

private val McRed = Color(0xFFDA291C)
private val McRedShade = Color(0xFFB71F16)
private val McGold = Color(0xFFFFC72C)
private val McFryDark = Color(0xFFF59E0B)

/**
 * 纯矢量麦当劳红盒薯条下拉刷新动画：
 * - 无背景、无边框、无阴影，直接从顶栏与 Inbox 卡片之间的缝隙缩放生长出来
 * - 刷新中 5 根金黄薯条波浪蹦跶 + 红盒微幅轻晃
 */
@Composable
fun McRefreshIndicator(
    pullFraction: Float,
    isRefreshing: Boolean,
    gapHeightDp: Dp,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val clamped = pullFraction.coerceIn(0f, 1.35f)

    var thresholdTriggered by remember { mutableStateOf(false) }
    LaunchedEffect(clamped, isRefreshing) {
        if (!isRefreshing && clamped >= 1f && !thresholdTriggered) {
            thresholdTriggered = true
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        } else if (clamped < 0.7f && !isRefreshing) {
            thresholdTriggered = false
        }
    }

    if (clamped <= 0.01f && !isRefreshing) return

    val growProgress = if (isRefreshing) 1f else clamped.coerceIn(0f, 1f)
    // 从 0.2x 柔和缩放长出至 1.0x（过拉时微弹性放大至 1.08x）
    val scale = if (isRefreshing) {
        1f
    } else {
        0.20f + 0.80f * growProgress + ((clamped - 1f).coerceAtLeast(0f) * 0.22f)
    }
    val alpha = (growProgress * 1.15f).coerceIn(0f, 1f)

    val infinite = rememberInfiniteTransition(label = "mc_fries_refresh")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 860, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "mc_fries_wave"
    )
    val boxTilt by infinite.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 620, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mc_box_tilt"
    )

    val friesReveal = if (isRefreshing) 1f else ((clamped - 0.10f) / 0.90f).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(gapHeightDp.coerceAtLeast(0.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(44.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                    rotationZ = if (isRefreshing) boxTilt else 0f
                }
        ) {
            val h = size.height
            val cx = size.width / 2f
            val boxBottom = h * 0.92f
            val boxTop = h * 0.44f
            val boxTopHalfW = h * 0.31f
            val boxBotHalfW = h * 0.23f

            // 5 根圆角金黄小薯条
            data class FrySpec(val dx: Float, val angle: Float, val heightRatio: Float, val color: Color)
            val fries = listOf(
                FrySpec(-0.19f, -13f, 0.34f, McFryDark),
                FrySpec(-0.095f, -5f, 0.44f, McGold),
                FrySpec(0.00f, 1f, 0.48f, McGold),
                FrySpec(0.095f, 6f, 0.41f, McFryDark),
                FrySpec(0.19f, 13f, 0.33f, McGold)
            )
            val fryW = h * 0.092f
            fries.forEachIndexed { idx, spec ->
                val fryH = h * spec.heightRatio
                val bounce = if (isRefreshing) {
                    sin(wavePhase + idx * 0.95f) * h * 0.072f
                } else {
                    0f
                }
                val revealShift = (1f - friesReveal) * h * 0.28f
                val fx = cx + spec.dx * h
                val fyTop = boxTop - fryH * 0.78f + revealShift - bounce
                rotate(degrees = spec.angle, pivot = Offset(fx, boxTop + h * 0.08f)) {
                    drawRoundRect(
                        color = spec.color,
                        topLeft = Offset(fx - fryW / 2f, fyTop),
                        size = Size(fryW, fryH + h * 0.14f),
                        cornerRadius = CornerRadius(fryW * 0.45f, fryW * 0.45f)
                    )
                }
            }

            // 经典红盒主体
            val boxPath = Path().apply {
                moveTo(cx - boxTopHalfW, boxTop)
                quadraticTo(cx, boxTop + h * 0.10f, cx + boxTopHalfW, boxTop)
                lineTo(cx + boxBotHalfW, boxBottom - h * 0.05f)
                quadraticTo(cx, boxBottom + h * 0.03f, cx - boxBotHalfW, boxBottom - h * 0.05f)
                close()
            }
            drawPath(path = boxPath, color = McRed)

            // 左侧轻微立体暗面
            val shadePath = Path().apply {
                moveTo(cx - boxTopHalfW, boxTop)
                quadraticTo(cx - boxTopHalfW * 0.5f, boxTop + h * 0.05f, cx - boxTopHalfW * 0.35f, boxTop + h * 0.05f)
                lineTo(cx - boxBotHalfW * 0.45f, boxBottom - h * 0.03f)
                lineTo(cx - boxBotHalfW, boxBottom - h * 0.05f)
                close()
            }
            drawPath(path = shadePath, color = McRedShade.copy(alpha = 0.52f))

            // 金色双拱门 M
            val archBottomY = boxBottom - h * 0.13f
            val archPeakY = boxTop + h * 0.17f
            val archMidDipY = boxBottom - h * 0.19f
            val archHalfW = h * 0.155f
            val archPath = Path().apply {
                moveTo(cx - archHalfW, archBottomY)
                quadraticTo(
                    cx - archHalfW * 0.55f,
                    archPeakY - h * 0.04f,
                    cx,
                    archMidDipY
                )
                quadraticTo(
                    cx + archHalfW * 0.55f,
                    archPeakY - h * 0.04f,
                    cx + archHalfW,
                    archBottomY
                )
            }
            drawPath(
                path = archPath,
                color = McGold,
                style = Stroke(
                    width = h * 0.058f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}
