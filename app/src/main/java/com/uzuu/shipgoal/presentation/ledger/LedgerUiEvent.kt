package com.uzuu.shipgoal.presentation.ledger

import com.uzuu.shipgoal.domain.model.CheckpointOrderDecision
import com.uzuu.shipgoal.domain.model.GoalRole
import com.uzuu.shipgoal.domain.model.BankSuggestion
import java.time.YearMonth
import com.uzuu.shipgoal.domain.model.Wallet

sealed interface LedgerUiEvent {
    data class SelectWallet(val id: String) : LedgerUiEvent
    data object ShowPeriodPicker : LedgerUiEvent
    data object DismissPeriodPicker : LedgerUiEvent
    data class SelectPeriod(val period: YearMonth) : LedgerUiEvent
    data class OpenTool(val dialog: LedgerToolDialog?) : LedgerUiEvent
    data class SaveWallet(val original: Wallet?, val next: Wallet, val defaultId: String?, val driverId: String) : LedgerUiEvent
    data class DeleteTransfer(val original: com.uzuu.shipgoal.domain.model.TransferRecord) : LedgerUiEvent
    data class CreateTransfer(
        val fromWalletId: String,
        val toWalletId: String,
        val amount: Long,
        val fee: Long,
        val date: java.time.LocalDate,
        val time: java.time.LocalTime,
        val note: String,
        val original: com.uzuu.shipgoal.domain.model.TransferRecord? = null
    ) : LedgerUiEvent

    data class ReconcileWallet(
        val walletId: String,
        val actualBalance: Long,
        val note: String
    ) : LedgerUiEvent

    data class ResolveAmbiguous(
        val checkpointId: String,
        val entryId: String,
        val decision: CheckpointOrderDecision
    ) : LedgerUiEvent

    data class ResolveLegacy(
        val entryId: String,
        val role: GoalRole,
        val countsAsOrder: Boolean
    ) : LedgerUiEvent

    data class ToggleSuggestionSource(val enabled: Boolean) : LedgerUiEvent
    data class GenerateTransferDrafts(val id: String, val revision: Int, val config: Int) : LedgerUiEvent
    data object GenerateMockSuggestion : LedgerUiEvent
    data object DeleteMockSource : LedgerUiEvent
    data class LinkSuggestion(val draft: BankSuggestion, val config: Int, val target: String? = null,
                              val revision: Int = 0, val transfer: Boolean = false) : LedgerUiEvent
    data class CreateFromSuggestion(val draft: BankSuggestion, val config: Int) : LedgerUiEvent
    data class IgnoreSuggestion(val suggestionId: String) : LedgerUiEvent
}
