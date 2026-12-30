package com.uzuu.shipgoal.presentation.ledger

import com.uzuu.shipgoal.domain.model.CheckpointOrderDecision
import com.uzuu.shipgoal.domain.model.GoalRole
import java.time.YearMonth

sealed interface LedgerUiEvent {
    data object ShowPeriodPicker : LedgerUiEvent
    data object DismissPeriodPicker : LedgerUiEvent
    data class SelectPeriod(val period: YearMonth) : LedgerUiEvent
    data class OpenTool(val dialog: LedgerToolDialog?) : LedgerUiEvent
    data class CreateTransfer(
        val fromWalletId: String,
        val toWalletId: String,
        val amount: Long,
        val fee: Long,
        val note: String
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
    data object GenerateMockSuggestion : LedgerUiEvent
    data class LinkSuggestion(val suggestionId: String, val entryId: String, val revision: Int) : LedgerUiEvent
    data class CreateFromSuggestion(val suggestionId: String) : LedgerUiEvent
    data class IgnoreSuggestion(val suggestionId: String) : LedgerUiEvent
}
