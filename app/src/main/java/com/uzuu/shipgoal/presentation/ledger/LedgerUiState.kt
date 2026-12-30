package com.uzuu.shipgoal.presentation.ledger

import com.uzuu.shipgoal.domain.model.*
import com.uzuu.shipgoal.domain.usecase.LedgerMonth
import java.time.LocalDate
import java.time.YearMonth

sealed interface LedgerToolDialog {
    data object Wallets : LedgerToolDialog
    data class EditWallet(val wallet: Wallet?) : LedgerToolDialog
    data object Transfer : LedgerToolDialog
    data class EditTransfer(val original: TransferRecord) : LedgerToolDialog
    data class Reconcile(val walletId: String) : LedgerToolDialog
    data object Suggestions : LedgerToolDialog
    data object LegacyReview : LedgerToolDialog
}

data class LedgerUiState(
    val today: LocalDate,
    val period: YearMonth,
    val month: LedgerMonth,
    val older: YearMonth?,
    val newer: YearMonth?,
    val available: List<YearMonth>,
    val choosingPeriod: Boolean,
    val selectedWallet: String = "",
    val wallets: List<Wallet> = emptyList(),
    val settings: GoalSettings = GoalSettings(),
    val walletBalances: List<Pair<Wallet, WalletBalanceResult>> = emptyList(),
    val legacyUnknownEntries: List<MoneyEntry> = emptyList(),
    val transfers: List<TransferRecord> = emptyList(),
    val checkpoints: List<WalletCheckpoint> = emptyList(),
    val linkedSuggestions: List<BankSuggestion> = emptyList(),
    val pendingSuggestions: List<BankSuggestion> = emptyList(),
    val suggestionSource: SuggestionSourceConfig = SuggestionSourceConfig(),
    val allEntries: List<MoneyEntry> = emptyList(),
    val toolError: String? = null,
    val toolDialog: LedgerToolDialog? = null
)
