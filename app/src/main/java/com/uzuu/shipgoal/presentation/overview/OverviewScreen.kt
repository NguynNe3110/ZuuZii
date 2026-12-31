package com.uzuu.shipgoal.presentation.overview

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uzuu.shipgoal.presentation.components.*
import com.uzuu.shipgoal.domain.usecase.Metric
import com.uzuu.shipgoal.domain.model.MoneyEntry
import com.uzuu.shipgoal.domain.model.formatVnd
import com.uzuu.shipgoal.presentation.theme.*
import java.time.YearMonth
import kotlinx.coroutines.launch

private val Metric.title: String
    get() = when (this) {
        Metric.SPENDING -> "Tiền chi"
        Metric.INCOME -> "Tiền kiếm"
        Metric.COUNT -> "Số khoản chi"
    }

internal fun Metric.format(value: Long) = if (this == Metric.COUNT) "$value khoản" else formatVnd(value)

@Composable
fun OverviewScreen(
    onEdit: (MoneyEntry) -> Unit, modifier: Modifier = Modifier,
    onLedger: (YearMonth, String) -> Unit,
    viewModel: OverviewViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    OverviewContent(state, viewModel::onEvent, onEdit, modifier, onLedger)
}

@Composable
private fun OverviewContent(
    state: OverviewUiState, event: (OverviewUiEvent) -> Unit,
    onEdit: (MoneyEntry) -> Unit, modifier: Modifier, onLedger: (YearMonth, String) -> Unit
) {
    val c = ShipColors
    val metric = state.metric
    val tone = when (metric) {
        Metric.SPENDING -> c.Expense
        Metric.INCOME -> c.Income
        Metric.COUNT -> c.Sky
    }
    val palette = remember(c, tone) { calendarColors(tone, c) }
    val rows = state.report.rows[state.selected].orEmpty()
    val scroll = rememberLazyListState()
    val scope = rememberCoroutineScope()
    BoxWithConstraints(modifier.fillMaxSize().padding(horizontal = 14.dp), contentAlignment = Alignment.TopCenter) {
        val revealHeight = with(androidx.compose.ui.platform.LocalDensity.current) { 138.dp.roundToPx() }
        val split = maxWidth >= 640.dp && maxWidth > maxHeight
        val inset = if (maxWidth < 353.dp) 12.dp else 16.dp
        val shape = RoundedCornerShape(20.dp)
        val frame = Modifier.clip(shape).background(c.Surface).border(1.dp, if (c.Detailed) c.Thread else c.BorderStrong, shape)
        val months = remember(state.report, metric, state.selected, state.mode) {
            if (state.mode == ReportMode.MONTHS) MonthlySummary(state.report, metric, state.selected.monthValue) else null
        }
        val chart: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth().then(if (split) Modifier else Modifier
                .clip(topCorners).background(c.Surface)
                .outlineEdges(c, top = true))) {
                OverviewHeader(state, palette, tone, inset, event)
                com.uzuu.shipgoal.presentation.ledger.WalletFilter(state.wallets, state.selectedWallet) {
                    event(OverviewUiEvent.SelectWallet(it))
                }
                if (months != null) MonthBars(state, months, tone) { month ->
                    event(OverviewUiEvent.SelectDay(state.start.withMonth(month)))
                    scope.launch { scroll.animateScrollToItem(if (split) 0 else 2) }
                } else DayGrid(state, palette, tone, Modifier.fillMaxWidth().padding(horizontal = inset + 1.dp)) { day ->
                    event(OverviewUiEvent.SelectDay(day))
                    if (split) scope.launch { scroll.scrollToItem(0) }
                    else scope.launch {
                        withFrameNanos { }
                        val layout = scroll.layoutInfo
                        val detail = layout.visibleItemsInfo.firstOrNull { it.key == "detail" }
                        if (detail != null && detail.offset + revealHeight > layout.viewportEndOffset) {
                            scroll.animateScrollToItem(1, (detail.offset + revealHeight -
                                layout.viewportEndOffset).coerceAtLeast(0))
                        }
                    }
                }
            }
        }
        val details: LazyListScope.() -> Unit = details@{
            if (months != null) {
                item("detail") {
                    MonthBreakdown(state, months, tone, onCalendar = { event(OverviewUiEvent.SetMode(ReportMode.MONTH)) },
                        onLedger = { onLedger(YearMonth.from(state.selected), state.selectedWallet) })
                }
                return@details
            }
            item("detail") {
                val edge = Modifier.overviewDetail(tone, split, rows.isEmpty(), inset)
                Column(edge) {
                    Row(Modifier.fillMaxWidth().padding(top = inset, bottom = if (c.Detailed) 17.dp else 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Label(state.selected.moneyLabel(), 14, FontWeight.Bold, c.Text)
                        Label(metric.format(state.report.amounts[state.selected] ?: 0L), 14,
                            FontWeight.Bold, tone, Modifier.weight(1f).padding(start = 6.dp), 2, TextAlign.End)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp)
                        .background(if (c.Detailed) c.Faint else c.BorderStrong).filigree(140.dp, .44f))
                    if (c.Detailed) Spacer(Modifier.height(7.dp))
                    if (rows.isEmpty()) Label("Chưa có giao dịch.", color = c.TextMuted,
                        modifier = Modifier.padding(vertical = 14.dp))
                }
            }
            itemsIndexed(rows, key = { _, row -> "entry:${row.order}:${row.id}" }) { index, entry ->
                val last = index == rows.lastIndex
                Column(Modifier.overviewDetail(tone, split, last, inset, first = false)) {
                    TransactionLine(entry, timeline = false, onEdit, state.wallets.find { it.id == entry.walletId }?.name)
                    if (!last) HorizontalDivider(color = c.Border)
                }
            }
        }
        if (split) {
            Column(Modifier.widthIn(max = 1100.dp).fillMaxSize()) {
                OverviewControls(state, event)
                Row(Modifier.weight(1f).fillMaxWidth().padding(bottom = 12.dp).then(frame)) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { chart() }
                    LazyColumn(Modifier.weight(1f).fillMaxHeight().background(c.SurfaceElevated),
                        state = scroll, content = details)
                }
            }
        } else {
            LazyColumn(Modifier.widthIn(max = 620.dp).fillMaxSize(), state = scroll,
                contentPadding = PaddingValues(bottom = 14.dp)) {
                item("controls") { OverviewControls(state, event) }
                item("chart") { chart() }
                details()
            }
        }
    }
    if (state.choosingPeriod) PeriodPicker(YearMonth.from(state.selected), state.annual,
        { event(OverviewUiEvent.DismissPicker) }) { event(OverviewUiEvent.SelectPeriod(it)) }
}

private val topCorners = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
private val bottomCorners = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)

private fun Modifier.outlineEdges(c: ShipColorScheme, top: Boolean = false, bottom: Boolean = false) = drawBehind {
    val side = if (c.Detailed) c.Thread else c.BorderStrong
    val stroke = 1.dp.toPx()
    val path = Path().apply {
        val radius = 20.dp.toPx()
        val edge = stroke / 2
        val right = size.width - edge
        val end = size.height - edge
        if (top) {
            moveTo(edge, size.height)
            lineTo(edge, radius)
            quadraticTo(edge, edge, radius, edge)
            lineTo(right - radius, edge)
            quadraticTo(right, edge, right, radius)
            lineTo(right, size.height)
        } else if (bottom) {
            moveTo(edge, 0f)
            lineTo(edge, end - radius)
            quadraticTo(edge, end, radius, end)
            lineTo(right - radius, end)
            quadraticTo(right, end, right, end - radius)
            lineTo(right, 0f)
        } else {
            moveTo(edge, 0f)
            lineTo(edge, size.height)
            moveTo(right, 0f)
            lineTo(right, size.height)
        }
    }
    drawPath(path, side, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
}

@Composable
private fun Modifier.overviewDetail(
    tone: Color, split: Boolean, last: Boolean, inset: Dp, first: Boolean = true
): Modifier {
    val c = ShipColors
    return fillMaxWidth().then(if (last && !split) Modifier.clip(bottomCorners) else Modifier)
        .background(c.SurfaceElevated)
        .then(if (split) Modifier else Modifier.outlineEdges(c, bottom = last))
        .drawBehind {
            val edge = tone.copy(alpha = .45f)
            if (split) drawLine(edge, Offset.Zero, Offset(0f, size.height), 2.dp.toPx())
            else if (first) drawLine(edge, Offset.Zero, Offset(size.width, 0f), 2.dp.toPx())
        }.padding(horizontal = inset + 1.dp).padding(bottom = if (last) inset else 0.dp)
}

@Composable
private fun OverviewControls(state: OverviewUiState, event: (OverviewUiEvent) -> Unit) {
    val c = ShipColors
    val shape = if (c.Detailed) c.compact else RoundedCornerShape(11.dp)
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        ReportMode.entries.forEach { mode ->
            val active = state.mode == mode
            FrameButton(mode.label, Modifier.weight(if (mode == ReportMode.MONTHS) 1.45f else 1f)
                .semantics { selected = active }, active = active, size = 12, padding = 2.dp,
                weight = FontWeight.SemiBold) { event(OverviewUiEvent.SetMode(mode)) }
        }
        Box {
            Row(Modifier.width(108.dp).heightIn(min = 42.dp).clip(shape)
                .background(c.SurfaceElevated).border(1.dp, c.Thread, shape)
                .press(description = "Chọn chỉ số") { event(OverviewUiEvent.ShowMetricPicker) }
                .padding(start = 14.dp, end = 5.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Label(state.metric.title, 14, color = c.Text, modifier = Modifier.weight(1f), lines = 2)
                Label("⌄", 14, FontWeight.Bold, c.Text)
            }
            DropdownMenu(expanded = state.choosingMetric, onDismissRequest = { event(OverviewUiEvent.DismissPicker) },
                containerColor = c.Surface, shape = shape, border = BorderStroke(1.dp, c.Thread)) {
                Metric.entries.forEach { option ->
                    val active = option == state.metric
                    DropdownMenuItem(text = { Label(option.title, 14,
                        if (active) FontWeight.Bold else FontWeight.Normal, if (active) c.Primary else c.Text) },
                        modifier = Modifier.semantics { selected = active }.background(
                            if (active) c.PrimarySoft else Color.Transparent),
                        onClick = { event(OverviewUiEvent.SelectMetric(option)) })
                }
            }
        }
    }
}

@Composable
private fun OverviewHeader(
    state: OverviewUiState, palette: List<Color>, tone: Color, inset: Dp, event: (OverviewUiEvent) -> Unit
) {
    val c = ShipColors
    val metric = state.metric
    Box(Modifier.fillMaxWidth()) {
        if (c.Detailed) Spacer(Modifier.fillMaxWidth().height(107.dp).shipLandscape(alpha = .36f)
            .background(Brush.verticalGradient(listOf(Color.Transparent, c.Surface))))
        Column(Modifier.fillMaxWidth().padding(horizontal = inset + 1.dp).padding(top = inset + 1.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                PeriodArrow(false, state.start.year > 1900 || (!state.annual && state.start.monthValue > 1)) {
                    event(OverviewUiEvent.PreviousPeriod)
                }
                PeriodButton(if (state.annual) "Năm ${state.selected.year}" else YearMonth.from(state.selected).moneyLabel(),
                    Modifier.weight(1f, fill = false)) { event(OverviewUiEvent.ShowPeriodPicker) }
                PeriodArrow(true, state.endExclusive <= state.today) { event(OverviewUiEvent.NextPeriod) }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = if (c.Detailed) 19.dp else 17.dp),
                horizontalArrangement = Arrangement.spacedBy(13.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically) {
                Emblem(40.dp)
                val total = key(metric) { animatedAmount(state.report.total, fromZero = true) }
                BasicText(metric.format(total), modifier = Modifier.weight(1f, fill = false), maxLines = 1,
                    autoSize = TextAutoSize.StepBased(12.sp, 24.sp, .5.sp),
                    style = TextStyle(fontFamily = ShipFont, fontWeight = FontWeight.Bold, color = tone,
                        textAlign = TextAlign.Center, lineHeight = 34.8.sp))
                Emblem(40.dp, Modifier.graphicsLayer { if (c.ThemeKey != "pulse") scaleX = -1f })
            }
            if (state.mode != ReportMode.MONTHS) Row(Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically) {
                Label("0", 11, color = c.TextMuted)
                palette.forEach { fill ->
                    Box(Modifier.size(13.dp).background(fill, RoundedCornerShape(3.dp)))
                }
                Label(metric.format(state.report.peak), 11, color = c.TextMuted)
            }
        }
    }
}
