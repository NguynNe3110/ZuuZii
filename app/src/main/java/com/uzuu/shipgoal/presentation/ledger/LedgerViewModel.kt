package com.uzuu.shipgoal.presentation.ledger

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uzuu.shipgoal.domain.model.*
import com.uzuu.shipgoal.domain.usecase.Ledger
import com.uzuu.shipgoal.domain.usecase.ShipGoalSession
import com.uzuu.shipgoal.domain.usecase.UpdateTransactionUseCase
import com.uzuu.shipgoal.presentation.app.Feedback
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.*

@HiltViewModel
class LedgerViewModel @Inject constructor(
    private val session: ShipGoalSession,
    private val transactions: UpdateTransactionUseCase,
    private val feedback: Feedback,
    private val savedState: SavedStateHandle
) : ViewModel() {
    private val wallet = savedState.getStateFlow("Ledger.wallet", "")
    private val period = savedState.getStateFlow(PERIOD, YearMonth.now().toString())
    private val choosing = savedState.getStateFlow(CHOOSING, false)
    private var savingTool = false
    private val toolError = MutableStateFlow<String?>(null)
    private val toolDialog = MutableStateFlow<LedgerToolDialog?>(null)

    val uiState: StateFlow<LedgerUiState> = combine(
        session.ledger, session.data, period, choosing, combine(toolDialog, wallet) { dialog, id -> dialog to id }
    ) { ledger, data, period, choosing, dialog ->
        val id = dialog.second.takeIf { key -> data.wallets.any { it.id == key } }.orEmpty()
        stateFor(ledger.forWallet(id), data, period, choosing, dialog.first).copy(selectedWallet = id)
    }.combine(toolError) { state, error -> state.copy(toolError = error) }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000),
        stateFor(session.ledger.value, session.data.value, period.value, choosing.value, null)
    )

    fun onEvent(event: LedgerUiEvent) {
        when (event) {
            is LedgerUiEvent.SelectWallet -> savedState["Ledger.wallet"] = event.id
            LedgerUiEvent.ShowPeriodPicker -> savedState[CHOOSING] = true
            LedgerUiEvent.DismissPeriodPicker -> savedState[CHOOSING] = false
            is LedgerUiEvent.SelectPeriod -> {
                if (event.period.year < 1900 || event.period > YearMonth.now()) return
                savedState[PERIOD] = event.period.toString()
                savedState[CHOOSING] = false
            }

            is LedgerUiEvent.OpenTool -> if (!savingTool) {
                toolError.value = null
                toolDialog.value = event.dialog
            }

            is LedgerUiEvent.SaveWallet -> saveTool("Đã cập nhật ví") { data ->
                data.updateWallet(event.original, event.next, event.defaultId, event.driverId, LocalDateTime.now())
            }

            is LedgerUiEvent.DeleteTransfer -> saveTool("Đã xóa chuyển ví", null) { data ->
                transactions.reviseTransfer(data, event.original, null, LocalDate.now())
            }
            is LedgerUiEvent.CreateTransfer -> createTransfer(event)
            is LedgerUiEvent.ReconcileWallet -> reconcileWallet(event)
            is LedgerUiEvent.ResolveAmbiguous -> resolveAmbiguous(event)
            is LedgerUiEvent.ResolveLegacy -> resolveLegacy(event)
            is LedgerUiEvent.ToggleSuggestionSource -> {
                session.update {
                    it.copy(
                        suggestionSource = it.suggestionSource.copy(
                            enabled = event.enabled,
                            consented = event.enabled || it.suggestionSource.consented,
                            permissionGranted = event.enabled,
                            configRevision = it.suggestionSource.configRevision + 1
                        )
                    )
                }
            }

            is LedgerUiEvent.GenerateTransferDrafts -> session.update { data ->
                val source = data.suggestionSource
                if (!source.enabled || source.configRevision != event.config) return@update data
                val move = data.transfers.singleOrNull { it.id == event.id && it.revision == event.revision }
                    ?: return@update data
                val drafts = listOf(false, true).mapNotNull { incoming ->
                    val key = "${move.id}:$incoming"
                    if (data.suggestions.any { it.dedupKey == key }) return@mapNotNull null
                    BankSuggestion(
                        "sug-${UUID.randomUUID()}", source.activeSourceId,
                        if (incoming) move.toWalletId else move.fromWalletId, move.amount, incoming,
                        move.date, move.time, reason = if (incoming) "Chuyển đến (mẫu)" else "Chuyển đi (mẫu)",
                        dedupKey = key
                    )
                }
                data.copy(suggestions = drafts + data.suggestions)
            }

            LedgerUiEvent.GenerateMockSuggestion -> generateMockSuggestion()
            is LedgerUiEvent.LinkSuggestion -> session.update { current ->
                val next = current.changeLink(event.draft, event.config, event.target, event.revision, event.transfer)
                if (next == current) feedback.show("Dữ liệu đã thay đổi. Hãy đối chiếu lại.")
                next
            }

            LedgerUiEvent.DeleteMockSource -> session.update {
                it.copy(
                    suggestions = emptyList(), suggestionSource = SuggestionSourceConfig(
                        configRevision = it.suggestionSource.configRevision + 1
                    )
                )
            }

            is LedgerUiEvent.CreateFromSuggestion -> createFromSuggestion(event)
            is LedgerUiEvent.IgnoreSuggestion -> ignoreSuggestion(event.suggestionId)
        }
    }

    private fun saveTool(message: String, destination: LedgerToolDialog? = LedgerToolDialog.Wallets, change: (ShipGoalPersistedData) -> ShipGoalPersistedData) {
        if (savingTool) return
        savingTool = true
        toolError.value = null
        session.update(onSaved = {
            savingTool = false
            toolDialog.value = destination
            feedback.show(message)
        }, onFailure = {
            savingTool = false
            toolError.value = "Chưa lưu được. Hãy thử lại."
        }) { current ->
            val next = change(current)
            if (next == current) {
                savingTool = false
                toolError.value = "Dữ liệu đã thay đổi. Hãy kiểm tra lại."
            }
            next
        }
    }

    private fun createTransfer(event: LedgerUiEvent.CreateTransfer) {
        val transfer = TransferRecord(
            id = event.original?.id ?: UUID.randomUUID().toString(), date = event.date,
            time = event.time.format(DateTimeFormatter.ofPattern("HH:mm")),
            amount = event.amount, fee = event.fee, fromWalletId = event.fromWalletId,
            toWalletId = event.toWalletId, note = event.note.trim().ifBlank { "Chuyển ví" },
            feeRecordId = if (event.fee > 0) UUID.randomUUID().toString() else null
        )
        if (event.original != null) {
            saveTool("Đã sửa chuyển ví", null) { data ->
                transactions.reviseTransfer(data, event.original, transfer, LocalDate.now())
            }
            return
        }
        saveTool("Đã ghi nhận chuyển ví " + formatVnd(event.amount)) { data ->
            transactions.transfer(data, transfer, LocalDate.now())
        }
    }

    private fun reconcileWallet(event: LedgerUiEvent.ReconcileWallet) {
        val nowStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"))
        saveTool("Đã lưu mốc số dư") { data ->
            val wallet = data.wallets.firstOrNull { it.id == event.walletId } ?: return@saveTool data
            val allEntries = data.entries()
            val current = computeWalletBalance(wallet, allEntries, data.transfers, data.checkpoints)
            val kind = when {
                !current.known -> CheckpointKind.OPENING
                current.balance == event.actualBalance -> CheckpointKind.MATCHED
                else -> CheckpointKind.REBASE
            }
            val cpId = "cp-${UUID.randomUUID()}"
            val newCp = WalletCheckpoint(
                id = cpId,
                walletId = event.walletId,
                at = nowStr,
                actualBalance = event.actualBalance,
                bookBalanceAtCheck = if (current.known) current.balance else null,
                kind = kind,
                needsReview = false,
                note = event.note.trim()
            )
            data.copy(checkpoints = data.checkpoints + newCp)
        }
    }

    private fun resolveAmbiguous(event: LedgerUiEvent.ResolveAmbiguous) {
        session.update { data ->
            val next = data.checkpoints.map { cp ->
                if (cp.id != event.checkpointId) cp else {
                    val others = cp.choices.filterNot { it.entryId == event.entryId }
                    val rev = (cp.choices.firstOrNull { it.entryId == event.entryId }?.revision ?: 0) + 1
                    cp.copy(
                        choices = others + CheckpointOrderChoice(
                            event.entryId,
                            decision = event.decision,
                            revision = rev
                        )
                    )
                }
            }
            data.copy(checkpoints = next)
        }
    }

    private fun resolveLegacy(event: LedgerUiEvent.ResolveLegacy) {
        session.update(onSaved = { feedback.show("Đã phân loại giao dịch cũ") }) { data ->
            val target = data.entries().firstOrNull { it.id == event.entryId } ?: return@update data
            val updated = target.copy(
                goalRole = event.role,
                countsAsOrder = event.role == GoalRole.DELIVERY && event.countsAsOrder,
                order = event.role == GoalRole.DELIVERY && event.countsAsOrder
            )
            transactions(data, updated)
        }
    }

    private fun generateMockSuggestion() {
        if (!session.data.value.suggestionSource.enabled) return
        val bank = session.data.value.wallets.firstOrNull { it.icon == "bank" && !it.archived }
        if (bank == null) {
            toolError.value = "Cần một ví ngân hàng đang hoạt động để tạo gợi ý mẫu."
            return
        }
        val today = LocalDate.now()
        val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        val sug = BankSuggestion(
            id = "sug-${UUID.randomUUID()}",
            sourceId = "mock-bank",
            walletId = bank.id,
            amount = listOf(45_000L, 120_000L, 35_000L).random(),
            income = true,
            date = today,
            time = time,
            reason = "Biến động số dư ngân hàng (mẫu)"
        )
        val source = session.data.value.suggestionSource
        session.update {
            if (it.suggestionSource != source) it else it.copy(suggestions = listOf(sug) + it.suggestions)
        }
    }

    private fun createFromSuggestion(event: LedgerUiEvent.CreateFromSuggestion) {
        val suggestionId = event.draft.id
        session.update(onSaved = { feedback.show("Đã tạo giao dịch từ gợi ý") }) { data ->
            if (event.config != data.suggestionSource.configRevision || event.draft !in data.suggestions ||
                event.draft.expiresAtMillis <= System.currentTimeMillis() || data.transfers.any { event.draft.matches(it) }
            ) return@update data
            val sug = data.suggestions.singleOrNull { it.id == suggestionId && it.status == SuggestionStatus.PENDING }
                ?: return@update data
            val walletId = sug.walletId ?: data.entryWallet(sug.income)
            if (walletId == null || data.wallets.none { it.id == walletId && !it.archived }) {
                toolError.value = "Khôi phục ví trước khi ghi giao dịch."
                return@update data
            }
            val entryId = "m-${UUID.randomUUID()}"
            val newEntry = MoneyEntry(
                id = entryId,
                date = sug.date,
                time = sug.time,
                amount = sug.amount,
                income = sug.income,
                category = if (sug.income) "Thu nhập" else "Chi tiêu",
                note = sug.reason,
                order = false,
                walletId = walletId,
                goalRole = GoalRole.NONE,
                countsAsOrder = false
            )
            val withEntry = transactions(data, newEntry)
            withEntry.copy(suggestions = withEntry.suggestions.map { s ->
                if (s.id == suggestionId) s.copy(status = SuggestionStatus.CREATED, linkedEntryId = entryId) else s
            })
        }
    }

    private fun ignoreSuggestion(suggestionId: String) {
        session.update { data ->
            data.copy(suggestions = data.suggestions.map { s ->
                if (s.id == suggestionId && s.status == SuggestionStatus.PENDING) s.copy(
                    status = SuggestionStatus.IGNORED,
                    ignoredAtMillis = System.currentTimeMillis()
                ) else s
            })
        }
    }

    private fun stateFor(
        ledger: Ledger,
        data: ShipGoalPersistedData,
        selected: String,
        choosing: Boolean,
        dialog: LedgerToolDialog?
    ): LedgerUiState {
        val today = LocalDate.now()
        val current = YearMonth.from(today)
        val month = YearMonth.parse(selected).coerceAtMost(current)
        val transferMonths = data.transfers.filter {
            wallet.value.isEmpty() || wallet.value == it.fromWalletId || wallet.value == it.toWalletId
        }.map { YearMonth.from(it.date) }
        val months = (ledger.months + transferMonths + current).distinct().sortedDescending()
        val entries = data.entries()
        val balances = data.wallets.filter { !it.archived }.map { w ->
            w to computeWalletBalance(w, entries, data.transfers, data.checkpoints)
        }
        val legacyUnknown = entries.filter { it.income && it.goalRole == GoalRole.LEGACY_UNKNOWN }
        val pendingSug = data.suggestions.filter { it.status == SuggestionStatus.PENDING }
        return LedgerUiState(
            today = today,
            period = month,
            month = ledger.month(month),
            older = months.firstOrNull { it < month },
            newer = months.lastOrNull { it > month },
            available = months,
            choosingPeriod = choosing,
            wallets = data.wallets, settings = data.goalSettings,
            walletBalances = balances,
            legacyUnknownEntries = legacyUnknown,
            pendingSuggestions = pendingSug,
            linkedSuggestions = data.suggestions.filter { it.status == SuggestionStatus.LINKED },
            transfers = data.transfers,
            checkpoints = data.checkpoints,
            suggestionSource = data.suggestionSource,
            allEntries = entries,
            toolDialog = dialog
        )
    }

    private companion object {
        const val PERIOD = "ledger.period"
        const val CHOOSING = "ledger.choosing"
    }
}
