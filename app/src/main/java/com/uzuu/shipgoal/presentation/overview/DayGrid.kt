package com.uzuu.shipgoal.presentation.overview

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uzuu.shipgoal.presentation.components.Label
import com.uzuu.shipgoal.presentation.components.moneyLabel
import com.uzuu.shipgoal.presentation.theme.*
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.sqrt

private val weekdays = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

// Keep the metric hue while changing only lightness and chroma in daylight.
internal fun calendarColors(tone: Color, c: ShipColorScheme): List<Color> {
    if (c.IsDark) return listOf(0f, .17f, .64f, .75f, 1f).map { c.SurfaceElevated.mix(tone, it) }
    val lab = tone.convert(ColorSpaces.Oklab)
    val chroma = sqrt(lab.green * lab.green + lab.blue * lab.blue).coerceAtLeast(.0001f)
    fun bin(lightness: Float, saturation: Float): Color =
        Color(lightness, lab.green / chroma * saturation, lab.blue / chroma * saturation,
            1f, ColorSpaces.Oklab).convert(ColorSpaces.Srgb)
    return listOf(c.SurfaceElevated, bin(.91f,.06f), bin(.79f,.11f), bin(.515f,.14f), bin(.37f,.115f))
}

internal fun calendarInk(fill: Color, c: ShipColorScheme): Color {
    val bg = fill.luminance()
    fun contrast(candidate: Color): Float {
        val fg = candidate.luminance()
        return (maxOf(fg, bg) + .05f) / (minOf(fg, bg) + .05f)
    }
    return when {
        contrast(c.Text) >= 4.5f -> c.Text
        contrast(c.Bg) >= 4.5f -> c.Bg
        bg > .179f -> Color.Black
        else -> Color.White
    }
}

@Composable
internal fun DayGrid(
    state: OverviewUiState, palette: List<Color>, tone: Color, modifier: Modifier,
    onSelect: (LocalDate) -> Unit
) {
    val monday = state.start.minusDays(state.start.dayOfWeek.value - 1L)
    val weeks = (ChronoUnit.DAYS.between(monday, state.endExclusive).toInt() + 6) / 7
    val wave = remember(state.start, state.annual, state.metric) { Animatable(0f) }
    LaunchedEffect(wave) { wave.animateTo(1f, tween(500, easing = LinearEasing)) }
    val grid: @Composable (LocalDate, Modifier) -> Unit = { day, bounds ->
        if (day < state.start || day >= state.endExclusive) Spacer(bounds)
        else {
            val amount = state.report.amounts[day] ?: 0L
            val level = if (amount > 0) ceil(amount * 4.0 / state.report.peak).toInt().coerceIn(1, 4) else 0
            CalendarCell(day, state.annual, day == state.selected, day <= state.today,
                palette[level], state.metric.format(amount), bounds, onSelect)
        }
    }
    if (state.annual) {
        AnnualGrid(monday, weeks, state.selected, tone, wave, modifier, grid)
    } else {
        Column(modifier) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                weekdays.forEach { day ->
                    Label(day, 12, color = ShipColors.TextMuted, modifier = Modifier.weight(1f),
                        align = TextAlign.Center)
                }
            }
            repeat(weeks) { week ->
                Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(7) { column ->
                        val date = monday.plusDays(week * 7L + column)
                        val index = date.dayOfMonth - 1
                        val delay = index % 7 * 16 + index / 7 * 26
                        grid(date, Modifier.weight(1f).aspectRatio(1f).graphicsLayer {
                            val p = EaseOutCubic.transform(((wave.value * 500f - delay) / 300f).coerceIn(0f, 1f))
                            alpha = .1f + .9f * p
                            scaleX = .78f + .22f * p
                            scaleY = scaleX
                        })
                    }
                }
            }
            DayPointer(tone) { width ->
                val gap = 5.dp.toPx()
                (width + gap) * (state.selected.dayOfWeek.value - .5f) / 7f - gap / 2f
            }
        }
    }
}

@Composable
private fun CalendarCell(
    day: LocalDate, annual: Boolean, active: Boolean, enabled: Boolean, fill: Color, amount: String,
    modifier: Modifier, onSelect: (LocalDate) -> Unit
) {
    val c = ShipColors
    val shape = when {
        annual -> RoundedCornerShape(4.dp)
        c.Detailed -> c.compact
        else -> RoundedCornerShape(6.dp)
    }
    val border = when {
        active -> Modifier.border(2.dp, c.Text, shape)
        c.Detailed -> Modifier.border(1.dp, c.Faint, shape)
        else -> Modifier
    }
    val bounce = remember { Animatable(1f) }
    LaunchedEffect(active) {
        if (active) {
            bounce.snapTo(.9f)
            bounce.animateTo(1f, tween(190, easing = EaseOutBack))
        }
    }
    Box(modifier.graphicsLayer {
        alpha = if (enabled) 1f else .58f
        scaleX = bounce.value
        scaleY = bounce.value
    }.then(border).semantics { contentDescription = day.moneyLabel() + " · " + amount }
        .selectable(active, enabled = enabled, role = Role.Button) { onSelect(day) },
        contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize().padding(if (active) 3.dp else if (c.Detailed) 1.dp else 0.dp)
            .clip(shape).background(fill))
        if (!annual) {
            val ink = remember(c, fill) { calendarInk(fill, c) }
            Label(day.dayOfMonth.toString(), 12, FontWeight.SemiBold, if (enabled) ink else c.TextMuted)
            if (active) Emblem(13.dp, Modifier.align(Alignment.TopEnd).offset(x = 1.dp, y = (-2).dp), jewel = true)
        }
    }
}

@Composable
private fun DayPointer(tone: Color, x: androidx.compose.ui.unit.Density.(Float) -> Float) {
    Canvas(Modifier.fillMaxWidth().height(20.dp)) {
        val r = 9.dp.toPx()
        val center = x(size.width).coerceIn(r, size.width - r)
        drawPath(Path().apply {
            moveTo(center - r, size.height)
            lineTo(center, size.height - r)
            lineTo(center + r, size.height)
            close()
        }, tone)
    }
}

@Composable
private fun AnnualGrid(
    monday: LocalDate, weeks: Int, selected: LocalDate, tone: Color, wave: Animatable<Float, AnimationVector1D>,
    modifier: Modifier, cell: @Composable (LocalDate, Modifier) -> Unit
) {
    val activeWeek = ChronoUnit.WEEKS.between(monday, selected).toInt()
    BoxWithConstraints(modifier) {
        val columns = ((maxWidth - 28.dp) / 21.dp).toInt().coerceAtLeast(1)
        val visible = (activeWeek - columns / 2).coerceIn(0, (weeks - columns).coerceAtLeast(0))
        val scroll = key(monday, columns) { rememberLazyListState(visible) }
        Column {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Column(Modifier.padding(top = 27.dp).width(28.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    weekdays.forEach { day ->
                        Label(day, 11, color = ShipColors.TextMuted, modifier = Modifier.height(17.dp))
                    }
                }
                LazyRow(Modifier.weight(1f).drawWithContent {
                    val f = EaseOutCubic.transform(wave.value)
                    clipRect(right = size.width * (.02f + .98f * f)) { this@drawWithContent.drawContent() }
                }, state = scroll, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(weeks) { i ->
                        val first = monday.plusWeeks(i.toLong())
                        val last = first.plusDays(6)
                        Column(Modifier.width(17.dp)) {
                            Box(Modifier.height(27.dp)) {
                                if (first.dayOfMonth == 1 || last.month != first.month && last.year == selected.year) {
                                    Label("Th${last.monthValue}", 11, color = ShipColors.TextMuted,
                                        modifier = Modifier.wrapContentWidth(Alignment.Start, unbounded = true))
                                }
                            }
                            repeat(7) { day ->
                                if (day > 0) Spacer(Modifier.height(4.dp))
                                cell(first.plusDays(day.toLong()), Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
            DayPointer(tone) {
                28.dp.toPx() + (activeWeek - scroll.firstVisibleItemIndex) *
                    (17.dp.roundToPx() + 4.dp.roundToPx()) + 8.5.dp.toPx() - scroll.firstVisibleItemScrollOffset
            }
        }
    }
}
