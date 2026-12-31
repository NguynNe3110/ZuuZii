package com.uzuu.shipgoal.presentation.components

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import com.uzuu.shipgoal.domain.model.Horizon
import com.uzuu.shipgoal.presentation.theme.*
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.aspectRatio
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToLong
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uzuu.shipgoal.domain.model.GoalMetrics
import com.uzuu.shipgoal.domain.model.formatShortK
import com.uzuu.shipgoal.domain.model.formatVnd
import com.uzuu.shipgoal.presentation.theme.ShipColors
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val EaseOutExpo = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val Milestones = listOf(0.25f, 0.50f, 0.75f, 1.00f)

// Keep the real Long at rest, including amounts above the Int range. When a
// second order arrives mid-transition, resume from the number already shown.
@Composable
internal fun animatedAmount(value: Long, fromZero: Boolean = false): Long {
    var displayed by remember { mutableLongStateOf(if (fromZero) 0L else value) }
    LaunchedEffect(value) {
        val start = displayed
        if (value != start) {
            animate(0f, 1f, animationSpec = tween(380, easing = EaseOutExpo)) { fraction, _ ->
                displayed = start + ((value - start) * fraction.toDouble()).roundToLong()
            }
            displayed = value
        }
    }
    return displayed
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HeroGaugeCard(
    metrics: GoalMetrics,
    impactTrigger: Int,
    onJumpWeekExpenses: () -> Unit,
    onEarnedTargetPositioned: (Offset) -> Unit,
    modifier: Modifier = Modifier,
    onJumpHorizon: ((Horizon) -> Unit)? = null,
    onProgress: () -> Unit,
    celebration: Int = 0
) {
    val colors = ShipColors
    val haptic = LocalHapticFeedback.current
    val jump by rememberUpdatedState(onJumpHorizon)
    val periods = metrics.contributions.keys.toList()
    val shares = metrics.contributions.values.toList()
    val total = shares.sum()
    val segments = shares.map { if (total == 0L) 0f else 240f * it / total }
    val segmentColors = listOf(colors.Amber, colors.Sky, colors.Violet, colors.Primary, colors.Danger)
    val targetFraction = if (metrics.dailyTarget > 0L) {
        (metrics.earned.toFloat() / metrics.dailyTarget.toFloat()).coerceIn(0f, 1f)
    } else {
        if (metrics.earned > 0L) 1f else 0f
    }

    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 520, easing = EaseOutExpo),
        label = "gauge_fraction"
    )
    val animatedPct by animateIntAsState(
        targetValue = metrics.pct,
        animationSpec = tween(durationMillis = 420, easing = EaseOutExpo),
        label = "gauge_pct"
    )
    val animatedEarned = animatedAmount(metrics.earned)
    val animatedTarget = animatedAmount(metrics.dailyTarget)

    var previousFraction by remember { mutableFloatStateOf(targetFraction) }
    var previousCelebration by remember { mutableIntStateOf(celebration) }
    val celebrationProgress = remember { Animatable(0f) }
    val impactScale = remember { Animatable(1f) }
    val earnedPopScale = remember { Animatable(1f) }

    LaunchedEffect(targetFraction) {
        val crossedMilestone = Milestones.any { m -> previousFraction < m && targetFraction >= m }
        if (crossedMilestone) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        previousFraction = targetFraction
    }

    LaunchedEffect(celebration) {
        if (previousCelebration != celebration && metrics.isComplete) {
            celebrationProgress.snapTo(0f)
            celebrationProgress.animateTo(1f, tween(durationMillis = 720, easing = EaseOutExpo))
        }
        previousCelebration = celebration
    }

    LaunchedEffect(impactTrigger) {
        if (impactTrigger > 0) {
            launch {
                impactScale.snapTo(1f)
                impactScale.animateTo(1.032f, tween(150, easing = FastOutSlowInEasing))
                impactScale.animateTo(1f, tween(270, easing = EaseOutExpo))
            }
            launch {
                earnedPopScale.snapTo(1f)
                earnedPopScale.animateTo(1.09f, tween(120, easing = FastOutSlowInEasing))
                earnedPopScale.animateTo(1f, tween(220, easing = EaseOutExpo))
            }
        }
    }

    val tierColors = listOf(colors.ArcStart, colors.ArcMiddle, colors.ArcEnd)
    val glowColor = colors.ArcMiddle

    val badgeFg = when {
        metrics.isComplete -> colors.Primary
        metrics.orderCount == 0 -> colors.TextMuted
        else -> colors.Amber
    }
    val badgeText = when {
        metrics.dailyTarget == 0L -> "Chưa đặt mục tiêu"
        metrics.isComplete && metrics.surplus == 0L -> "Đã đạt mục tiêu"
        metrics.isComplete -> "Vượt chỉ tiêu +${formatVnd(metrics.surplus)}"
        metrics.orderCount == 0 -> "Chờ đơn mở hàng"
        else -> "Còn thiếu ${formatVnd(metrics.remaining)}"
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth().padding(start = 14.dp, top = 14.dp, end = 14.dp)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Row(Modifier.background(colors.Surface, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (metrics.isComplete) Symbol(Glyph.Check, 13.dp, badgeFg)
                else Box(Modifier.size(7.dp).background(badgeFg, CircleShape))
                Label(badgeText, 12, FontWeight.SemiBold, badgeFg)
            }
            val shape = if (colors.Detailed) colors.compact else RoundedCornerShape(50)
            Surface(shape = shape, color = if (colors.Detailed) colors.SurfaceElevated else colors.Surface,
                border = BorderStroke(1.dp, if (colors.Detailed) colors.Faint else colors.BorderStrong),
                modifier = Modifier.clip(shape).clickable(onClick = onJumpWeekExpenses).heightIn(min = 36.dp)) {
                Box(Modifier.padding(horizontal = 11.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                    Text(buildAnnotatedString {
                        append("Tuần tới: ")
                        withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(formatShortK(metrics.weekRaw)) }
                    }, color = if (colors.Detailed) colors.Text else colors.TextMuted, fontSize = 12.sp,
                        lineHeight = 17.4.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .widthIn(max = 268.dp).fillMaxWidth().aspectRatio(268f / 199.7f)
                .pointerInput(periods, segments) {
                    detectTapGestures { point ->
                        val x = point.x - size.width / 2f
                        val y = point.y - size.height * .6505f
                        val outerRadius = size.width * (120f / 260f)
                        if (kotlin.math.abs(hypot(x, y) - outerRadius) > 16.dp.toPx()) {
                            return@detectTapGestures
                        }
                        var angle = ((atan2(y, x) * 180 / PI - 150 + 360) % 360).toFloat()
                        for ((index, span) in segments.withIndex()) {
                            if (span > 0f && angle <= span) {
                                jump?.invoke(periods[index])
                                break
                            }
                            angle -= span
                        }
                    }
                }
                .graphicsLayer {
                    scaleX = impactScale.value
                    scaleY = impactScale.value
                }
                .semantics {
                    contentDescription = "Đã hoàn thành ${metrics.pct} phần trăm mục tiêu"
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val outerRadius = size.width * (120f / 260f)
                val radius = outerRadius * .80f
                val strokePx = radius * (14f / 96f)
                val center = Offset(size.width / 2f, size.height * .6505f)
                val topLeft = Offset(center.x - radius, center.y - radius)
                val arcSize = Size(radius * 2f, radius * 2f)
                val startAngle = 150f
                val totalSweep = 240f
                val activeSweep = totalSweep * animatedFraction

                // The outer ring shows the daily contribution of each planning period.
                var cursor = startAngle
                segments.forEachIndexed { index, span ->
                    if (span > 0f) {
                        val gap = minOf(span / 4f, 2.04f)
                        drawArc(
                            color = segmentColors[index % segmentColors.size],
                            startAngle = cursor + gap / 2f,
                            sweepAngle = span - gap,
                            useCenter = false,
                            topLeft = Offset(center.x - outerRadius, center.y - outerRadius),
                            size = Size(outerRadius * 2f, outerRadius * 2f),
                            style = Stroke(width = radius * (5f / 96f))
                        )
                    }
                    cursor += span
                }
                for (step in 0..40) {
                    val angle = (startAngle + step * 6) * PI / 180
                    val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                    drawLine(
                        colors.TextMuted.copy(alpha = .48f),
                        center + direction * (outerRadius - 9.dp.toPx()),
                        center + direction * (outerRadius - 6.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                val tickInnerR = radius - 20.dp.toPx()
                val tickOuterR = radius - 13.dp.toPx()
                Milestones.forEach { m ->
                    val angleRad = ((-210f + totalSweep * m) * PI / 180.0)
                    val cosA = cos(angleRad).toFloat()
                    val sinA = sin(angleRad).toFloat()
                    val reached = animatedFraction >= m
                    drawLine(
                        color = if (reached) colors.Primary else colors.TextMuted.copy(alpha = .40f),
                        start = Offset(center.x + tickInnerR * cosA, center.y + tickInnerR * sinA),
                        end = Offset(center.x + tickOuterR * cosA, center.y + tickOuterR * sinA),
                        strokeWidth = if (reached) 2.5.dp.toPx() else 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                drawArc(
                    color = if (colors.IsDark) colors.Surface.mix(colors.TextMuted, .18f) else colors.Surface.mix(colors.Text, .12f),
                    startAngle = startAngle,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                if (activeSweep > 0.5f) {
                    // Soft falloff from the painted stroke, without an opaque second rim.
                    for (layer in 1..5) {
                        drawArc(glowColor.copy(alpha = if (colors.IsDark) .038f else .023f),
                            startAngle, activeSweep, false, topLeft, arcSize,
                            style = Stroke(strokePx + layer * 4.dp.toPx(), cap = StrokeCap.Round))
                    }
                    drawArc(
                        brush = Brush.linearGradient(
                            0f to tierColors[0], .55f to tierColors[1], 1f to tierColors[2],
                            start = Offset(center.x - radius, center.y + radius * 0.5f),
                            end = Offset(center.x + radius, center.y - radius)
                        ),
                        startAngle = startAngle,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }

                val tipAngleDeg = 150f + activeSweep
                val tipRad = tipAngleDeg * PI / 180.0
                val tipPos = Offset(
                    x = center.x + radius * cos(tipRad).toFloat(),
                    y = center.y + radius * sin(tipRad).toFloat()
                )
                drawCircle(
                    color = colors.Primary,
                    radius = 6.5.dp.toPx(),
                    center = tipPos
                )
                drawCircle(
                    color = if (colors.IsDark) colors.Text else Color.White,
                    radius = 4.8.dp.toPx(),
                    center = tipPos
                )

                val cel = celebrationProgress.value
                if (cel in 0.001f..0.999f) {
                    val ringRadius = radius * (0.55f + 0.83f * cel)
                    drawCircle(
                        color = colors.Primary.copy(alpha = (1f - cel) * 0.9f),
                        radius = ringRadius,
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    val sparkPalette = listOf(
                        colors.Primary,
                        colors.Sky,
                        colors.Amber,
                        colors.PrimaryBright
                    )
                    for (i in 0 until 16) {
                        val angle = (i / 16.0) * PI * 2.0 + if (i % 2 == 1) 0.14 else -0.08
                        val dist = (76f + (i % 4) * 18f).dp.toPx() * cel
                        val sx = center.x + cos(angle).toFloat() * dist
                        val sy = center.y + sin(angle).toFloat() * dist
                        drawCircle(
                            color = sparkPalette[i % sparkPalette.size].copy(alpha = 1f - cel),
                            radius = (3.5f * (1f - cel * 0.75f)).dp.toPx(),
                            center = Offset(sx, sy)
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .padding(top = 22.dp)
                    .fillMaxWidth(.65f)
            ) {
                Text(
                    text = "${if (metrics.isComplete) animatedPct else animatedPct.coerceAtMost(99)}% hoàn thành",
                    color = colors.TextMuted,
                    maxLines = 1,
                    fontSize = 13.sp, fontFamily = ShipMono, lineHeight = 18.85.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 0.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                BasicText(
                    text = formatVnd(animatedEarned),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 32.sp, stepSize = 1.sp),
                    style = TextStyle(
                        color = colors.Income,
                        fontFamily = ShipFont, fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-.96).sp, lineHeight = 38.sp,
                        textAlign = TextAlign.Center
                    ),
                    modifier = Modifier
                        .clickable(onClickLabel = "Xem lịch sử mục tiêu", onClick = onProgress)
                        .graphicsLayer {
                            scaleX = earnedPopScale.value
                            scaleY = earnedPopScale.value
                        }
                        .onGloballyPositioned { coords ->
                            val pos = coords.positionInRoot()
                            onEarnedTargetPositioned(
                                Offset(
                                    pos.x + coords.size.width / 2f,
                                    pos.y + coords.size.height / 2f
                                )
                            )
                        }
                )
                Spacer(modifier = Modifier.height(2.dp))
                BasicText(
                    text = buildAnnotatedString {
                        append("Mục tiêu: ")
                        withStyle(SpanStyle(color = colors.Text, fontWeight = FontWeight.Bold)) {
                            append(formatVnd(animatedTarget))
                        }
                    },
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.sp, stepSize = 1.sp),
                    style = TextStyle(color = colors.TextMuted, fontFamily = ShipFont, lineHeight = 18.85.sp)
                )
            }
        }
    }
}
