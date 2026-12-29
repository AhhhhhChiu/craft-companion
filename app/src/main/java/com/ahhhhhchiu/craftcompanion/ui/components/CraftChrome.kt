package com.ahhhhhchiu.craftcompanion.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.ahhhhhchiu.craftcompanion.data.local.AppLogoStyle
import com.ahhhhhchiu.craftcompanion.ui.theme.CraftTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sign

private data class NavSlot(
    val icon: ImageVector,
    val contentDescription: String
)

private val CraftNavSlots = listOf(
    NavSlot(Icons.Outlined.Inbox, "Inbox"),
    NavSlot(Icons.Outlined.Description, "文档"),
    NavSlot(Icons.Outlined.Settings, "设置")
)

private data class LogoCanvasColors(
    val bgStops: List<Color>,
    val glowTopLeft: Color?,
    val glowTopRight: Color?,
    val borderLight: Color,
    val borderDark: Color,
    val quadShadow: Color,
    val tlStops: List<Color>,
    val trStops: List<Color>,
    val blStops: List<Color>,
    val paperShadow: Color,
    val paperStops: List<Color>,
    val paperStroke: Color,
    val docLinePrimary: Color,
    val docLineSecondary: Color,
    val docLineTertiary: Color,
    val earStops: List<Color>
)

private fun logoCanvasColors(style: AppLogoStyle): LogoCanvasColors = when (style) {
    AppLogoStyle.OCEAN -> LogoCanvasColors(
        bgStops = listOf(Color(0xFF0B1428), Color(0xFF132242), Color(0xFF192E59)),
        glowTopLeft = Color(0x29DF37F5),
        glowTopRight = Color(0x3835BCFF),
        borderLight = Color(0x220B1428),
        borderDark = Color(0x24FFFFFF),
        quadShadow = Color(0x38020617),
        tlStops = listOf(Color(0xFFFF7EF5), Color(0xFFDF37F5)),
        trStops = listOf(Color(0xFF35BCFF), Color(0xFF0A7BFF)),
        blStops = listOf(Color(0xFF7074D6), Color(0xFF273C7E)),
        paperShadow = Color(0x52020617),
        paperStops = listOf(Color(0xFFFFFFFF), Color(0xFFEAF1FA)),
        paperStroke = Color(0xCCFFFFFF),
        docLinePrimary = Color(0xD90F172A),
        docLineSecondary = Color(0x8F1E293B),
        docLineTertiary = Color(0x6B334155),
        earStops = listOf(Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFFE879F9))
    )
    AppLogoStyle.GLACIER -> LogoCanvasColors(
        bgStops = listOf(Color(0xFFFFF7FF), Color(0xFFF5F7FC), Color(0xFFDCE9FF)),
        glowTopLeft = null,
        glowTopRight = null,
        borderLight = Color(0x181E3A8A),
        borderDark = Color(0x20FFFFFF),
        quadShadow = Color(0x1A1E3A8A),
        tlStops = listOf(Color(0xFFFF7EF5), Color(0xFFDF37F5)),
        trStops = listOf(Color(0xFF35BCFF), Color(0xFF0A7BFF)),
        blStops = listOf(Color(0xFF5B5FA8), Color(0xFF172A57)),
        paperShadow = Color(0x381E3A8A),
        paperStops = listOf(Color(0xFFFFFFFF), Color(0xFFEAF1FA)),
        paperStroke = Color(0x220F172A),
        docLinePrimary = Color(0xD90F172A),
        docLineSecondary = Color(0x8F1E293B),
        docLineTertiary = Color(0x6B334155),
        earStops = listOf(Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFFE879F9))
    )
    AppLogoStyle.AMBER -> LogoCanvasColors(
        bgStops = listOf(Color(0xFF181310), Color(0xFF261C16), Color(0xFF33241B)),
        glowTopLeft = Color(0x2EF43F5E),
        glowTopRight = Color(0x36F59E0B),
        borderLight = Color(0x22181310),
        borderDark = Color(0x24FFFFFF),
        quadShadow = Color(0x38090503),
        tlStops = listOf(Color(0xFFFF8C6B), Color(0xFFF43F5E)),
        trStops = listOf(Color(0xFFFCD34D), Color(0xFFF59E0B)),
        blStops = listOf(Color(0xFFD97706), Color(0xFF7C2D12)),
        paperShadow = Color(0x52090503),
        paperStops = listOf(Color(0xFFFFFFFE), Color(0xFFFDF2E3)),
        paperStroke = Color(0xCCFFFFFF),
        docLinePrimary = Color(0xD929150B),
        docLineSecondary = Color(0x8F432312),
        docLineTertiary = Color(0x6B5C341D),
        earStops = listOf(Color(0xFFFBBF24), Color(0xFFFB7185), Color(0xFFF43F5E))
    )
    AppLogoStyle.INK -> LogoCanvasColors(
        bgStops = listOf(Color(0xFFFCFBF8), Color(0xFFF4F1EA), Color(0xFFE8E3D9)),
        glowTopLeft = null,
        glowTopRight = null,
        borderLight = Color(0x1C18181B),
        borderDark = Color(0x22FFFFFF),
        quadShadow = Color(0x1818181B),
        tlStops = listOf(Color(0xFF2E2E33), Color(0xFF18181B)),
        trStops = listOf(Color(0xFF52525B), Color(0xFF3A3A40)),
        blStops = listOf(Color(0xFF3F3F46), Color(0xFF242428)),
        paperShadow = Color(0x3018181B),
        paperStops = listOf(Color(0xFFFFFFFF), Color(0xFFF4F1EA)),
        paperStroke = Color(0x2618181B),
        docLinePrimary = Color(0xE018181B),
        docLineSecondary = Color(0x9427272A),
        docLineTertiary = Color(0x6E3F3F46),
        earStops = listOf(Color(0xFFA1A1AA), Color(0xFF71717A), Color(0xFF52525B))
    )
}

/**
 * 纯 Compose Canvas 原生矢量直绘的 Craftlet Logo（方案 1：3/4 Craft 原装积木 + 1/4 微浮出折角白纸与棱镜折耳），
 * 支持 4 套可切换配色（深海 / 冰川 / 琥珀 / 松烟）与任意尺寸，在任意 DPI 下像素级锐利。
 */
@Composable
fun CraftLogoBadge(
    modifier: Modifier = Modifier,
    style: AppLogoStyle = AppLogoStyle.OCEAN,
    badgeSize: Dp = 26.dp,
    cornerRadius: Dp = 7.5.dp
) {
    val palette = CraftTheme.palette
    val colors = remember(style) { logoCanvasColors(style) }
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(badgeSize)
            .shadow(
                elevation = if (badgeSize >= 40.dp) 4.dp else 2.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.14f),
                spotColor = Color.Black.copy(alpha = 0.18f)
            )
            .clip(shape)
            .border(
                width = 0.5.dp,
                color = if (palette.isDark) colors.borderDark else colors.borderLight,
                shape = shape
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val r = minOf(w, h) * 0.305f
            val gap = minOf(w, h) * 0.06f
            val halfGap = gap * 0.5f

            // 背景渐变
            drawRect(
                brush = Brush.linearGradient(
                    0f to colors.bgStops[0],
                    0.52f to colors.bgStops[1],
                    1f to colors.bgStops[2],
                    start = Offset.Zero,
                    end = Offset(w, h)
                )
            )
            // 深色底座叠加极光微晕
            colors.glowTopLeft?.let { glow ->
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glow, Color.Transparent),
                        center = Offset(w * 0.22f, h * 0.22f),
                        radius = minOf(w, h) * 0.54f
                    )
                )
            }
            colors.glowTopRight?.let { glow ->
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glow, Color.Transparent),
                        center = Offset(w * 0.78f, h * 0.24f),
                        radius = minOf(w, h) * 0.54f
                    )
                )
            }

            // 左上象限：1/4 圆弧
            val tlX = cx - halfGap
            val tlY = cy - halfGap
            val tlPath = Path().apply {
                moveTo(tlX - r, tlY)
                arcTo(
                    rect = Rect(tlX - r, tlY - r, tlX + r, tlY + r),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(tlX, tlY)
                close()
            }
            drawPath(
                path = tlPath,
                brush = Brush.linearGradient(
                    colors = colors.tlStops,
                    start = Offset(tlX - r, tlY - r),
                    end = Offset(tlX, tlY)
                )
            )

            // 右上象限：K 翼
            val trX = cx + halfGap
            val trBottomY = cy - halfGap
            val trCenterY = trBottomY - r
            val trPath = Path().apply {
                moveTo(trX, trCenterY)
                lineTo(trX + r, trCenterY)
                arcTo(
                    rect = Rect(trX - r, trCenterY - r, trX + r, trBottomY),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                close()
            }
            drawPath(
                path = trPath,
                brush = Brush.linearGradient(
                    colors = colors.trStops,
                    start = Offset(trX + r, trCenterY),
                    end = Offset(trX, trBottomY)
                )
            )

            // 左下象限
            val blX = cx - halfGap
            val blY = cy + halfGap
            val blPath = Path().apply {
                moveTo(blX - r, blY)
                lineTo(blX, blY)
                lineTo(blX, blY + r)
                arcTo(
                    rect = Rect(blX - r, blY - r, blX + r, blY + r),
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                close()
            }
            drawPath(
                path = blPath,
                brush = Brush.linearGradient(
                    colors = colors.blStops,
                    start = Offset(blX - r * 0.9f, blY),
                    end = Offset(blX - r * 0.35f, blY + r)
                )
            )

            // 右下象限：微浮出折角便签纸页 + 折耳
            val pLeft = cx + halfGap * 0.65f
            val pTop = cy + halfGap * 0.65f
            val pSize = r * 1.10f
            val pRight = pLeft + pSize
            val pBottom = pTop + pSize
            val fold = pSize * 0.33f
            val cr = pSize * 0.22f
            val earR = fold * 0.34f

            fun buildPaperPath(dx: Float = 0f, dy: Float = 0f): Path = Path().apply {
                val l = pLeft + dx
                val t = pTop + dy
                val rr = pRight + dx
                val b = pBottom + dy
                moveTo(l + cr, t)
                lineTo(rr - fold, t)
                lineTo(rr, t + fold)
                lineTo(rr, b - cr)
                arcTo(
                    rect = Rect(rr - cr * 2f, b - cr * 2f, rr, b),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(l + cr, b)
                arcTo(
                    rect = Rect(l, b - cr * 2f, l + cr * 2f, b),
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(l, t + cr)
                arcTo(
                    rect = Rect(l, t, l + cr * 2f, t + cr * 2f),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                close()
            }

            // 纸页暗色偏移阴影
            drawPath(
                path = buildPaperPath(dx = w * 0.014f, dy = h * 0.032f),
                color = colors.paperShadow
            )
            // 纸页本体
            val paperPath = buildPaperPath()
            drawPath(
                path = paperPath,
                brush = Brush.linearGradient(
                    colors = colors.paperStops,
                    start = Offset(pLeft, pTop),
                    end = Offset(pRight, pBottom)
                )
            )
            drawPath(
                path = paperPath,
                color = colors.paperStroke,
                style = Stroke(width = w * 0.012f)
            )

            // 低保真微缩文档横线（标题短粗 + 正文长线 + 收尾中短）
            val lineXStart = pLeft + pSize * 0.183f
            drawLine(
                color = colors.docLinePrimary,
                start = Offset(lineXStart, pTop + pSize * 0.256f),
                end = Offset(pLeft + pSize * 0.535f, pTop + pSize * 0.256f),
                strokeWidth = pSize * 0.092f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = colors.docLineSecondary,
                start = Offset(lineXStart, pTop + pSize * 0.500f),
                end = Offset(pLeft + pSize * 0.796f, pTop + pSize * 0.500f),
                strokeWidth = pSize * 0.076f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = colors.docLineTertiary,
                start = Offset(lineXStart, pTop + pSize * 0.717f),
                end = Offset(pLeft + pSize * 0.630f, pTop + pSize * 0.717f),
                strokeWidth = pSize * 0.076f,
                cap = StrokeCap.Round
            )

            // 折角耳
            val earPath = Path().apply {
                moveTo(pRight - fold, pTop)
                lineTo(pRight - fold, pTop + fold - earR)
                arcTo(
                    rect = Rect(pRight - fold, pTop + fold - earR * 2f, pRight - fold + earR * 2f, pTop + fold),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = -90f,
                    forceMoveTo = false
                )
                lineTo(pRight, pTop + fold)
                close()
            }
            drawPath(
                path = earPath,
                brush = Brush.linearGradient(
                    0f to colors.earStops[0],
                    0.52f to colors.earStops[1],
                    1f to colors.earStops[2],
                    start = Offset(pRight - fold, pTop),
                    end = Offset(pRight, pTop + fold)
                )
            )
        }
    }
}

/**
 * 与 prism_ui navigation_dock.dart 对齐的橡皮筋阻尼函数：
 * 越过边界时按 1 - 1 / (1 + x/limit * c) 平滑衰减。
 */
private fun rubberBand(overshoot: Float, limit: Float): Float {
    if (overshoot == 0f || limit <= 0f) return 0f
    val c = 0.55f
    val absOver = abs(overshoot)
    val result = (1f - 1f / (absOver * c / limit + 1f)) * limit
    return result * sign(overshoot)
}

/**
 * 底部悬浮导航栏（1:1 参照 FlClash prism_ui 液态玻璃三层光学架构 + 果冻物理引擎）：
 * - Layer 0：玻璃胶囊底座（Haze 背景模糊 + AGSL 弧面折射、上下高光、暗边与触摸内光晕）
 * - Layer 1：静止态柔底胶囊（抬升时淡出，交给透明玻璃水滴壳接管）
 * - Layer 2：外层未选中单色图标（精确 ClipOp.Difference 抠除 lensRect 覆盖区域，零重影）
 * - Layer 3：浮起透明玻璃水滴壳（允许超出底栏上下左右边界 6dp，带外凸折射、RGB 色散与 iOS 27 上下高光）
 * - Layer 4：透镜内放大（1.16×）高亮图标（独立容器套用 LENS_CONTENT_AGSL 真实弧面弯曲与色散）
 */
@Composable
fun CraftBottomNavBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onQuickCapture: () -> Unit,
    hazeState: HazeState,
    liquidGlassEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = CraftTheme.palette
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val currentSelectedTab by rememberUpdatedState(selectedTab)
    val currentOnSelectTab by rememberUpdatedState(onSelectTab)

    val isApi33 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val pillShader = if (liquidGlassEnabled && isApi33) {
        rememberLiquidGlassShader(LiquidGlassShaders.PILL_GLASS_AGSL)
    } else null
    val raisedLensShader = if (liquidGlassEnabled && isApi33) {
        rememberLiquidGlassShader(LiquidGlassShaders.RAISED_LENS_AGSL)
    } else null
    val lensContentShader = if (liquidGlassEnabled && isApi33) {
        rememberLiquidGlassShader(LiquidGlassShaders.LENS_CONTENT_AGSL)
    } else null

    val pillWidthDp = 212.dp
    val barHeightDp = 52.dp
    val innerPaddingDp = 4.dp
    val lensGrowthDp = 6.dp
    val maxOverdragPx = with(density) { 10.dp.toPx() }
    val pullLimitPx = with(density) { 46.dp.toPx() }
    val maxParallaxPx = with(density) { 3.dp.toPx() }
    val glowRadiusPx = with(density) { 32.dp.toPx() }

    val densityPx = density.density
    val pillWidthPx = with(density) { pillWidthDp.toPx() }
    val barHeightPx = with(density) { barHeightDp.toPx() }
    val innerPaddingPx = with(density) { innerPaddingDp.toPx() }
    val lensGrowthPx = with(density) { lensGrowthDp.toPx() }
    val slotWidthPx = (pillWidthPx - innerPaddingPx * 2f) / CraftNavSlots.size
    val baseLensHeightPx = barHeightPx - innerPaddingPx * 2f

    // 1:1 复刻 prism_ui 物理状态机（单一状态所有权，彻底消除拖拽/落位竞态）
    val lensPos = remember { Animatable(selectedTab.toFloat()) }
    val jelly = remember { Animatable(0f) }
    val lift = remember { Animatable(0f) }
    val swell = remember { Animatable(0f) }
    val overdragPx = remember { Animatable(0f) }
    val glowStrength = remember { Animatable(0f) }

    var isDragging by remember { mutableStateOf(false) }
    var dragTargetSlot by remember { mutableFloatStateOf(selectedTab.toFloat()) }
    var dragOverdragPx by remember { mutableFloatStateOf(0f) }
    var settleSeq by remember { mutableIntStateOf(0) }
    var previewIndex by remember { mutableIntStateOf(selectedTab) }
    var glowX by remember { mutableFloatStateOf(pillWidthPx * 0.5f) }
    var glowY by remember { mutableFloatStateOf(barHeightPx * 0.5f) }

    val currentIsDragging by rememberUpdatedState(isDragging)

    // 根据 lensPos 的瞬时速度驱动果冻拉压形变（仅在拖动中或明显滑行时更新，避免干扰松手归零）
    LaunchedEffect(Unit) {
        var prevPos = lensPos.value
        var prevVel = 0f
        var prevTime = System.nanoTime()
        var jellyJob: Job? = null
        snapshotFlow { lensPos.value }.collect { pos ->
            val now = System.nanoTime()
            val dt = ((now - prevTime) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
            val vel = (pos - prevPos) / dt // 单位：slots/s
            val accel = (vel - prevVel) / dt
            prevPos = pos
            prevVel = vel
            prevTime = now

            if (!currentIsDragging && abs(vel) <= 0.35f) {
                return@collect
            }

            val speedStretch = (abs(vel) * 0.042f).coerceIn(0f, 0.20f)
            val brakeSquash = if (vel * accel < -8f) {
                (-abs(accel) * 0.0018f).coerceIn(-0.15f, 0f)
            } else {
                0f
            }
            val targetJelly = (speedStretch + brakeSquash).coerceIn(-0.15f, 0.20f)
            if (abs(targetJelly - jelly.value) > 0.008f) {
                jellyJob?.cancel()
                jellyJob = launch {
                    jelly.animateTo(
                        targetValue = targetJelly,
                        animationSpec = spring(stiffness = 140f, dampingRatio = 0.42f)
                    )
                }
            }
        }
    }

    // 单一协调器独占管理全部动画：拖拽中实时跟手；松手或 Tab 变更时自动取消拖拽协程并保证落回柔底
    LaunchedEffect(isDragging, selectedTab, settleSeq) {
        if (isDragging) {
            launch {
                swell.animateTo(1f, spring(stiffness = 311f, dampingRatio = 0.593f))
            }
            launch {
                lift.animateTo(1f, spring(stiffness = 380f, dampingRatio = 0.82f))
            }
            launch {
                glowStrength.animateTo(1f, tween(durationMillis = 120))
            }
            launch {
                var lastNanos = withFrameNanos { it }
                while (true) {
                    val nowNanos = withFrameNanos { it }
                    val dt = ((nowNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    lastNanos = nowNanos
                    val target = dragTargetSlot
                    val cur = lensPos.value
                    val diff = target - cur
                    if (abs(diff) > 0.0005f) {
                        val factor = 1f - exp(-34f * dt)
                        lensPos.snapTo(cur + diff * factor)
                    }
                }
            }
            launch {
                snapshotFlow { dragOverdragPx }.collect { over ->
                    overdragPx.snapTo(over)
                }
            }
        } else {
            launch {
                swell.animateTo(0f, spring(stiffness = 311f, dampingRatio = 0.64f))
            }
            launch {
                overdragPx.animateTo(0f, spring(stiffness = 280f, dampingRatio = 0.58f))
            }
            launch {
                glowStrength.animateTo(0f, tween(durationMillis = 320))
            }

            val target = selectedTab.toFloat()
            previewIndex = selectedTab
            val distance = abs(lensPos.value - target)
            if (distance > 0.02f) {
                val liftJob = if (lift.value < 0.95f) {
                    launch {
                        lift.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(stiffness = 380f, dampingRatio = 0.82f)
                        )
                    }
                } else {
                    null
                }
                val moveJob = launch {
                    lensPos.animateTo(
                        targetValue = target,
                        animationSpec = spring(stiffness = 240f, dampingRatio = 0.72f)
                    )
                }
                // 等待抵达目标（加硬超时保护，杜绝任何情况下永久挂起在玻璃态）
                withTimeoutOrNull(420L) {
                    snapshotFlow { abs(lensPos.value - target) }.first { it < 0.08f }
                }
                liftJob?.cancel()
                launch {
                    lift.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 240)
                    )
                }
                launch {
                    jelly.animateTo(
                        targetValue = -0.05f,
                        animationSpec = spring(stiffness = 180f, dampingRatio = 0.45f)
                    )
                    jelly.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(stiffness = 140f, dampingRatio = 0.42f)
                    )
                }
                moveJob.join()
            } else {
                lensPos.snapTo(target)
                launch {
                    lift.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 240)
                    )
                }
                launch {
                    jelly.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(stiffness = 140f, dampingRatio = 0.42f)
                    )
                }
            }
        }
    }

    // 连续无阶跃视差：不依赖离散 previewIndex，彻底消除跨中线震动瞬间的闪烁位移
    val dragLagParallax = if (isDragging) {
        ((dragTargetSlot - lensPos.value) * maxParallaxPx * 1.1f)
            .coerceIn(-maxParallaxPx, maxParallaxPx)
    } else {
        0f
    }
    val overdragParallax = (overdragPx.value * 0.25f).coerceIn(-maxParallaxPx, maxParallaxPx)
    val smoothParallaxPx by animateFloatAsState(
        targetValue = (dragLagParallax + overdragParallax).coerceIn(-maxParallaxPx, maxParallaxPx),
        animationSpec = spring(stiffness = 420f, dampingRatio = 0.85f),
        label = "nav_parallax"
    )

    // 计算当前实时透镜矩形（坐标系为底栏外层 Box 左上角，允许向外超出边界）
    val currentLift = lift.value.coerceIn(0f, 1f)
    val currentJelly = jelly.value.coerceIn(-0.15f, 0.20f)
    val growth = lensGrowthPx * currentLift
    val centerPosX = innerPaddingPx + (lensPos.value + 0.5f) * slotWidthPx
    val centerPosY = barHeightPx * 0.5f

    val rawLensW = slotWidthPx + growth * 2f
    val rawLensH = baseLensHeightPx + growth * 2f
    val lensW = (rawLensW * (1f + currentJelly)).coerceAtLeast(slotWidthPx * 0.75f)
    val lensH = (rawLensH * (1f - currentJelly * 1.35f)).coerceAtLeast(baseLensHeightPx * 0.72f)

    val lensLeft = centerPosX - lensW * 0.5f
    val lensTop = centerPosY - lensH * 0.5f
    val lensRect = Rect(lensLeft, lensTop, lensLeft + lensW, lensTop + lensH)
    val lensCornerRadius = minOf(lensW, lensH) * 0.5f
    val lensPath = remember(lensLeft, lensTop, lensW, lensH) {
        Path().apply {
            addRoundRect(
                RoundRect(
                    rect = lensRect,
                    cornerRadius = CornerRadius(lensCornerRadius, lensCornerRadius)
                )
            )
        }
    }

    // 整条底栏按压微膨胀 + 超界橡皮筋拉伸变形
    val pullRatio = (overdragPx.value / maxOverdragPx).coerceIn(-1f, 1f)
    val barScaleX = 1f + 0.032f * swell.value + abs(pullRatio) * 0.055f
    val barScaleY = 1f + 0.032f * swell.value - abs(pullRatio) * 0.028f
    val barTranslateX = overdragPx.value

    val plusInteraction = remember { MutableInteractionSource() }
    val isPlusPressed by plusInteraction.collectIsPressedAsState()
    val plusScale by animateFloatAsState(
        targetValue = if (isPlusPressed) 0.92f else 1f,
        animationSpec = spring(stiffness = 600f),
        label = "craft_plus_scale"
    )

    val pillShadowColor = if (palette.isDark) Color.Black.copy(alpha = 0.42f) else Color(0x220F172A)

    // 缓存静止态底座 RenderEffect，避免列表滚动时每帧重建 AGSL Effect
    val restingPillEffect = remember(pillShader, pillWidthPx, barHeightPx, densityPx, palette.isDark, glowRadiusPx) {
        if (pillShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pillShader.setFloatUniform("uSize", pillWidthPx, barHeightPx)
            pillShader.setFloatUniform("uDensity", densityPx)
            pillShader.setFloatUniform("uIsDark", if (palette.isDark) 1f else 0f)
            pillShader.setFloatUniform("uGlow", pillWidthPx * 0.5f, barHeightPx * 0.5f, 0f, glowRadiusPx)
            LiquidGlassShaders.createRuntimeShaderEffect(pillShader)
        } else {
            null
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 左侧紧凑液态玻璃胶囊（外层绝不 clip，允许透明水滴透镜上下左右立体浮出）
        Box(
            modifier = Modifier
                .width(pillWidthDp)
                .height(barHeightDp)
                .graphicsLayer {
                    scaleX = barScaleX
                    scaleY = barScaleY
                    translationX = barTranslateX
                }
                .pointerInput(CraftNavSlots.size) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)

                        fun xToRawSlot(x: Float): Float =
                            (x - innerPaddingPx - slotWidthPx * 0.5f) / slotWidthPx

                        var finalIdx = currentSelectedTab
                        var totalDragPx = 0f
                        var prevX = down.position.x

                        try {
                            glowX = down.position.x.coerceIn(0f, pillWidthPx)
                            glowY = down.position.y.coerceIn(0f, barHeightPx)

                            val downRawSlot = xToRawSlot(down.position.x)
                            val downClamped = downRawSlot.coerceIn(0f, CraftNavSlots.lastIndex.toFloat())
                            previewIndex = downClamped.roundToInt()
                            dragTargetSlot = downClamped
                            dragOverdragPx = 0f
                            isDragging = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                            var currentPointer = down.id

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == currentPointer }
                                    ?: event.changes.firstOrNull()
                                    ?: break
                                currentPointer = change.id
                                if (!change.pressed) break
                                change.consume()

                                val curX = change.position.x
                                totalDragPx += abs(curX - prevX)
                                prevX = curX
                                velocityTracker.addPosition(change.uptimeMillis, change.position)

                                glowX = curX.coerceIn(0f, pillWidthPx)
                                glowY = change.position.y.coerceIn(0f, barHeightPx)

                                val rawSlot = xToRawSlot(curX)
                                val clamped = rawSlot.coerceIn(0f, CraftNavSlots.lastIndex.toFloat())
                                val overshoot = when {
                                    rawSlot < 0f -> rawSlot * slotWidthPx
                                    rawSlot > CraftNavSlots.lastIndex -> (rawSlot - CraftNavSlots.lastIndex) * slotWidthPx
                                    else -> 0f
                                }
                                dragTargetSlot = clamped
                                dragOverdragPx = rubberBand(overshoot, maxOverdragPx)

                                val newIdx = clamped.roundToInt().coerceIn(0, CraftNavSlots.lastIndex)
                                if (newIdx != previewIndex) {
                                    previewIndex = newIdx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }

                            // 松手：计算甩动预测（向前 100ms，最多顺势跨 1 格）
                            val velPxPerSec = velocityTracker.calculateVelocity().x
                            val projectedSlot = xToRawSlot(prevX + velPxPerSec * 0.10f)
                                .coerceIn(0f, CraftNavSlots.lastIndex.toFloat())
                            finalIdx = if (totalDragPx > 12f) {
                                val projectedIdx = projectedSlot.roundToInt()
                                projectedIdx.coerceIn(
                                    (previewIndex - 1).coerceAtLeast(0),
                                    (previewIndex + 1).coerceAtMost(CraftNavSlots.lastIndex)
                                )
                            } else {
                                previewIndex
                            }
                        } finally {
                            dragOverdragPx = 0f
                            isDragging = false
                            settleSeq++
                        }

                        currentOnSelectTab(finalIdx)
                    }
                }
        ) {
            // ================= Layer 0：玻璃胶囊底座（独立层，避免 RenderEffect 覆盖 hazeEffect） =================
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f)
                    .shadow(
                        elevation = if (liquidGlassEnabled) 14.dp else 8.dp,
                        shape = CircleShape,
                        ambientColor = pillShadowColor,
                        spotColor = pillShadowColor
                    )
                    .graphicsLayer {
                        if (liquidGlassEnabled && pillShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val currentGlow = glowStrength.value
                            if (currentGlow <= 0.001f) {
                                renderEffect = restingPillEffect
                            } else {
                                pillShader.setFloatUniform("uSize", pillWidthPx, barHeightPx)
                                pillShader.setFloatUniform("uDensity", densityPx)
                                pillShader.setFloatUniform("uIsDark", if (palette.isDark) 1f else 0f)
                                pillShader.setFloatUniform("uGlow", glowX, glowY, currentGlow, glowRadiusPx)
                                renderEffect = LiquidGlassShaders.createRuntimeShaderEffect(pillShader)
                            }
                        } else {
                            renderEffect = null
                        }
                    }
            ) {
                if (liquidGlassEnabled) {
                    val pillHazeStyle = if (palette.isDark) {
                        HazeStyle(
                            backgroundColor = Color(0xFF24242A),
                            tint = HazeTint(Color(0x8A24242A)),
                            blurRadius = 15.dp,
                            noiseFactor = 0.015f
                        )
                    } else {
                        HazeStyle(
                            backgroundColor = Color(0xFFF6F7FB),
                            tint = HazeTint(Color(0x8CFFFFFF)),
                            blurRadius = 15.dp,
                            noiseFactor = 0.012f
                        )
                    }
                    val fallbackRim = if (palette.isDark) {
                        Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.08f))
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.92f), Color(0x160F172A))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (pillShader == null) {
                                    Modifier.clip(CircleShape)
                                } else {
                                    Modifier
                                }
                            )
                            .hazeEffect(state = hazeState, style = pillHazeStyle)
                            .then(
                                if (pillShader == null) {
                                    Modifier.border(0.8.dp, fallbackRim, CircleShape)
                                } else {
                                    Modifier
                                }
                            )
                    )
                } else {
                    val solidBg = if (palette.isDark) Color(0xF726262B) else Color(0xF7FFFFFF)
                    val borderColor = if (palette.isDark) Color.White.copy(alpha = 0.12f) else Color(0x160F172A)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(solidBg)
                            .border(0.6.dp, borderColor, CircleShape)
                    )
                }
            }

            // ================= Layer 1：静止态柔和底衬（玻璃模式下抬升时淡出） =================
            val platterAlpha = if (liquidGlassEnabled) 1f - currentLift else 1f
            if (platterAlpha > 0.01f) {
                val platterColor = if (palette.isDark) {
                    Color.White.copy(alpha = 0.13f * platterAlpha)
                } else {
                    Color(0xFFE5ECF6).copy(alpha = 0.90f * platterAlpha)
                }
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = lensRect.left.roundToInt(),
                                y = lensRect.top.roundToInt()
                            )
                        }
                        .size(
                            width = with(density) { lensRect.width.toDp() },
                            height = with(density) { lensRect.height.toDp() }
                        )
                        .zIndex(1f)
                        .clip(CircleShape)
                        .background(platterColor)
                )
            }

            // ================= Layer 2：外层未选中单色图标（抠除 lensRect，确保无缝衔接零重影） =================
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPaddingDp)
                    .zIndex(2f)
                    .drawWithContent {
                        // lensPath 使用外层 Box 坐标，此处已平移 innerPaddingPx
                        val shiftedPath = Path().apply {
                            addPath(lensPath, Offset(-innerPaddingPx, -innerPaddingPx))
                        }
                        clipPath(shiftedPath, clipOp = ClipOp.Difference) {
                            this@drawWithContent.drawContent()
                        }
                    }
            ) {
                CraftNavSlots.forEach { slot ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = slot.icon,
                            contentDescription = slot.contentDescription,
                            tint = palette.navInactive,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    translationX = smoothParallaxPx
                                }
                        )
                    }
                }
            }

            // ================= Layer 3：浮起的透明玻璃水滴壳（可超出底栏上下左右边框） =================
            if (liquidGlassEnabled && currentLift > 0.01f) {
                val lensWidthDp = with(density) { lensRect.width.toDp() }
                val lensHeightDp = with(density) { lensRect.height.toDp() }

                // 柔软外投影层（单独一层，避免被 shader 裁切）
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = lensRect.left.roundToInt(),
                                y = (lensRect.top + with(density) { (6.dp * currentLift).toPx() }).roundToInt()
                            )
                        }
                        .size(width = lensWidthDp, height = lensHeightDp)
                        .zIndex(2.8f)
                        .graphicsLayer {
                            alpha = currentLift
                        }
                        .shadow(
                            elevation = (10f * currentLift).dp,
                            shape = CircleShape,
                            ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.34f else 0.14f),
                            spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.42f else 0.18f)
                        )
                )

                // 外凸玻璃壳层（内层轻量 Haze 采样，外层套用 RAISED_LENS_AGSL）
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = lensRect.left.roundToInt(),
                                y = lensRect.top.roundToInt()
                            )
                        }
                        .size(width = lensWidthDp, height = lensHeightDp)
                        .zIndex(3f)
                        .graphicsLayer {
                            if (raisedLensShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                raisedLensShader.setFloatUniform("uSize", lensRect.width, lensRect.height)
                                raisedLensShader.setFloatUniform("uDensity", densityPx)
                                raisedLensShader.setFloatUniform("uLift", currentLift)
                                raisedLensShader.setFloatUniform("uIsDark", if (palette.isDark) 1f else 0f)
                                renderEffect = LiquidGlassShaders.createRuntimeShaderEffect(raisedLensShader)
                            } else {
                                renderEffect = null
                            }
                        }
                ) {
                    val lensHazeStyle = if (palette.isDark) {
                        HazeStyle(
                            backgroundColor = Color(0xFF24242A),
                            tint = HazeTint(Color(0x6B24242A)),
                            blurRadius = 10.dp,
                            noiseFactor = 0f
                        )
                    } else {
                        HazeStyle(
                            backgroundColor = Color(0xFFF6F7FB),
                            tint = HazeTint(Color(0x70FFFFFF)),
                            blurRadius = 10.dp,
                            noiseFactor = 0f
                        )
                    }
                    val fallbackLensRim = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = (if (palette.isDark) 0.44f else 0.88f) * currentLift),
                            Color.Transparent,
                            Color.White.copy(alpha = (if (palette.isDark) 0.30f else 0.72f) * currentLift)
                        )
                    )
                    // 注意：AGSL 激活时禁止提前 clip(CircleShape)，交由 RAISED_LENS_AGSL 末尾 SDF outerAlpha 裁剪，
                    // 防止向外折射采样踩到圆外 (0,0,0,0) 透明区引发异常边缘光晕。
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (raisedLensShader == null) {
                                    Modifier.clip(CircleShape)
                                } else {
                                    Modifier
                                }
                            )
                            .hazeEffect(state = hazeState, style = lensHazeStyle)
                            .then(
                                if (raisedLensShader == null) {
                                    Modifier.border(1.dp, fallbackLensRim, CircleShape)
                                } else {
                                    Modifier
                                }
                            )
                    )
                }
            }

            // ================= Layer 4：透镜内放大高亮图标（套用 LENS_CONTENT_AGSL 真实弧面折射色散） =================
            val lensWidthDp = with(density) { lensRect.width.toDp() }
            val lensHeightDp = with(density) { lensRect.height.toDp() }
            val iconMagnify = 1f + 0.16f * currentLift

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = lensRect.left.roundToInt(),
                            y = lensRect.top.roundToInt()
                        )
                    }
                    .size(width = lensWidthDp, height = lensHeightDp)
                    .zIndex(4f)
                    .graphicsLayer {
                        if (liquidGlassEnabled && currentLift > 0.01f && lensContentShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            lensContentShader.setFloatUniform("uSize", lensRect.width, lensRect.height)
                            lensContentShader.setFloatUniform("uDensity", densityPx)
                            lensContentShader.setFloatUniform("uLift", currentLift)
                            renderEffect = LiquidGlassShaders.createRuntimeShaderEffect(lensContentShader)
                        } else {
                            renderEffect = null
                        }
                    }
                    .clip(CircleShape)
            ) {
                Row(
                    modifier = Modifier
                        .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                        .offset {
                            IntOffset(
                                x = (-lensRect.left).roundToInt(),
                                y = (-lensRect.top).roundToInt()
                            )
                        }
                        .size(width = pillWidthDp, height = barHeightDp)
                        .padding(innerPaddingDp)
                ) {
                    CraftNavSlots.forEach { slot ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = slot.icon,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        scaleX = iconMagnify
                                        scaleY = iconMagnify
                                        translationX = smoothParallaxPx
                                    }
                            )
                        }
                    }
                }
            }
        }

        // 右侧单层极简高反差实心圆形 + 按钮（光学微调为 46dp，视觉上与 52dp 半透明导航胶囊等高）
        Box(
            modifier = Modifier
                .size(46.dp)
                .scale(plusScale)
                .shadow(
                    elevation = if (palette.isDark) 6.dp else 8.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.18f),
                    spotColor = Color.Black.copy(alpha = 0.22f)
                )
                .clip(CircleShape)
                .background(palette.coreBg)
                .clickable(
                    interactionSource = plusInteraction,
                    indication = null,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onQuickCapture()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "新增记录",
                tint = palette.coreFg,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * 文档多选模式底部浮动操作胶囊：
 * 与 CraftBottomNavBar 左侧导航胶囊保持完全一致的尺寸（212dp × 52dp）与液态玻璃材质，
 * 3 个等宽槽位分别对应：复制（标题/ID）、置顶/取消置顶、删除。
 */
@Composable
fun CraftDocsActionBar(
    selectedCount: Int,
    allPinned: Boolean,
    hazeState: HazeState,
    liquidGlassEnabled: Boolean,
    onCopyTitle: () -> Unit,
    onCopyId: () -> Unit,
    onCopyTitleAndId: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = CraftTheme.palette
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    var showCopyMenu by remember { mutableStateOf(false) }

    val isApi33 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val pillShader = if (liquidGlassEnabled && isApi33) {
        rememberLiquidGlassShader(LiquidGlassShaders.PILL_GLASS_AGSL)
    } else null

    val pillWidthDp = 212.dp
    val barHeightDp = 52.dp
    val innerPaddingDp = 4.dp
    val densityPx = density.density
    val pillWidthPx = with(density) { pillWidthDp.toPx() }
    val barHeightPx = with(density) { barHeightDp.toPx() }
    val glowRadiusPx = with(density) { 32.dp.toPx() }
    val pillShadowColor = if (palette.isDark) Color.Black.copy(alpha = 0.42f) else Color(0x220F172A)

    val restingPillEffect = remember(pillShader, pillWidthPx, barHeightPx, densityPx, palette.isDark, glowRadiusPx) {
        if (pillShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pillShader.setFloatUniform("uSize", pillWidthPx, barHeightPx)
            pillShader.setFloatUniform("uDensity", densityPx)
            pillShader.setFloatUniform("uIsDark", if (palette.isDark) 1f else 0f)
            pillShader.setFloatUniform("uGlow", pillWidthPx * 0.5f, barHeightPx * 0.5f, 0f, glowRadiusPx)
            LiquidGlassShaders.createRuntimeShaderEffect(pillShader)
        } else {
            null
        }
    }

    val currentOnCopyTitle by rememberUpdatedState(onCopyTitle)
    val currentOnCopyId by rememberUpdatedState(onCopyId)
    val currentOnCopyTitleAndId by rememberUpdatedState(onCopyTitleAndId)
    val currentOnTogglePin by rememberUpdatedState(onTogglePin)
    val currentOnDelete by rememberUpdatedState(onDelete)

    val enabled = selectedCount > 0

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .width(pillWidthDp)
                .height(barHeightDp)
        ) {
            // 玻璃胶囊底座（与 CraftBottomNavBar Layer 0 一致）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f)
                    .shadow(
                        elevation = if (liquidGlassEnabled) 14.dp else 8.dp,
                        shape = CircleShape,
                        ambientColor = pillShadowColor,
                        spotColor = pillShadowColor
                    )
                    .graphicsLayer {
                        renderEffect = if (liquidGlassEnabled && pillShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            restingPillEffect
                        } else {
                            null
                        }
                    }
            ) {
                if (liquidGlassEnabled) {
                    val pillHazeStyle = if (palette.isDark) {
                        HazeStyle(
                            backgroundColor = Color(0xFF24242A),
                            tint = HazeTint(Color(0x8A24242A)),
                            blurRadius = 15.dp,
                            noiseFactor = 0.015f
                        )
                    } else {
                        HazeStyle(
                            backgroundColor = Color(0xFFF6F7FB),
                            tint = HazeTint(Color(0x8CFFFFFF)),
                            blurRadius = 15.dp,
                            noiseFactor = 0.012f
                        )
                    }
                    val fallbackRim = if (palette.isDark) {
                        Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.08f))
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.92f), Color(0x160F172A))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (pillShader == null) Modifier.clip(CircleShape) else Modifier)
                            .hazeEffect(state = hazeState, style = pillHazeStyle)
                            .then(if (pillShader == null) Modifier.border(0.8.dp, fallbackRim, CircleShape) else Modifier)
                    )
                } else {
                    val solidBg = if (palette.isDark) Color(0xF726262B) else Color(0xF7FFFFFF)
                    val borderColor = if (palette.isDark) Color.White.copy(alpha = 0.12f) else Color(0x160F172A)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(solidBg)
                            .border(0.6.dp, borderColor, CircleShape)
                    )
                }
            }

            // 3 个等宽操作槽位
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPaddingDp)
                    .zIndex(2f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. 复制（标题 / ID / 标题+ID）
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(enabled = enabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showCopyMenu = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = "复制",
                        tint = if (enabled) palette.textPrimary else palette.textMuted,
                        modifier = Modifier.size(22.dp)
                    )

                    DropdownMenu(
                        expanded = showCopyMenu,
                        onDismissRequest = { showCopyMenu = false },
                        containerColor = palette.paper,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "复制标题",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary
                                )
                            },
                            onClick = {
                                showCopyMenu = false
                                currentOnCopyTitle()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "复制文档 ID",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary
                                )
                            },
                            onClick = {
                                showCopyMenu = false
                                currentOnCopyId()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "复制标题 + ID",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary
                                )
                            },
                            onClick = {
                                showCopyMenu = false
                                currentOnCopyTitleAndId()
                            }
                        )
                    }
                }

                // 2. 置顶 / 取消置顶
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(enabled = enabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnTogglePin()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (allPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (allPinned) "取消置顶" else "置顶",
                        tint = when {
                            !enabled -> palette.textMuted
                            allPinned -> palette.accent
                            else -> palette.textPrimary
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }

                // 3. 删除
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(enabled = enabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentOnDelete()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "删除",
                        tint = if (enabled) palette.error else palette.textMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
