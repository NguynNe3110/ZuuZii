package com.uzuu.shipgoal.presentation.ledger

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import com.uzuu.shipgoal.domain.usecase.UpdateTransactionUseCase
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.uzuu.shipgoal.domain.model.*
import com.uzuu.shipgoal.presentation.components.*
import com.uzuu.shipgoal.presentation.theme.*

@Composable
internal fun LedgerToolBar(
    state: LedgerUiState,
    onEvent: (LedgerUiEvent) -> Unit
) {
    val c = ShipColors
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val reviewCount =
                state.walletBalances.count { it.second.needsReview || it.second.ambiguousEntries.isNotEmpty() }
            val walletLabel = if (reviewCount > 0) "Ví ($reviewCount cần xem)" else "Ví & Số dư"
            FrameButton(walletLabel, small = true, active = reviewCount > 0) {
                onEvent(LedgerUiEvent.OpenTool(LedgerToolDialog.Wallets))
            }
            val sugLabel = if (state.pendingSuggestions.isNotEmpty()) {
                "Gợi ý (${state.pendingSuggestions.size})"
            } else {
                "Gợi ý NH"
            }
            FrameButton(sugLabel, small = true, active = state.pendingSuggestions.isNotEmpty()) {
                onEvent(LedgerUiEvent.OpenTool(LedgerToolDialog.Suggestions))
            }
            if (state.legacyUnknownEntries.isNotEmpty()) {
                FrameButton("Phân loại cũ (${state.legacyUnknownEntries.size})", small = true, primary = true) {
                    onEvent(LedgerUiEvent.OpenTool(LedgerToolDialog.LegacyReview))
                }
            }
        }
        if (state.legacyUnknownEntries.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth()
                    .background(c.PrimarySoft, RoundedCornerShape(10.dp))
                    .border(1.dp, c.Primary.copy(alpha = .4f), RoundedCornerShape(10.dp))
                    .clickable { onEvent(LedgerUiEvent.OpenTool(LedgerToolDialog.LegacyReview)) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Label(
                    "Có ${state.legacyUnknownEntries.size} khoản thu cũ chưa rõ có tính vào tiền công không.",
                    12, FontWeight.Medium, c.Text, Modifier.weight(1f), lines = 2
                )
                Label("Xem", 12, FontWeight.Bold, c.Primary)
            }
        }
    }
}

@Composable
internal fun LedgerToolDialogs(
    state: LedgerUiState,
    onEvent: (LedgerUiEvent) -> Unit
) {
    when (val dialog = state.toolDialog) {
        null -> Unit
        is LedgerToolDialog.EditWallet -> WalletEditor(dialog.wallet, state, onEvent)
        LedgerToolDialog.Wallets -> WalletsDialog(state, onEvent)
        is LedgerToolDialog.EditTransfer -> TransferDialog(state, onEvent, dialog.original)
        LedgerToolDialog.Transfer -> TransferDialog(state, onEvent)
        is LedgerToolDialog.Reconcile -> ReconcileDialog(state, dialog.walletId, onEvent)
        LedgerToolDialog.Suggestions -> SuggestionsDialog(state, onEvent)
        LedgerToolDialog.LegacyReview -> LegacyReviewDialog(state, onEvent)
    }
}

@Composable
private fun WalletsDialog(state: LedgerUiState, onEvent: (LedgerUiEvent) -> Unit) {
    val c = ShipColors
    AlertDialog(
        onDismissRequest = { onEvent(LedgerUiEvent.OpenTool(null)) },
        title = { Label("Ví & Đối soát số dư", 16, FontWeight.Bold, c.Text) },
        text = {
            Column(
                Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                state.toolError?.let { Label(it, color = c.Danger, lines = 2) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FrameButton("Tạo ví mới", Modifier.weight(1f), small = true) {
                        onEvent(LedgerUiEvent.OpenTool(LedgerToolDialog.EditWallet(null)))
                    }
                    FrameButton("Chuyển ví", Modifier.weight(1f), primary = true, small = true) {
                        onEvent(LedgerUiEvent.OpenTool(LedgerToolDialog.Transfer))
                    }
                }
                state.walletBalances.forEach { (wallet, res) ->
                    Column(
                        Modifier.fillMaxWidth()
                            .background(c.SurfaceElevated, RoundedCornerShape(10.dp))
                            .border(1.dp, if (res.needsReview) c.Amber else c.Border, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WalletBadge(wallet)
                            Label(wallet.name, 14, FontWeight.Bold, c.Text, Modifier.weight(1f).padding(start = 6.dp), lines = 2)
                            Label(
                                when {
                                    res.ambiguousEntries.isNotEmpty() -> "Chưa rõ số dư"
                                    res.known -> formatVnd(res.balance)
                                    else -> "Chưa có số dư đầu kỳ"
                                }, 13, FontWeight.SemiBold, if (res.known) c.Primary else c.TextMuted,
                                Modifier.weight(1f), lines = 2
                            )
                        }
                        if (res.needsReview) {
                            Label("Có sửa đổi trước mốc đối soát · Cần đối soát lại", 11, color = c.Amber, lines = 2)
                        }
                        val cp = res.activeCheckpoint
                        if (cp != null && res.ambiguousEntries.isNotEmpty()) {
                            Label("Giao dịch trùng phút mốc đối soát (${cp.at}):", 11, FontWeight.SemiBold, c.TextMuted)
                            res.ambiguousEntries.forEach { entry ->
                                val currentChoice = cp.choices.firstOrNull { it.entryId == entry.id }?.decision
                                    ?: CheckpointOrderDecision.DEFER
                                Column(
                                    Modifier.fillMaxWidth()
                                        .background(c.Surface, RoundedCornerShape(8.dp))
                                        .padding(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Label(
                                        "${entry.note.ifBlank { entry.category }} · ${formatVnd(entry.amount)}",
                                        11,
                                        color = c.Text
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        listOf(
                                            CheckpointOrderDecision.INCLUDED to "Đã tính",
                                            CheckpointOrderDecision.EXCLUDED to "Chưa tính",
                                            CheckpointOrderDecision.DEFER to "Để sau"
                                        ).forEach { (dec, lbl) ->
                                            FrameButton(
                                                lbl,
                                                Modifier.weight(1f),
                                                small = true,
                                                primary = currentChoice == dec
                                            ) {
                                                onEvent(LedgerUiEvent.ResolveAmbiguous(cp.id, entry.id, dec))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        state.checkpoints.asReversed().filter { it.walletId == wallet.id }.forEach { mark ->
                            Label("${mark.at.replace('T', ' ')} · ${formatVnd(mark.actualBalance)}", 12, color = c.Text)
                            mark.bookBalanceAtCheck?.let { book ->
                                Label("Sổ ${formatVnd(book)} · Lệch ${formatVnd(mark.actualBalance - book)}", 12, color = c.TextMuted)
                            }
                            if (mark.needsReview) Label("Cần kiểm tra lại khoảng này", 12, color = c.Amber)
                        }
                        if (wallet.id == state.settings.defaultWalletId) Label("Mặc định khi nhập", 12, color = c.Primary)
                        if (wallet.id == state.settings.driverWalletId) Label("Ví nhận nhanh", 12, color = c.Primary)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            FrameButton("Sửa ví", small = true) {
                                onEvent(LedgerUiEvent.OpenTool(LedgerToolDialog.EditWallet(wallet)))
                            }
                            Spacer(Modifier.width(6.dp))
                            if (res.ambiguousEntries.isEmpty()) FrameButton("Đối soát", small = true) {
                                onEvent(LedgerUiEvent.OpenTool(LedgerToolDialog.Reconcile(wallet.id)))
                            }
                        }
                    }
                }
                val archived = state.wallets.filter { it.archived }
                if (archived.isNotEmpty()) Label("Đã lưu trữ", 13, FontWeight.Bold)
                archived.forEach { wallet ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label(wallet.name, modifier = Modifier.weight(1f), lines = 2)
                        TextButton(onClick = { onEvent(LedgerUiEvent.SaveWallet(wallet, wallet.copy(archived = false),
                            state.settings.defaultWalletId, state.settings.driverWalletId)) }) { Text("Khôi phục") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onEvent(LedgerUiEvent.OpenTool(null)) }) {
                Label("Đóng", 13, FontWeight.SemiBold, c.Primary)
            }
        }
    )
}

@Composable
private fun TransferDialog(state: LedgerUiState, onEvent: (LedgerUiEvent) -> Unit, old: TransferRecord? = null) {
    val c = ShipColors
    val wallets = state.walletBalances.map { it.first }
    val context = LocalContext.current
    val initialDay = rememberSaveable { (old?.date ?: state.today).toEpochDay() }
    val initialMinute = rememberSaveable { (old?.let { toMinuteStamp(it.date, it.time).toLocalTime() } ?: LocalTime.now()).toSecondOfDay() / 60 }
    var epoch by rememberSaveable { mutableLongStateOf(initialDay) }
    var minute by rememberSaveable { mutableIntStateOf(initialMinute) }
    val date = LocalDate.ofEpochDay(epoch)
    val time = LocalTime.ofSecondOfDay(minute * 60L)
    var discard by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val from = old?.fromWalletId ?: wallets.firstOrNull()?.id.orEmpty()
    val to = old?.toWalletId ?: wallets.getOrNull(1)?.id.orEmpty()
    var fromId by rememberSaveable { mutableStateOf(from) }
    var toId by rememberSaveable { mutableStateOf(to) }
    var amountDigits by rememberSaveable { mutableStateOf(old?.amount?.toString().orEmpty()) }
    var feeDigits by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf(old?.note.orEmpty()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val dirty = fromId != from || toId != to || epoch != initialDay || minute != initialMinute ||
        amountDigits.toLongOrNull() != old?.amount || feeDigits.isNotEmpty() || note.trim() != old?.note.orEmpty()
    fun close() = onEvent(LedgerUiEvent.OpenTool(if (old == null) LedgerToolDialog.Wallets else null))
    fun cancel() { if (dirty) discard = true else close() }
    if (deleting && old != null) AlertDialog(onDismissRequest = { deleting = false },
        title = { Text("Xóa chuyển ví?") },
        text = { Text("Xóa tiền chuyển ở cả hai ví. Phí đã ghi riêng vẫn còn trong sổ.") },
        dismissButton = { TextButton(onClick = { deleting = false }) { Text("Hủy") } },
        confirmButton = { TextButton(onClick = { deleting = false; onEvent(LedgerUiEvent.DeleteTransfer(old)) }) {
            Text("Xóa chuyển ví", color = c.Danger)
        } })
    if (discard) AlertDialog(onDismissRequest = { discard = false },
        title = { Text("Bỏ bản chuyển ví?") },
        dismissButton = { TextButton(onClick = { discard = false }) { Text("Tiếp tục nhập") } },
        confirmButton = { TextButton(onClick = ::close) { Text("Bỏ bản nhập", color = c.Danger) } })
    AlertDialog(
        onDismissRequest = ::cancel,
        title = { Label(if (old == null) "Chuyển tiền giữa ví" else "Sửa chuyển ví", 16, FontWeight.Bold, c.Text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Label("Từ ví", 12, FontWeight.SemiBold, c.TextMuted)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    wallets.forEach { w ->
                        FrameButton(w.name, small = true, primary = fromId == w.id) { fromId = w.id }
                    }
                }
                Label("Sang ví", 12, FontWeight.SemiBold, c.TextMuted)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    wallets.forEach { w ->
                        FrameButton(w.name, small = true, primary = toId == w.id) { toId = w.id }
                    }
                }
                OutlinedTextField(
                    value = amountDigits,
                    onValueChange = { amountDigits = it.filter(Char::isDigit).take(12); error = null },
                    label = { Label("Số tiền chuyển (đ)", 12, color = c.TextMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                if (old == null) OutlinedTextField(
                    value = feeDigits,
                    onValueChange = { feeDigits = it.filter(Char::isDigit).take(12); error = null },
                    label = { Label("Phí chuyển (đ, tùy chọn)", 12, color = c.TextMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FrameButton(date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), Modifier.weight(1.4f)) {
                        android.app.DatePickerDialog(context, { _, y, m, d ->
                            epoch = LocalDate.of(y, m + 1, d).toEpochDay()
                        }, date.year, date.monthValue - 1, date.dayOfMonth).apply {
                            datePicker.maxDate = System.currentTimeMillis()
                        }.show()
                    }
                    FrameButton(time.toString(), Modifier.weight(1f)) {
                        android.app.TimePickerDialog(context, { _, h, m -> minute = h * 60 + m },
                            time.hour, time.minute, true).show()
                    }
                }
                val amount = amountDigits.toLongOrNull() ?: 0L
                val fee = feeDigits.toLongOrNull() ?: 0L
                if (amount > 0 && fromId != toId) {
                    val projected = remember(state, amount, fee, date, time, fromId, toId) {
                        val base = ShipGoalPersistedData(wallets = wallets, records = state.allEntries,
                            transfers = state.transfers, checkpoints = state.checkpoints)
                        val move = TransferRecord(old?.id ?: "preview", date, time.toString(), amount, fee, fromId, toId,
                            feeRecordId = if (fee > 0) "preview-fee" else null)
                        if (old == null) UpdateTransactionUseCase().transfer(base, move, state.today)
                        else UpdateTransactionUseCase().reviseTransfer(base, old, move, state.today)
                    }
                    Label("Tổng trừ: " + formatVnd(amount + fee), 13, FontWeight.Bold, c.Text)
                    state.walletBalances.filter { it.first.id == fromId || it.first.id == toId }.forEach { (wallet, before) ->
                        val after = computeWalletBalance(wallet, projected.records, projected.transfers, projected.checkpoints)
                        val summary = when {
                            after.ambiguousEntries.isNotEmpty() -> "Trùng phút, cần xác nhận"
                            !after.known -> "Chưa có số dư đầu kỳ"
                            after.needsReview -> "Cần đối soát lại"
                            else -> formatVnd(before.balance) + " → " + formatVnd(after.balance)
                        }
                        Label(wallet.name + ": " + summary, 12, color = c.TextMuted, lines = 3)
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(60) },
                    label = { Label("Ghi chú", 12, color = c.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (old != null) TextButton(onClick = { deleting = true }) { Text("Xóa chuyển ví", color = c.Danger) }
                (error ?: state.toolError)?.let { Label(it, 12, color = c.Danger) }
            }
        },
        dismissButton = {
            TextButton(onClick = ::cancel) { Label("Quay lại", 13, color = c.TextMuted) }
        },
        confirmButton = {
            TextButton(enabled = old == null || dirty, onClick = {
                val amt = amountDigits.toLongOrNull() ?: 0L
                val fee = feeDigits.toLongOrNull() ?: 0L
                when {
                    wallets.none { it.id == fromId } || wallets.none { it.id == toId } -> error = "Chọn hai ví đang hoạt động."
                    fromId == toId -> error = "Ví nguồn và ví đích phải khác nhau."
                    amt <= 0L -> error = "Nhập số tiền chuyển hợp lệ."
                    else -> onEvent(LedgerUiEvent.CreateTransfer(fromId, toId, amt, fee, date, time, note, old))
                }
            }) {
                Label(if (old == null) "Xác nhận" else "Lưu thay đổi", 13, FontWeight.Bold, c.Primary)
            }
        }
    )
}

@Composable
private fun ReconcileDialog(state: LedgerUiState, walletId: String, onEvent: (LedgerUiEvent) -> Unit) {
    val c = ShipColors
    val pair = state.walletBalances.firstOrNull { it.first.id == walletId } ?: return
    val (wallet, res) = pair
    var actualDigits by rememberSaveable { mutableStateOf(if (res.known) res.balance.toString() else "") }
    var note by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { onEvent(LedgerUiEvent.OpenTool(LedgerToolDialog.Wallets)) },
        title = { Label("Đối soát ${wallet.name}", 16, FontWeight.Bold, c.Text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Label(
                    if (res.known) "Số dư trên sổ: ${formatVnd(res.balance)}" else "Chưa có số dư đầu kỳ",
                    13, FontWeight.Medium, c.TextMuted
                )
                OutlinedTextField(
                    value = actualDigits,
                    onValueChange = { actualDigits = it.filter(Char::isDigit).take(12); error = null },
                    label = { Label("Số dư thực tế hiện có (đ)", 12, color = c.TextMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(80) },
                    label = { Label("Ghi chú mốc đối soát", 12, color = c.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                (error ?: state.toolError)?.let { Label(it, 12, color = c.Danger) }
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(LedgerUiEvent.OpenTool(LedgerToolDialog.Wallets)) }) {
                Label("Quay lại", 13, color = c.TextMuted)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val actual = actualDigits.toLongOrNull()
                if (actual == null) {
                    error = "Nhập số dư thực tế."
                } else {
                    onEvent(LedgerUiEvent.ReconcileWallet(walletId, actual, note))
                }
            }) {
                Label("Lưu mốc", 13, FontWeight.Bold, c.Primary)
            }
        }
    )
}

@Composable
private fun SuggestionsDialog(state: LedgerUiState, onEvent: (LedgerUiEvent) -> Unit) {
    val c = ShipColors
    var deleting by rememberSaveable { mutableStateOf(false) }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Xóa nguồn mẫu?") },
            text = { Text("Xóa nháp và liên kết. Các giao dịch đã ghi vẫn còn trong sổ.") },
            confirmButton = { TextButton(onClick = {
                deleting = false
                onEvent(LedgerUiEvent.DeleteMockSource)
            }) { Text("Xóa nguồn") } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Hủy") } }
        )
        return
    }
    AlertDialog(
        onDismissRequest = { onEvent(LedgerUiEvent.OpenTool(null)) },
        title = { Label("Gợi ý biến động ngân hàng", 16, FontWeight.Bold, c.Text) },
        text = {
            Column(
                Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                state.toolError?.let { Label(it, color = c.Danger, lines = 3) }
                Row(
                    Modifier.fillMaxWidth()
                        .background(c.SurfaceElevated, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Label("Nguồn gợi ý ngân hàng (Mẫu)", 13, FontWeight.SemiBold, c.Text)
                        Label(
                            if (state.suggestionSource.enabled) "Đang bật · chỉ gợi ý, không tự ghi sổ" else "Đang tắt",
                            11, color = c.TextMuted
                        )
                    }
                    Switch(
                        checked = state.suggestionSource.enabled,
                        onCheckedChange = { onEvent(LedgerUiEvent.ToggleSuggestionSource(it)) }
                    )
                }
                if (state.suggestionSource.enabled) {
                    FrameButton("Tạo gợi ý mẫu", Modifier.fillMaxWidth(), small = true) {
                        onEvent(LedgerUiEvent.GenerateMockSuggestion)
                    }
                }
                val config = state.suggestionSource.configRevision
                if (state.suggestionSource.enabled) state.transfers.firstOrNull()?.let { move ->
                    FrameButton("Mô phỏng hai vế · ${formatVnd(move.amount)}", Modifier.fillMaxWidth(), small = true) {
                        onEvent(LedgerUiEvent.GenerateTransferDrafts(move.id, move.revision, config))
                    }
                }
                if (state.suggestionSource.consented) {
                    TextButton(onClick = { deleting = true }) { Text("Xóa nguồn mẫu") }
                }
                state.linkedSuggestions.forEach { draft ->
                    FrameButton("Tháo nối · ${draft.time} · ${formatVnd(draft.amount)}", Modifier.fillMaxWidth(), small = true) {
                        onEvent(LedgerUiEvent.LinkSuggestion(draft, config))
                    }
                }
                if (state.pendingSuggestions.isEmpty()) {
                    Label("Không có gợi ý nào đang chờ xử lý.", 12, color = c.TextMuted)
                } else {
                    state.pendingSuggestions.forEach { sug ->
                        val matches = remember(sug, state.allEntries) {
                            findSuggestionMatches(sug, state.allEntries)
                        }
                        Column(
                            Modifier.fillMaxWidth()
                                .background(c.SurfaceElevated, RoundedCornerShape(10.dp))
                                .border(1.dp, c.Border, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Label(
                                    if (sug.income) "+${formatVnd(sug.amount)}" else "-${formatVnd(sug.amount)}",
                                    14, FontWeight.Bold, if (sug.income) c.Income else c.Expense
                                )
                                Label("${sug.date} ${sug.time}", 11, color = c.TextMuted)
                            }
                            Label(sug.reason, 12, color = c.Text)
                            val transfers = state.transfers.filter { sug.matches(it) }
                            transfers.forEach { transfer ->
                                val leg = if (sug.income) "đến" else "đi"
                                FrameButton("Nối chuyển $leg · ${transfer.time}", Modifier.fillMaxWidth(), small = true) {
                                    onEvent(LedgerUiEvent.LinkSuggestion(sug, config, transfer.id, transfer.revision, true))
                                }
                            }
                            if (matches.isNotEmpty()) {
                                matches.forEach { match ->
                                    val row = match.entry
                                    FrameButton(
                                        "Nối ${row.time} · ${row.note.ifBlank { row.category }}",
                                        Modifier.fillMaxWidth(), small = true
                                    ) {
                                        onEvent(LedgerUiEvent.LinkSuggestion(sug, config, row.id, row.revision))
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (transfers.isEmpty()) FrameButton("Tạo giao dịch", Modifier.weight(1f), small = true) {
                                    onEvent(LedgerUiEvent.CreateFromSuggestion(sug, config))
                                }
                                FrameButton("Bỏ qua", Modifier.weight(1f), small = true) {
                                    onEvent(LedgerUiEvent.IgnoreSuggestion(sug.id))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onEvent(LedgerUiEvent.OpenTool(null)) }) {
                Label("Đóng", 13, FontWeight.SemiBold, c.Primary)
            }
        }
    )
}

@Composable
private fun LegacyReviewDialog(state: LedgerUiState, onEvent: (LedgerUiEvent) -> Unit) {
    val c = ShipColors
    AlertDialog(
        onDismissRequest = { onEvent(LedgerUiEvent.OpenTool(null)) },
        title = { Label("Phân loại thu nhập cũ", 16, FontWeight.Bold, c.Text) },
        text = {
            Column(
                Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.legacyUnknownEntries.isEmpty()) {
                    Label("Tất cả giao dịch cũ đã được phân loại.", 13, color = c.Income)
                } else {
                    state.legacyUnknownEntries.forEach { entry ->
                        Column(
                            Modifier.fillMaxWidth()
                                .background(c.SurfaceElevated, RoundedCornerShape(10.dp))
                                .border(1.dp, c.Border, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Label(entry.note.ifBlank { entry.category }, 13, FontWeight.SemiBold, c.Text)
                                Label(formatVnd(entry.amount), 13, FontWeight.Bold, c.Income)
                            }
                            Label("${entry.date} · ${entry.time}", 11, color = c.TextMuted)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                FrameButton("Đơn chạy", Modifier.weight(1f), small = true, primary = true) {
                                    onEvent(LedgerUiEvent.ResolveLegacy(entry.id, GoalRole.DELIVERY, true))
                                }
                                FrameButton("Thưởng công", Modifier.weight(1f), small = true) {
                                    onEvent(LedgerUiEvent.ResolveLegacy(entry.id, GoalRole.DELIVERY, false))
                                }
                                FrameButton("Thu khác", Modifier.weight(1f), small = true) {
                                    onEvent(LedgerUiEvent.ResolveLegacy(entry.id, GoalRole.NONE, false))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onEvent(LedgerUiEvent.OpenTool(null)) }) {
                Label("Đóng", 13, FontWeight.SemiBold, c.Primary)
            }
        }
    )
}
