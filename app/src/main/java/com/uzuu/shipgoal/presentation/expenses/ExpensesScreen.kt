package com.uzuu.shipgoal.presentation.expenses

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uzuu.shipgoal.domain.model.*
import com.uzuu.shipgoal.presentation.components.*
import com.uzuu.shipgoal.presentation.theme.*
import java.time.LocalDate

@Composable
internal fun ExpensesScreen(
    state: ExpensesUiState, wide: Boolean, padding: PaddingValues,
    event: (ExpensesUiEvent) -> Unit
) {
    val c = ShipColors
    val modifier = Modifier.fillMaxSize().padding(padding)
    Column(modifier) {
        if (wide) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp)) {
                    Schedule(state, event)
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp)) {
                    PlannedExpenses(state.plan, event)
                }
            }
        } else {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Schedule(state, event)
                PlannedExpenses(state.plan, event)
            }
        }
        state.preview?.let { preview ->
            BoxWithConstraints(Modifier.fillMaxWidth().background(c.Surface)) {
                val maxPanel = maxHeight * .56f
                Column(Modifier.fillMaxWidth().heightIn(max = maxPanel).verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Label("Chưa lưu", 12, FontWeight.Bold, c.Primary, Modifier.weight(.85f))
                        Label("Hiện tại", 12, color = c.TextMuted, modifier = Modifier.weight(1f), lines = 2)
                        Label("Sau áp dụng", 12, FontWeight.SemiBold, c.Text, Modifier.weight(1f), lines = 2)
                    }
                    listOf(Triple("Mục tiêu", preview.beforeTarget, preview.afterTarget),
                        Triple("Còn thiếu", preview.beforeRemaining, preview.afterRemaining)).forEach { (label, before, after) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Label(label, 12, color = c.TextMuted, modifier = Modifier.weight(.85f), lines = 2)
                            listOf(before, after).forEachIndexed { index, amount ->
                                BasicText(formatVnd(amount), Modifier.weight(1f), maxLines = 1,
                                    autoSize = TextAutoSize.StepBased(9.sp, 14.sp, .5.sp),
                                    style = TextStyle(fontFamily = ShipFont, color = if (index == 0) c.TextMuted else c.Text,
                                        fontWeight = if (index == 0) FontWeight.Normal else FontWeight.Bold))
                            }
                        }
                    }
                    Label(preview.reason, 12, color = c.TextMuted, lines = 4)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FrameButton("Hủy", Modifier.weight(1f)) { event(ExpensesUiEvent.DiscardPlan) }
                        FrameButton("Áp dụng", Modifier.weight(1.4f), primary = true) { event(ExpensesUiEvent.ApplyPlan) }
                    }
                }
            }
        }
    }
    state.picker?.let { kind -> PlanDatePicker(state.plan, kind, event) }
    state.draft?.let { PlanEditor(state.period, it, event) }
}

@Composable
private fun PlanPanel(content: @Composable ColumnScope.() -> Unit) {
    val c = ShipColors
    val shape = RoundedCornerShape(if (c.Detailed && c.ThemeKey == "pulse") 4.dp else 20.dp)
    val inset = if (LocalConfiguration.current.screenWidthDp <= 370) 13.dp else 17.dp
    Column(
        Modifier.fillMaxWidth().clip(shape).background(c.Surface)
            .border(1.dp, c.Faint, shape).padding(inset),
        verticalArrangement = Arrangement.spacedBy(14.dp), content = content
    )
}

@Composable
private fun Schedule(state: ExpensesUiState, event: (ExpensesUiEvent) -> Unit) {
    val c = ShipColors
    val plan = state.plan
    PlanPanel {
        SectionTitle("Cần tiền khi nào?")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            state.periods.chunked(3).forEach { periods ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    periods.forEach { period ->
                        FrameButton(
                            period.label, Modifier.weight(1f).semantics { selected = period == state.period },
                            active = period == state.period, size = 12, padding = 3.dp, weight = FontWeight.SemiBold
                        ) {
                            event(ExpensesUiEvent.Filter(period))
                        }
                    }
                    repeat(3 - periods.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Label("Ngày tùy chọn", modifier = Modifier.weight(1f), lines = 2)
            DateInput(state.period.date?.moneyLabel(), false) { event(ExpensesUiEvent.Pick(PlanPicker.DEADLINE)) }
        }
        Allocation(plan, event)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Label(
                    if (plan.end > plan.today) "Thêm ngày làm việc" else "Ngày làm việc",
                    if (LocalConfiguration.current.screenWidthDp <= 370) 12 else 14, FontWeight.SemiBold, lines = 2
                )
                Label("Đến " + plan.end.moneyLabel(), 12, color = c.TextMuted)
            }
            if (plan.end > plan.today) DateInput(null, true) { event(ExpensesUiEvent.Pick(PlanPicker.WORKDAY)) }
        }
    }
}

@Composable
private fun DateInput(value: String?, workday: Boolean, click: () -> Unit) {
    val c = ShipColors
    val compact = LocalConfiguration.current.screenWidthDp <= 370
    val shape = RoundedCornerShape(11.dp)
    Row(
        Modifier.width(
            when {
                compact -> 126.dp; workday -> 141.dp; else -> 157.dp
            }
        ).heightIn(min = 42.dp)
            .clip(shape).background(c.SurfaceElevated).border(1.dp, c.Border, shape)
            .press(description = if (workday) "Thêm ngày làm việc" else "Chọn ngày cần tiền", action = click)
            .padding(horizontal = 11.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Label(
            value ?: "dd/mm/yyyy", if (compact) 12 else 14,
            if (workday) FontWeight.SemiBold else FontWeight.Normal, c.Text
        )
        Symbol(Glyph.Calendar, 14.dp, c.Text)
    }
}

@Composable
private fun Allocation(plan: SpendingPlan, event: (ExpensesUiEvent) -> Unit) {
    val c = ShipColors
    val shape = RoundedCornerShape(if (c.Detailed) 17.dp else 14.dp)
    val brush = if (c.Detailed) c.enamel else Brush.verticalGradient(listOf(c.PrimarySoft, c.Surface))
    val value = animatedAmount(plan.share)
    val dayValue = if (plan.today in plan.days) value else 0
    Column(
        Modifier.fillMaxWidth().animateContentSize().clip(shape).background(brush)
            .border(1.dp, c.Thread, shape).rim(c, shape).padding(1.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            Modifier.fillMaxWidth().shipLandscape(alpha = .085f)
                .filigree(fraction = .42f, y = 12.dp).padding(horizontal = 8.dp)
                .padding(top = if (c.Detailed) 25.dp else 16.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Label(formatVnd(plan.total) + " ÷ " + plan.days.size + " ngày làm việc", 12, color = c.TextMuted, lines = 2)
            BasicText(
                formatVnd(value) + " / ngày", maxLines = 1,
                autoSize = TextAutoSize.StepBased(14.sp, 25.sp, .5.sp),
                style = TextStyle(
                    fontFamily = ShipFont, fontWeight = FontWeight.Bold,
                    lineHeight = 36.75.sp, color = c.Primary, letterSpacing = (-.5).sp
                )
            )
            Text(buildAnnotatedString {
                append("Hôm nay cần dành ")
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(formatVnd(dayValue)) }
            }, fontSize = 12.sp, lineHeight = 17.4.sp, color = c.Text)
        }
        val cols = minOf(plan.days.size, 4)
        Column(verticalArrangement = Arrangement.spacedBy(if (c.Detailed) 1.dp else 3.dp)) {
            plan.days.chunked(cols).forEach { days ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (c.Detailed) 1.dp else 3.dp)
                ) {
                    days.forEach { day ->
                        Workday(day, plan.today, plan.days.size > 1, Modifier.weight(1f)) {
                            event(ExpensesUiEvent.RemoveDay(day))
                        }
                    }
                    repeat(cols - days.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun Workday(day: LocalDate, today: LocalDate, removable: Boolean, modifier: Modifier, remove: () -> Unit) {
    val c = ShipColors
    val title = if (day == today) "Hôm nay" else if (day.dayOfWeek.value == 7) "CN" else "T" + (day.dayOfWeek.value + 1)
    Box(
        modifier.heightIn(min = 58.dp).background(c.Surface)
            .drawBehind { drawRect(if (c.Detailed) c.Thread else c.Primary, size = size.copy(height = 3.dp.toPx())) }
            .press(removable, if (removable) "Bỏ ngày làm việc " + day.moneyLabel() else day.moneyLabel(), remove),
        contentAlignment = Alignment.Center) {
        Column(Modifier.padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Label(title, 11, color = c.Primary)
            Label(day.moneyLabel().take(5), 14, FontWeight.Bold, c.Text)
        }
        if (removable) Label(
            "×", 14, FontWeight.SemiBold, c.TextMuted,
            Modifier.align(Alignment.TopEnd).padding(end = 7.dp, top = 3.dp)
        )
    }
}

@Composable
private fun PlannedExpenses(plan: SpendingPlan, event: (ExpensesUiEvent) -> Unit) {
    val c = ShipColors
    val tones = listOf(c.Amber, c.Sky, c.Violet, c.Primary, c.Danger)
    PlanPanel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(plan.horizon.label + " · " + plan.items.size + " khoản", modifier = Modifier.weight(1f))
            Label(formatVnd(plan.total), 14, FontWeight.Bold, c.Text)
        }
        Label("Chọn khoản cần tính vào mục tiêu.", 12, color = c.TextMuted)
        if (plan.total > 0L) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            plan.items.forEachIndexed { index, item ->
                if (item.active && item.amount > 0) Box(
                    Modifier.weight(item.amount.toFloat())
                        .height(7.dp).background(tones[index % tones.size], CircleShape)
                )
            }
        }
        if (plan.items.isEmpty()) Label("Chưa có khoản nào trong kỳ này.", 13, color = c.TextMuted)
        plan.items.forEachIndexed { index, item ->
            key(item.id) { PlannedRow(item, tones[index % tones.size], event) }
        }
        Box(
            Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(c.compact)
                .then(
                    if (c.Detailed) Modifier.background(c.enamel).rim(c, c.compact)
                        .flourish() else Modifier.background(c.Primary)
                )
                .press { event(ExpensesUiEvent.Edit()) }, contentAlignment = Alignment.Center
        ) {
            Label("+ Thêm khoản dự kiến", 14, FontWeight.Bold, if (c.Detailed) c.Text else c.InkOnPrimary)
        }
    }
}

@Composable
private fun PlannedRow(item: ExpenseItem, tone: Color, event: (ExpensesUiEvent) -> Unit) {
    val c = ShipColors
    Row(Modifier.fillMaxWidth().drawBehind {
        drawRect(if (item.active) tone else c.Border, size = size.copy(width = 3.dp.toPx()))
    }.padding(start = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(42.dp).semantics { contentDescription = "Tính " + item.title }
                .toggleable(item.active, role = Role.Checkbox) { event(ExpensesUiEvent.Toggle(item.id)) },
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(19.dp).clip(RoundedCornerShape(2.dp))
                    .background(if (item.active) c.Primary else c.Surface)
                    .border(1.dp, if (item.active) c.Primary else c.TextDim, RoundedCornerShape(2.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (item.active) Symbol(Glyph.Check, 17.dp, c.InkOnPrimary, stroke = 3.8f)
            }
        }
        Row(
            Modifier.weight(1f).heightIn(min = 51.dp).press { event(ExpensesUiEvent.Edit(item)) },
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            MoneyBadge(item.category.label, framed = false)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Label(item.title, 13, color = if (item.active) c.Text else c.TextMuted, lines = 3)
                Label(formatVnd(item.amount), 12, color = c.TextMuted)
            }
            Label("›", 13, color = c.Text)
        }
    }
}
