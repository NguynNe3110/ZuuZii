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
    private val period = savedState.getStateFlow(PERIOD, YearMonth.now().toString())
    private val choosing = savedState.getStateFlow(CHOOSING, false)
    private val toolDialog = MutableStateFlow<LedgerToolDialog?>(null)

    val uiState: StateFlow<LedgerUiState> = combine(
        session.ledger, session.data, period, choosing, toolDialog
    ) { ledger, data, period, choosing, dialog ->
        stateFor(ledger, data, period, choosing, dialog)
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000),
        stateFor(session.ledger.value, session.data.value, period.value, choosing.value, null)
    )

    fun onEvent(event: LedgerUiEvent) {
        when (event) {
            LedgerUiEvent.ShowPeriodPicker -> savedState[CHOOSING] = true
            LedgerUiEvent.DismissPeriodPicker -> savedState[CHOOSING] = false
            is LedgerUiEvent.SelectPeriod -> {
                if (event.period.year < 1900 || event.period > YearMonth.now()) return
                savedState[PERIOD] = event.period.toString()
                savedState[CHOOSING] = false
            }

            is LedgerUiEvent.OpenTool -> toolDialog.value = event.dialog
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

            LedgerUiEvent.GenerateMockSuggestion -> generateMockSuggestion()
            is LedgerUiEvent.LinkSuggestion -> linkSuggestion(event.suggestionId, event.entryId, event.revision)
            is LedgerUiEvent.CreateFromSuggestion -> createFromSuggestion(event.suggestionId)
            is LedgerUiEvent.IgnoreSuggestion -> ignoreSuggestion(event.suggestionId)
        }
    }

    private fun createTransfer(event: LedgerUiEvent.CreateTransfer) {
        if (event.amount <= 0L || event.fromWalletId == event.toWalletId) return
        val today = LocalDate.now()
        val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        val feeRecordId = if (event.fee > 0L) "fee-${UUID.randomUUID().toString().take(8)}" else null
        val transfer = TransferRecord(
            id = "tr-${UUID.randomUUID().toString().take(8)}",
            date = today,
            time = time,
            amount = event.amount,
            fee = event.fee.coerceAtLeast(0L),
            fromWalletId = event.fromWalletId,
            toWalletId = event.toWalletId,
            note = event.note.trim().ifBlank { "Chuyển ví" },
            feeRecordId = feeRecordId
        )
        session.update { data ->
            var next = data.copy(transfers = listOf(transfer) + data.transfers)
            if (feeRecordId != null) {
                val feeEntry = MoneyEntry(
                    id = feeRecordId,
                    date = today,
                    time = time,
                    amount = event.fee,
                    income = false,
                    category = "Phí chuyển",
                    note = "Phí chuyển ví",
                    walletId = event.fromWalletId
                )
                next = transactions(next, feeEntry, today)
            }
            next
        }
        toolDialog.value = LedgerToolDialog.Wallets
        feedback.show("Đã ghi nhận chuyển ví ${formatVnd(event.amount)}")
    }

    private fun reconcileWallet(event: LedgerUiEvent.ReconcileWallet) {
        val nowStr = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"))
        session.update { data ->
            val wallet = data.wallets.firstOrNull { it.id == event.walletId } ?: return@update data
            val allEntries = data.entries()
            val current = computeWalletBalance(wallet, allEntries, data.transfers, data.checkpoints)
            val kind = when {
                !current.known -> CheckpointKind.OPENING
                current.balance == event.actualBalance -> CheckpointKind.MATCHED
                else -> CheckpointKind.REBASE
            }
            val cpId = "cp-${UUID.randomUUID().toString().take(8)}"
            val updatedOld = data.checkpoints.map { cp ->
                if (cp.walletId == event.walletId && cp.replacedById == null && cp.needsReview) {
                    cp.copy(needsReview = false, replacedById = cpId)
                } else cp
            }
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
            data.copy(checkpoints = updatedOld + newCp)
        }
        toolDialog.value = LedgerToolDialog.Wallets
        feedback.show("Đã đối soát số dư ví")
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
        session.update { data ->
            val target = data.entries().firstOrNull { it.id == event.entryId } ?: return@update data
            val updated = target.copy(
                goalRole = event.role,
                countsAsOrder = event.role == GoalRole.DELIVERY && event.countsAsOrder,
                order = event.role == GoalRole.DELIVERY && event.countsAsOrder
            )
            transactions(data, updated)
        }
        feedback.show("Đã phân loại giao dịch cũ")
    }

    private fun generateMockSuggestion() {
        if (!session.data.value.suggestionSource.enabled) return
        val today = LocalDate.now()
        val time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        val sug = BankSuggestion(
            id = "sug-${UUID.randomUUID().toString().take(8)}",
            sourceId = "mock-bank",
            walletId = "bank",
            amount = listOf(45_000L, 120_000L, 35_000L).random(),
            income = true,
            date = today,
            time = time,
            reason = "Biến động số dư MB cá nhân (mẫu)"
        )
        session.update { it.copy(suggestions = listOf(sug) + it.suggestions) }
    }

    private fun linkSuggestion(suggestionId: String, entryId: String, revision: Int) {
        val current = session.data.value
        val pending =
            current.suggestions.singleOrNull { it.id == suggestionId && it.status == SuggestionStatus.PENDING }
                ?: return
        if (findSuggestionMatches(
                pending,
                current.entries()
            ).none { it.entry.id == entryId && it.entry.revision == revision }
        ) {
            feedback.show("Giao dịch đã thay đổi. Hãy đối chiếu lại.")
            return
        }
        session.update { data ->
            data.copy(suggestions = data.suggestions.map { s ->
                if (s.id == suggestionId) s.copy(status = SuggestionStatus.LINKED, linkedEntryId = entryId) else s
            })
        }
        feedback.show("Đã liên kết gợi ý với giao dịch")
    }

    private fun createFromSuggestion(suggestionId: String) {
        session.update { data ->
            val sug = data.suggestions.singleOrNull { it.id == suggestionId && it.status == SuggestionStatus.PENDING }
                ?: return@update data
            val entryId = "m-${UUID.randomUUID().toString().take(8)}"
            val newEntry = MoneyEntry(
                id = entryId,
                date = sug.date,
                time = sug.time,
                amount = sug.amount,
                income = sug.income,
                category = if (sug.income) "Thu nhập" else "Chi tiêu",
                note = sug.reason,
                order = false,
                walletId = sug.walletId ?: "bank",
                goalRole = GoalRole.NONE,
                countsAsOrder = false
            )
            val withEntry = transactions(data, newEntry)
            withEntry.copy(suggestions = withEntry.suggestions.map { s ->
                if (s.id == suggestionId) s.copy(status = SuggestionStatus.CREATED, linkedEntryId = entryId) else s
            })
        }
        feedback.show("Đã tạo giao dịch từ gợi ý")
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
        val months = (ledger.months + current).distinct().sortedDescending()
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
            walletBalances = balances,
            legacyUnknownEntries = legacyUnknown,
            pendingSuggestions = pendingSug,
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
