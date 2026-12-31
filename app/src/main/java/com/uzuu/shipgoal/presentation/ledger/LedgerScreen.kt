package com.uzuu.shipgoal.presentation.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uzuu.shipgoal.presentation.components.*
import com.uzuu.shipgoal.domain.usecase.Totals
import com.uzuu.shipgoal.domain.model.MoneyEntry
import com.uzuu.shipgoal.domain.model.formatVnd
import com.uzuu.shipgoal.presentation.theme.*
import java.time.YearMonth
import kotlin.math.roundToInt

@Composable
fun LedgerScreen(
    onEdit: (MoneyEntry) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LedgerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LedgerContent(state, viewModel::onEvent, onEdit, modifier)
}

@Composable
private fun LedgerContent(
    state: LedgerUiState,
    onEvent: (LedgerUiEvent) -> Unit,
    onEdit: (MoneyEntry) -> Unit,
    modifier: Modifier
) {
    val c = ShipColors
    val today = state.today
    val period = state.period
    val totals = state.month.totals
    val days = state.month.days
    val moves = remember(state.transfers, period, state.selectedWallet) {
        state.transfers.filter { YearMonth.from(it.date) == period &&
            (state.selectedWallet.isEmpty() || state.selectedWallet == it.fromWalletId || state.selectedWallet == it.toWalletId)
        }.groupBy { it.date }
    }

    BoxWithConstraints(
        modifier.fillMaxSize().padding(horizontal = 14.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        val split = maxWidth >= 680.dp && maxWidth > maxHeight
        val density = LocalDensity.current
        val list = key(period, state.selectedWallet) { rememberLazyListState() }
        var height by remember { mutableIntStateOf(0) }
        var hidden by rememberSaveable(period, state.selectedWallet) { mutableFloatStateOf(0f) }
        var pull by remember(period) { mutableFloatStateOf(0f) }
        val threshold = with(density) { 88.dp.toPx() }
        val older = state.older
        val newer = state.newer
        val connection = remember(period, older, newer, threshold, split, list) {
            object : NestedScrollConnection {
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    // Use the list's actual displacement, excluding overscroll. There is no
                    // settling animation, and the list never changes height during a drag.
                    hidden = if (split || !list.canScrollBackward) 0f
                    else (hidden - consumed.y).coerceIn(0f, height.toFloat())
                    if (source == NestedScrollSource.UserInput) {
                        pull = when {
                            available.y < 0 && older != null -> pull.coerceAtMost(0f) + available.y
                            available.y > 0 && newer != null -> pull.coerceAtLeast(0f) + available.y
                            else -> 0f
                        }
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    val next = when {
                        pull >= threshold -> newer
                        pull <= -threshold -> older
                        else -> null
                    }
                    pull = 0f
                    if (next == null) return Velocity.Zero
                    onEvent(LedgerUiEvent.SelectPeriod(next))
                    return available
                }
            }
        }
        val header: @Composable () -> Unit = {
            Column(Modifier.background(c.Surface)) {
                LedgerHeader(period, totals) { onEvent(LedgerUiEvent.ShowPeriodPicker) }
                WalletFilter(state.wallets, state.selectedWallet) { onEvent(LedgerUiEvent.SelectWallet(it)) }
                LedgerToolBar(state, onEvent)
            }
        }
        val journal: @Composable (Modifier) -> Unit = { bounds ->
            Box(
                bounds.clipToBounds().background(c.Surface)
                    .then(if (c.Detailed) Modifier.border(1.dp, c.Faint, RoundedCornerShape(18.dp)) else Modifier)
            ) {
                LazyColumn(
                    Modifier.fillMaxSize().nestedScroll(connection),
                    state = list,
                    contentPadding = PaddingValues(
                        top = if (split) 0.dp else with(density) { height.toDp() }, bottom = 32.dp
                    )
                ) {
                    if (days.isEmpty() && moves.isEmpty()) item {
                        Text(
                            if (state.selectedWallet.isEmpty()) "Tháng này chưa có giao dịch. Nhấn + để ghi thu hoặc chi."
                            else "Ví này chưa có thu chi trong tháng. Chọn Tất cả ví để xem toàn bộ.",
                            Modifier.padding(20.dp), color = c.TextMuted, style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    (days.keys + moves.keys).sortedDescending().forEach { day ->
                        val transactions = days[day] ?: com.uzuu.shipgoal.domain.usecase.LedgerDay(emptyList())
                        item(key = day.toString()) {
                            DayHeading(if (day == today) "Hôm nay" else day.moneyLabel(), transactions.totals)
                        }
                        val rows = transactions.entries.map { it.time to it.id } + moves[day].orEmpty().map { it.time to it.id }
                        val entries = transactions.entries.associateBy { it.id }
                        val transfers = moves[day].orEmpty().associateBy { it.id }
                        items(rows.sortedByDescending { it.first }, key = { "row:" + it.second }) { (_, id) ->
                            val entry = entries[id]
                            if (entry != null) TransactionLine(entry, timeline = true, onEdit, state.wallets.find { it.id == entry.walletId }?.name)
                            else transfers[id]?.let { move ->
                                fun name(key: String) = state.wallets.find { it.id == key }?.name ?: "Ví cũ"
                                Row(Modifier.fillMaxWidth().press { onEvent(LedgerUiEvent.OpenTool(LedgerToolDialog.EditTransfer(move))) }
                                    .padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Label(move.time + " · " + move.note.ifBlank { "Chuyển ví" }, 13, FontWeight.SemiBold)
                                        Label(name(move.fromWalletId) + " → " + name(move.toWalletId), 12, color = c.TextMuted, lines = 2)
                                    }
                                    Label(formatVnd(move.amount), 14, FontWeight.Bold, c.Primary)
                                }
                            }
                        }
                    }
                }
                if (!split) {
                    Box(
                        Modifier.offset { IntOffset(0, -hidden.roundToInt()) }
                            .onSizeChanged {
                                height = it.height
                                hidden = hidden.coerceAtMost(height.toFloat())
                            }
                    ) { header() }
                }
                val target = if (pull > 0f) newer else older
                if (pull != 0f && target != null) {
                    Text(
                        (if (kotlin.math.abs(pull) >= threshold) "Thả để xem " else "Kéo thêm để xem ") + target.moneyLabel(),
                        modifier = Modifier.align(if (pull > 0) Alignment.TopCenter else Alignment.BottomCenter)
                            .padding(8.dp).background(c.Primary, RoundedCornerShape(16.dp)).padding(12.dp),
                        style = MaterialTheme.typography.labelMedium, color = c.InkOnPrimary
                    )
                }
            }
        }
        val frame = RoundedCornerShape(18.dp)
        if (split) {
            Row(Modifier.widthIn(max = 1100.dp).fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(.4f).clip(frame).verticalScroll(rememberScrollState())) { header() }
                journal(Modifier.weight(.6f).clip(frame))
            }
        } else journal(Modifier.widthIn(max = 740.dp).fillMaxSize().clip(frame))
    }
    if (state.choosingPeriod) PeriodPicker(
        period, false, available = state.available, onDismiss = { onEvent(LedgerUiEvent.DismissPeriodPicker) }
    ) { onEvent(LedgerUiEvent.SelectPeriod(it)) }
}

@Composable
private fun DayHeading(label: String, totals: Totals) {
    val c = ShipColors
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 14.dp)) {
        SectionTitle(label, 14, emblemSize = 20.dp, jewel = true)
        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp, bottom = if (c.Detailed) 18.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(Modifier.weight(1f)) { LedgerAmount(totals.spent, 11, c.Expense, prefix = "Chi ") }
            Row(
                Modifier.weight(1.35f), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                LedgerAmount(totals.income, 11, c.Income, prefix = "Thu nhập ")
            }
        }
        Box(
            Modifier.fillMaxWidth().height(1.dp).background(if (c.Detailed) c.Faint else c.Border)
                .filigree(145.dp, .44f)
        )
        if (c.Detailed) Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun LedgerAmount(amount: Long, size: Int, color: Color, prefix: String = "") {
    val muted = ShipColors.TextMuted
    val text = androidx.compose.ui.text.buildAnnotatedString {
        if (prefix.isNotEmpty()) {
            pushStyle(androidx.compose.ui.text.SpanStyle(color = muted, fontWeight = FontWeight.Normal))
            append(prefix)
            pop()
        }
        append(formatVnd(amount))
    }
    BasicText(
        text, maxLines = 1,
        autoSize = TextAutoSize.StepBased(10.sp, size.sp, .5.sp),
        style = TextStyle(
            fontFamily = ShipFont, lineHeight = (size * 1.45f).sp, color = color,
            fontWeight = if (size == 11) FontWeight.SemiBold else FontWeight.Bold
        )
    )
}

@Composable
private fun LedgerHeader(period: YearMonth, totals: Totals, onPick: () -> Unit) {
    val c = ShipColors
    val sum = totals.income + totals.spent
    val trim = if (c.Detailed) Modifier.border(1.dp, c.Thread, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
        .shipLandscape(alpha = .08f).drawBehind {
            val y = size.height - 5.dp.toPx()
            drawLine(c.Faint, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        } else Modifier
    BoxWithConstraints(Modifier.fillMaxWidth().background(c.SurfaceElevated).then(trim).padding(14.dp)) {
        val stacked = maxWidth < 268.dp || LocalDensity.current.fontScale > 1.18f ||
                maxOf(totals.income, totals.spent) >= 100_000_000L
        Column {
            val heading: @Composable () -> Unit = {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Label("Số dư", 11, color = c.TextMuted)
                    LedgerAmount(totals.balance, 17, c.Text)
                }
            }
            if (stacked) {
                PeriodButton(period.moneyLabel(), Modifier.fillMaxWidth(), onPick)
                Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.CenterEnd) { heading() }
            } else Row(
                Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PeriodButton(period.moneyLabel(), Modifier.weight(1f, fill = false), onPick)
                Box(Modifier.padding(start = 8.dp)) { heading() }
            }
            Spacer(Modifier.height(12.dp))
            val capsule = RoundedCornerShape(50)
            Row(Modifier.fillMaxWidth().height(7.dp).clip(capsule).background(c.Border)) {
                if (sum > 0) {
                    if (totals.spent > 0) Box(
                        Modifier.weight(totals.spent.toFloat()).fillMaxHeight().background(c.Expense, capsule)
                    )
                    if (totals.income > 0) Box(
                        Modifier.weight(totals.income.toFloat()).fillMaxHeight().background(c.Income, capsule)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Label("Chi", 12, color = c.TextMuted)
                    LedgerAmount(totals.spent, 15, c.Expense)
                }
                if (!stacked) Emblem(32.dp)
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Label("Thu nhập", 12, color = c.TextMuted)
                    LedgerAmount(totals.income, 15, c.Income)
                }
            }
        }
    }
}
