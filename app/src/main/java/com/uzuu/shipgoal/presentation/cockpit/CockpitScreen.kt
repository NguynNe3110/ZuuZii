package com.uzuu.shipgoal.presentation.cockpit

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import java.time.LocalDate
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uzuu.shipgoal.domain.model.*
import com.uzuu.shipgoal.presentation.components.*
import com.uzuu.shipgoal.domain.model.Horizon
import com.uzuu.shipgoal.presentation.theme.*

@Composable
internal fun CockpitScreen(
    state: CockpitUiState, wide: Boolean, padding: PaddingValues, impactTrigger: Int,
    onTarget: (Offset) -> Unit, openPlan: (Horizon) -> Unit,
    onEvent: (CockpitUiEvent) -> Unit, onAdd: (Long?, Offset) -> Unit
) {
    val c = ShipColors
    val body = Modifier.fillMaxSize().padding(padding)
    if (state.isLoading || state.errorMessage != null) {
        Column(
            body.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
        ) {
            if (state.isLoading) LinearProgressIndicator() else {
                Label("Không thể tải dữ liệu hôm nay", 17, FontWeight.Bold)
                Label(state.errorMessage.orEmpty(), 13, color = c.TextMuted, lines = 3)
                FrameButton("Thử lại", primary = true) { onEvent(CockpitUiEvent.Retry) }
            }
        }
        return
    }
    val goal: LazyListScope.() -> Unit = {
        item("goal") {
            val radius = if (c.Detailed && c.ThemeKey == "pulse") 4.dp else 22.dp
            val shape = RoundedCornerShape(topStart = radius, topEnd = radius)
            Column(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().clip(shape)
                        .background(if (c.IsDark && !c.Detailed) c.SurfaceElevated else c.Surface)
                        .background(
                            Brush.verticalGradient(
                                0f to c.PrimarySoft,
                                (if (c.IsDark) 1f else .65f) to Color.Transparent
                            )
                        )
                        .border(1.dp, if (state.metrics.isComplete && !c.Detailed) c.Primary else c.Thread, shape)
                        .padding(1.dp).shipLandscape(hero = true), horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HeroGaugeCard(
                        state.metrics, impactTrigger, { openPlan(Horizon.WEEK) }, onTarget,
                        onJumpHorizon = openPlan, celebration = state.celebration,
                        onProgress = { onEvent(CockpitUiEvent.ToggleGoalHistory) }
                    )
                    Breakdown(state.metrics, openPlan)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val modeLabel =
                            if (state.data.goalSettings.mode == GoalMode.FIXED) "Mức cố định" else "Theo kế hoạch"
                        FrameButton(modeLabel, Modifier.weight(1f), small = true) {
                            onEvent(CockpitUiEvent.ToggleGoalModeDialog)
                        }
                        FrameButton("Lịch sử mục tiêu", Modifier.weight(1f), small = true) {
                            onEvent(CockpitUiEvent.ToggleGoalHistory)
                        }
                    }
                    state.metrics.contributions.forEach { (period, amount) ->
                        if (period !in Horizon.dashboard) {
                            FrameButton(
                                period.label + " · " + formatVnd(amount), Modifier.fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 4.dp), small = true
                            ) { openPlan(period) }
                        }
                    }
                }
                QuickOrderDock(state, onEvent, onAdd, radius)
            }
        }
    }
    val orders: LazyListScope.() -> Unit = {
        orderList(state, onEvent, topGap = if (wide) 0.dp else if (c.Detailed) 22.dp else 14.dp)
    }
    val inner = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 28.dp)
    if (wide) {
        Row(body) {
            LazyColumn(Modifier.weight(1f), contentPadding = inner, content = goal)
            LazyColumn(Modifier.weight(1f), contentPadding = inner, content = orders)
        }
    } else {
        LazyColumn(body, contentPadding = inner) { goal(); orders() }
    }

    if (state.showGoalHistory) {
        val entries = remember(state.data) { state.data.entries() }
        val dates = remember(state.data.goalDays, entries) {
            val today = LocalDate.now()
            val recent = (0L..6L).map { today.minusDays(it) }
            val extra = state.data.goalDays.map { it.date }
            (recent + extra).distinct().sortedDescending()
        }
        AlertDialog(
            onDismissRequest = { onEvent(CockpitUiEvent.ToggleGoalHistory) },
            title = { Label("Lịch sử mục tiêu ngày", 16, FontWeight.Bold, c.Text) },
            text = {
                Column(
                    Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    dates.forEach { d ->
                        val snap = state.data.goalDays.firstOrNull { it.date == d }
                        val progress = computeGoalDayProgress(d, snap, entries)
                        Column(
                            Modifier.fillMaxWidth()
                                .background(c.SurfaceElevated, RoundedCornerShape(10.dp))
                                .border(1.dp, c.Border, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Label(d.toString(), 13, FontWeight.SemiBold, c.Text)
                                Label(
                                    progress.target?.let { "${progress.pct}%" } ?: "—",
                                    13, FontWeight.Bold,
                                    if (progress.target != null && progress.earned >= progress.target) c.Income else c.Primary
                                )
                            }
                            if (progress.target == null) {
                                Label(progress.statusText, 12, color = c.TextMuted)
                            } else {
                                Label(
                                    "Thu: ${formatVnd(progress.earned)} / ${formatVnd(progress.target)} · ${progress.orderCount} đơn",
                                    12, color = c.Text
                                )
                                Label(progress.statusText, 11, color = c.TextMuted)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onEvent(CockpitUiEvent.ToggleGoalHistory) }) {
                    Label("Đóng", 13, FontWeight.SemiBold, c.Primary)
                }
            }
        )
    }
}

@Composable
private fun Breakdown(m: GoalMetrics, openPlan: (Horizon) -> Unit) {
    val c = ShipColors
    Column(Modifier.padding(horizontal = 8.dp).padding(top = if (c.Detailed) 12.dp else 6.dp).filigree()) {
        HorizontalDivider(color = c.Faint)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            val items = listOf(
                Triple(Horizon.TODAY, m.todayRaw, "Trong ngày"),
                Triple(Horizon.WEEK, m.weekShare, "Tổng " + formatShortK(m.weekRaw)),
                Triple(Horizon.MONTH, m.monthShare, "Tổng " + formatShortK(m.monthRaw))
            )
            items.forEachIndexed { i, (filter, amount, summary) ->
                val color = listOf(c.Amber, c.Sky, c.Violet)[i]
                if (i > 0) VerticalDivider(color = if (c.Detailed) c.Faint else c.BorderStrong)
                Column(Modifier.weight(1f).press { openPlan(filter) }
                    .padding(top = if (c.Detailed) 15.dp else 10.dp, bottom = 11.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            Modifier.size(6.dp).rotate(if (c.Detailed) 45f else 0f)
                                .background(color, if (c.Detailed) RoundedCornerShape(1.dp) else CircleShape)
                        )
                        Label(
                            when (filter) {
                                Horizon.WEEK -> "Tuần tới"; Horizon.MONTH -> "Tháng tới"; else -> filter.label
                            }, 12, FontWeight.SemiBold, c.TextMuted
                        )
                    }
                    Label(formatShortK(amount), 18, FontWeight.Bold, color)
                    Label(summary, 11, color = c.TextMuted)
                }
            }
        }
    }
}

@Composable
internal fun Modifier.dockBackground(): Modifier {
    val c = ShipColors
    return background(c.Surface)
        .then(if (c.Detailed) Modifier.background(c.edge) else Modifier)
        .drawBehind {
            if (c.Detailed && c.ThemeKey in listOf("bow", "berry")) {
                val step = 16.dp.toPx()
                val color = c.Primary.copy(alpha = .055f)
                var pos = step / 4
                while (pos < size.width) {
                    drawLine(color, Offset(pos, 0f), Offset(pos, size.height), step / 2)
                    if (pos < size.height) drawLine(color, Offset(0f, pos), Offset(size.width, pos), step / 2)
                    pos += step
                }
            }
        }
}

@Composable
internal fun GoalModeDialog(state: CockpitUiState, onEvent: (CockpitUiEvent) -> Unit) {
    val c = ShipColors
    if (state.showGoalModeDialog) {
        val proposed = state.proposedSettings
        val preview = remember(state.data, proposed) {
            proposed?.let { previewPlanChange(state.data, state.data.copy(goalSettings = it)) }
        }
        var discard by rememberSaveable { mutableStateOf(false) }
        fun cancel() {
            if (proposed == state.data.goalSettings) onEvent(CockpitUiEvent.ToggleGoalModeDialog)
            else discard = true
        }
        if (discard) AlertDialog(onDismissRequest = { discard = false },
            title = { Label("Bỏ thay đổi mục tiêu?", 16, FontWeight.Bold) },
            dismissButton = { TextButton(onClick = { discard = false }) { Label("Tiếp tục sửa") } },
            confirmButton = { TextButton(onClick = { onEvent(CockpitUiEvent.ToggleGoalModeDialog) }) {
                Label("Bỏ thay đổi", color = c.Danger)
            } })
        AlertDialog(
            onDismissRequest = ::cancel,
            title = { Label("Chế độ mục tiêu ngày", 16, FontWeight.Bold, c.Text) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FrameButton(
                            "Theo kế hoạch",
                            Modifier.weight(1f),
                            primary = state.draftMode == GoalMode.PLAN,
                            small = true
                        ) { onEvent(CockpitUiEvent.SetGoalMode(GoalMode.PLAN)) }
                        FrameButton(
                            "Cố định",
                            Modifier.weight(1f),
                            primary = state.draftMode == GoalMode.FIXED,
                            small = true
                        ) { onEvent(CockpitUiEvent.SetGoalMode(GoalMode.FIXED)) }
                    }
                    if (state.draftMode == GoalMode.FIXED) {
                        OutlinedTextField(
                            value = state.draftFixedAmount,
                            onValueChange = { onEvent(CockpitUiEvent.SetFixedAmount(it)) },
                            label = { Label("Mục tiêu cố định mỗi ngày (đ)", 12, color = c.TextMuted) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Label(
                            "Mục tiêu hôm nay tự tính từ các khoản dự kiến và lịch chạy.",
                            12,
                            color = c.TextMuted,
                            lines = 3
                        )
                    }
                    if (preview == null) Label("Nhập mức lớn hơn 0đ.", color = c.Danger)
                    else {
                        Label(
                            "Hôm nay: ${formatVnd(preview.beforeTarget)} → ${formatVnd(preview.afterTarget)}",
                            lines = 2
                        )
                        Label("Còn thiếu ${formatVnd(preview.afterRemaining)}", color = c.TextMuted)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = ::cancel) { Label("Hủy") }
            },
            confirmButton = {
                TextButton(enabled = proposed != null, onClick = { onEvent(CockpitUiEvent.ApplyGoal) }) {
                    Label("Áp dụng", 13, FontWeight.SemiBold, if (proposed == null) c.TextMuted else c.Primary)
                }
            }
        )
    }

}
