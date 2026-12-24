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
import androidx.compose.ui.graphics.drawscope.DrawScope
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

private val BunColor = Color(0xFFE5A446)
private val BunShade = Color(0xFFCC8629)
private val PattyColor = Color(0xFF6B3E26)
private val CheeseColor = Color(0xFFFFC72C)
private val LettuceColor = Color(0xFF4CAF50)
private val SesameColor = Color(0xFFFFF4D6)

private val LidWhite = Color(0xFFFAFAFA)
private val LidOutline = Color(0x2A000000)
private val BubbleColor = Color(0xFF60A5FA)

private enum class McItem {
    FRIES,
    BURGER,
    COLA
}

private var mcGlobalCycleIndex = 0

/**
 * 纯矢量麦当劳三件套下拉刷新动画（🍟 薯条 → 🍔 汉堡 → 🥤 可乐 每次刷新结束后自动轮换）：
 * - 无背景、无边框、无阴影，直接从标题与内容之间的缝隙缩放生长出来
 * - 刷新期间各自拥有俏皮 Q 弹微动效，松手归零后自动切换为下一件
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

    var activeItem by remember { mutableStateOf(McItem.entries[mcGlobalCycleIndex % McItem.entries.size]) }
    var wasRefreshing by remember { mutableStateOf(false) }

    // 必须在早退前跟踪：一次刷新结束且完全收起后，切换下一件，保证同一次交互绝不闪烁
    LaunchedEffect(isRefreshing, clamped) {
        if (isRefreshing) {
            wasRefreshing = true
        } else if (wasRefreshing && clamped <= 0.01f) {
            wasRefreshing = false
            mcGlobalCycleIndex = (mcGlobalCycleIndex + 1) % McItem.entries.size
            activeItem = McItem.entries[mcGlobalCycleIndex]
        }
    }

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
    val scale = if (isRefreshing) {
        1f
    } else {
        0.20f + 0.80f * growProgress + ((clamped - 1f).coerceAtLeast(0f) * 0.22f)
    }
    val alpha = (growProgress * 1.15f).coerceIn(0f, 1f)

    val infinite = rememberInfiniteTransition(label = "mc_combo_refresh")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 860, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "mc_wave"
    )
    val bodyTilt by infinite.animateFloat(
        initialValue = -2.6f,
        targetValue = 2.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 620, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mc_tilt"
    )
    val bubbleProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "mc_bubbles"
    )

    val reveal = if (isRefreshing) 1f else ((clamped - 0.10f) / 0.90f).coerceIn(0f, 1f)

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
                    rotationZ = if (isRefreshing) bodyTilt else 0f
                }
        ) {
            when (activeItem) {
                McItem.FRIES -> drawFries(
                    isRefreshing = isRefreshing,
                    reveal = reveal,
                    wavePhase = wavePhase
                )
                McItem.BURGER -> drawBurger(
                    isRefreshing = isRefreshing,
                    reveal = reveal,
                    wavePhase = wavePhase
                )
                McItem.COLA -> drawCola(
                    isRefreshing = isRefreshing,
                    wavePhase = wavePhase,
                    bubbleProgress = bubbleProgress
                )
            }
        }
    }
}

private fun DrawScope.drawFries(
    isRefreshing: Boolean,
    reveal: Float,
    wavePhase: Float
) {
    val h = size.height
    val cx = size.width / 2f
    val boxBottom = h * 0.92f
    val boxTop = h * 0.44f
    val boxTopHalfW = h * 0.31f
    val boxBotHalfW = h * 0.23f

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
        val bounce = if (isRefreshing) sin(wavePhase + idx * 0.95f) * h * 0.072f else 0f
        val revealShift = (1f - reveal) * h * 0.28f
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

    val boxPath = Path().apply {
        moveTo(cx - boxTopHalfW, boxTop)
        quadraticTo(cx, boxTop + h * 0.10f, cx + boxTopHalfW, boxTop)
        lineTo(cx + boxBotHalfW, boxBottom - h * 0.05f)
        quadraticTo(cx, boxBottom + h * 0.03f, cx - boxBotHalfW, boxBottom - h * 0.05f)
        close()
    }
    drawPath(path = boxPath, color = McRed)

    val shadePath = Path().apply {
        moveTo(cx - boxTopHalfW, boxTop)
        quadraticTo(cx - boxTopHalfW * 0.5f, boxTop + h * 0.05f, cx - boxTopHalfW * 0.35f, boxTop + h * 0.05f)
        lineTo(cx - boxBotHalfW * 0.45f, boxBottom - h * 0.03f)
        lineTo(cx - boxBotHalfW, boxBottom - h * 0.05f)
        close()
    }
    drawPath(path = shadePath, color = McRedShade.copy(alpha = 0.52f))

    drawGoldenArches(
        cx = cx,
        topY = boxTop + h * 0.17f,
        bottomY = boxBottom - h * 0.13f,
        halfW = h * 0.155f,
        strokeW = h * 0.058f
    )
}

private fun DrawScope.drawBurger(
    isRefreshing: Boolean,
    reveal: Float,
    wavePhase: Float
) {
    val h = size.height
    val cx = size.width / 2f
    val burgerW = h * 0.72f
    val left = cx - burgerW / 2f

    // 刷新中各层带相位差叠叠乐 Q 弹跳动；下拉中微微张开合拢
    val openSpread = (1f - reveal) * h * 0.05f
    fun layerJump(idx: Int): Float = if (isRefreshing) {
        sin(wavePhase + idx * 0.75f) * h * 0.036f
    } else {
        0f
    }

    // 1. 下层金烘面包底
    val bottomBunTop = h * 0.70f + openSpread - layerJump(0)
    drawRoundRect(
        color = BunColor,
        topLeft = Offset(left + h * 0.02f, bottomBunTop),
        size = Size(burgerW - h * 0.04f, h * 0.16f),
        cornerRadius = CornerRadius(h * 0.08f, h * 0.08f)
    )
    drawRoundRect(
        color = BunShade.copy(alpha = 0.32f),
        topLeft = Offset(left + h * 0.02f, bottomBunTop + h * 0.09f),
        size = Size(burgerW - h * 0.04f, h * 0.07f),
        cornerRadius = CornerRadius(h * 0.05f, h * 0.05f)
    )

    // 2. 多汁深棕肉饼
    val pattyTop = h * 0.56f + openSpread * 0.4f - layerJump(1)
    drawRoundRect(
        color = PattyColor,
        topLeft = Offset(left - h * 0.01f, pattyTop),
        size = Size(burgerW + h * 0.02f, h * 0.15f),
        cornerRadius = CornerRadius(h * 0.075f, h * 0.075f)
    )

    // 3. 金黄融化芝士片（带俏皮下垂三角角）
    val cheeseY = h * 0.53f - openSpread * 0.2f - layerJump(2)
    val cheesePath = Path().apply {
        moveTo(left + h * 0.01f, cheeseY)
        lineTo(left + burgerW - h * 0.01f, cheeseY)
        lineTo(left + burgerW - h * 0.01f, cheeseY + h * 0.065f)
        lineTo(left + burgerW * 0.68f, cheeseY + h * 0.135f)
        lineTo(left + burgerW * 0.50f, cheeseY + h * 0.065f)
        lineTo(left + h * 0.01f, cheeseY + h * 0.065f)
        close()
    }
    drawPath(path = cheesePath, color = CheeseColor)

    // 4. 翠绿波浪生菜叶
    val lettuceY = h * 0.47f - openSpread * 0.7f - layerJump(3)
    val lettucePath = Path().apply {
        val segW = (burgerW + h * 0.06f) / 4f
        val startX = left - h * 0.03f
        moveTo(startX, lettuceY + h * 0.05f)
        for (i in 0 until 4) {
            val sx = startX + i * segW
            quadraticTo(sx + segW * 0.5f, lettuceY + (if (i % 2 == 0) h * 0.11f else -h * 0.01f), sx + segW, lettuceY + h * 0.05f)
        }
        lineTo(startX + burgerW + h * 0.06f, lettuceY - h * 0.01f)
        lineTo(startX, lettuceY - h * 0.01f)
        close()
    }
    drawPath(path = lettucePath, color = LettuceColor)

    // 5. 圆顶金烘芝麻面包
    val domeBottom = h * 0.48f - openSpread * 1.4f - layerJump(4)
    val domeTop = domeBottom - h * 0.28f
    val domePath = Path().apply {
        moveTo(left + h * 0.01f, domeBottom)
        cubicTo(
            left + h * 0.01f, domeTop - h * 0.03f,
            left + burgerW - h * 0.01f, domeTop - h * 0.03f,
            left + burgerW - h * 0.01f, domeBottom
        )
        close()
    }
    drawPath(path = domePath, color = BunColor)

    // 左侧柔和立体高光
    val domeHighlight = Path().apply {
        moveTo(left + h * 0.11f, domeBottom - h * 0.14f)
        quadraticTo(left + h * 0.16f, domeTop + h * 0.06f, left + h * 0.28f, domeTop + h * 0.05f)
    }
    drawPath(
        path = domeHighlight,
        color = Color.White.copy(alpha = 0.28f),
        style = Stroke(width = h * 0.032f, cap = StrokeCap.Round)
    )

    // 3 颗俏皮白芝麻
    val sesames = listOf(
        Offset(cx - h * 0.12f, domeTop + h * 0.12f) to -18f,
        Offset(cx + h * 0.01f, domeTop + h * 0.08f) to 12f,
        Offset(cx + h * 0.13f, domeTop + h * 0.14f) to 22f
    )
    sesames.forEach { (pos, deg) ->
        rotate(degrees = deg, pivot = pos) {
            drawRoundRect(
                color = SesameColor,
                topLeft = Offset(pos.x - h * 0.028f, pos.y - h * 0.014f),
                size = Size(h * 0.056f, h * 0.028f),
                cornerRadius = CornerRadius(h * 0.014f, h * 0.014f)
            )
        }
    }
}

private fun DrawScope.drawCola(
    isRefreshing: Boolean,
    wavePhase: Float,
    bubbleProgress: Float
) {
    val h = size.height
    val cx = size.width / 2f
    val cupTop = h * 0.36f
    val cupBottom = h * 0.92f
    val cupTopHalfW = h * 0.24f
    val cupBotHalfW = h * 0.175f

    // 吸管（刷新时随波浪轻轻点头）
    val strawNod = if (isRefreshing) sin(wavePhase) * 6f else 0f
    rotate(degrees = 11f + strawNod, pivot = Offset(cx + h * 0.03f, h * 0.30f)) {
        val strawPath = Path().apply {
            moveTo(cx + h * 0.03f, h * 0.32f)
            lineTo(cx + h * 0.06f, h * 0.12f)
            lineTo(cx + h * 0.19f, h * 0.07f)
        }
        drawPath(
            path = strawPath,
            color = Color.White,
            style = Stroke(width = h * 0.056f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = strawPath,
            color = McRed,
            style = Stroke(width = h * 0.036f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    // 轻灵上浮小气泡（刷新中循环浮出）
    if (isRefreshing) {
        val bubbles = listOf(
            Triple(-0.14f, 0.0f, 0.036f),
            Triple(0.24f, 0.35f, 0.030f),
            Triple(-0.22f, 0.68f, 0.025f)
        )
        bubbles.forEach { (dx, offset, rRatio) ->
            val p = (bubbleProgress + offset) % 1f
            val by = h * 0.28f - p * h * 0.22f
            val alpha = sin(p * PI).toFloat().coerceIn(0f, 1f) * 0.78f
            drawCircle(
                color = BubbleColor.copy(alpha = alpha),
                radius = h * rRatio,
                center = Offset(cx + dx * h, by)
            )
        }
    }

    // 经典红色可乐杯身
    val cupPath = Path().apply {
        moveTo(cx - cupTopHalfW, cupTop)
        lineTo(cx + cupTopHalfW, cupTop)
        lineTo(cx + cupBotHalfW, cupBottom - h * 0.03f)
        quadraticTo(cx, cupBottom + h * 0.02f, cx - cupBotHalfW, cupBottom - h * 0.03f)
        close()
    }
    drawPath(path = cupPath, color = McRed)

    // 左侧立体暗面
    val shadePath = Path().apply {
        moveTo(cx - cupTopHalfW, cupTop)
        lineTo(cx - cupTopHalfW * 0.42f, cupTop)
        lineTo(cx - cupBotHalfW * 0.42f, cupBottom - h * 0.01f)
        lineTo(cx - cupBotHalfW, cupBottom - h * 0.03f)
        close()
    }
    drawPath(path = shadePath, color = McRedShade.copy(alpha = 0.48f))

    // 金色双拱门 M
    drawGoldenArches(
        cx = cx,
        topY = cupTop + h * 0.19f,
        bottomY = cupBottom - h * 0.16f,
        halfW = h * 0.135f,
        strokeW = h * 0.050f
    )

    // 纯白杯盖圆顶 + 轻细描边（确保纯白纸面阅读页同样清晰）
    val lidTop = cupTop - h * 0.065f
    val lidW = cupTopHalfW * 2.24f
    drawRoundRect(
        color = LidWhite,
        topLeft = Offset(cx - lidW / 2f, lidTop),
        size = Size(lidW, h * 0.092f),
        cornerRadius = CornerRadius(h * 0.046f, h * 0.046f)
    )
    drawRoundRect(
        color = LidOutline,
        topLeft = Offset(cx - lidW / 2f, lidTop),
        size = Size(lidW, h * 0.092f),
        cornerRadius = CornerRadius(h * 0.046f, h * 0.046f),
        style = Stroke(width = h * 0.018f)
    )
}

private fun DrawScope.drawGoldenArches(
    cx: Float,
    topY: Float,
    bottomY: Float,
    halfW: Float,
    strokeW: Float
) {
    val midDipY = bottomY - (bottomY - topY) * 0.28f
    val archPath = Path().apply {
        moveTo(cx - halfW, bottomY)
        quadraticTo(cx - halfW * 0.55f, topY - (bottomY - topY) * 0.16f, cx, midDipY)
        quadraticTo(cx + halfW * 0.55f, topY - (bottomY - topY) * 0.16f, cx + halfW, bottomY)
    }
    drawPath(
        path = archPath,
        color = McGold,
        style = Stroke(
            width = strokeW,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}
