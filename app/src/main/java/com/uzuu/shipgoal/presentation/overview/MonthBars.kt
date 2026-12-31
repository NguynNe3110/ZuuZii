package com.uzuu.shipgoal.presentation.overview

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uzuu.shipgoal.presentation.components.FrameButton
import com.uzuu.shipgoal.presentation.components.Label
import com.uzuu.shipgoal.presentation.theme.ShipColors
import com.uzuu.shipgoal.presentation.theme.compact
import kotlin.math.roundToInt

@Composable
internal fun MonthBars(state: OverviewUiState, months: MonthlySummary, tone: Color, pick: (Int) -> Unit) {
    val c = ShipColors
    val max = months.totals.max().coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().drawWithContent {
            drawContent()
            if (months.average > 0) {
                val y = 6.dp.toPx() + 116.dp.toPx() * (1f - months.average.toFloat() / max)
                drawLine(
                    c.TextMuted, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                )
            }
        }, verticalAlignment = Alignment.Bottom) {
            months.totals.forEachIndexed { index, value ->
                val month = index + 1
                val active = state.selected.monthValue == month
                val available = state.start.withMonth(month) <= state.today
                val height by animateFloatAsState(
                    if (value == 0L) 0f else (value.toFloat() / max).coerceAtLeast(.04f),
                    label = "month-bar"
                )
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(6.dp))
                        .background(if (active) c.PrimarySoft else Color.Transparent)
                        .selectable(active, enabled = available, role = Role.Button) { pick(month) }
                        .semantics { contentDescription = "Tháng $month, ${state.metric.format(value)}" }
                        .padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.height(116.dp).fillMaxWidth(.56f).clip(RoundedCornerShape(5.dp))
                            .background(if (available) c.Faint else Color.Transparent),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            Modifier.fillMaxWidth().fillMaxHeight(height)
                                .background(
                                    tone.copy(alpha = if (active || month == months.peak) 1f else .64f),
                                    RoundedCornerShape(4.dp)
                                )
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Label(
                        "$month", 11, if (active) FontWeight.Bold else FontWeight.Normal,
                        if (active) c.Primary else if (available) c.TextMuted else c.Faint
                    )
                }
            }
        }
        if (months.activeMonths > 0) {
            Label(
                "Trung bình ${months.activeMonths} tháng có dữ liệu: ${state.metric.format(months.average)}",
                12,
                color = c.TextMuted,
                lines = 2
            )
            Label(
                "Cao nhất: tháng ${months.peak} · ${state.metric.format(max)}",
                13,
                FontWeight.SemiBold,
                tone,
                lines = 2
            )
        } else Label("Chưa có dữ liệu trong năm này.", color = c.TextMuted)
        val last = if (state.start.year == state.today.year) state.today.monthValue else 12
        Column {
            for (month in last downTo 1) {
                val selected = state.selected.monthValue == month
                val amount = months.totals[month - 1]
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(c.compact)
                        .background(if (selected) c.PrimarySoft else Color.Transparent)
                        .selectable(selected, role = Role.Button) { pick(month) }.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Label("T$month", 13, FontWeight.SemiBold, modifier = Modifier.width(32.dp))
                    Box(Modifier.weight(1f).height(5.dp).background(c.Faint, CircleShape)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(amount.toFloat() / max).background(tone, CircleShape))
                    }
                    Label(state.metric.format(amount), 13, FontWeight.SemiBold, if (selected) c.Primary else c.Text)
                }
            }
        }
    }
}

@Composable
internal fun MonthBreakdown(
    state: OverviewUiState, months: MonthlySummary, tone: Color,
    onCalendar: () -> Unit, onLedger: () -> Unit
) {
    val c = ShipColors
    val index = state.selected.monthValue - 1
    val total = months.totals[index]
    val previous = months.totals.getOrNull(index - 1)
    Column(
        Modifier.fillMaxWidth().background(c.SurfaceElevated).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Label("Tháng ${index + 1} / ${state.selected.year}", 14, FontWeight.Bold)
        Label(state.metric.format(total), 21, FontWeight.Bold, tone, lines = 2)
        if (previous != null && previous > 0 && total > 0) {
            val delta = ((total.toDouble() / previous - 1) * 100).roundToInt()
            Label((if (delta > 0) "+" else "") + "$delta% so với tháng trước", 12, color = c.TextMuted)
        }
        if (months.categories.isEmpty()) Label("Chưa có dữ liệu tháng này.", color = c.TextMuted)
        months.categories.forEach { (name, value) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Label(name, 13, modifier = Modifier.weight(1f), lines = 2)
                Label(state.metric.format(value), 13, FontWeight.SemiBold)
            }
            Box(Modifier.fillMaxWidth().height(5.dp).background(c.Faint, RoundedCornerShape(4.dp))) {
                Box(
                    Modifier.fillMaxHeight().fillMaxWidth(value.toFloat() / total.coerceAtLeast(1))
                        .background(tone, RoundedCornerShape(4.dp))
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FrameButton("Xem lịch", Modifier.weight(1f), onClick = onCalendar)
            FrameButton("Sổ thu chi", Modifier.weight(1f), primary = true, onClick = onLedger)
        }
    }
}
