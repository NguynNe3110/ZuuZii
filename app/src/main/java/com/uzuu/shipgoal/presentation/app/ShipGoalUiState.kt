package com.uzuu.shipgoal.presentation.app

import com.uzuu.shipgoal.domain.model.*

sealed interface AppOverlay {
    data object PreviewPalette : AppOverlay
    data object Backup : AppOverlay
    data class Entry(
        val income: Boolean,
        val initial: MoneyEntry?,
        val entries: List<MoneyEntry>,
        val wallets: List<Wallet> = DEFAULT_WALLETS,
        val defaultWallet: String? = null,
        val saving: Boolean = false,
        val saveError: String? = null
    ) : AppOverlay
}

data class ShipGoalUiState(
    val overlay: AppOverlay? = null,
    val isLoading: Boolean = true,
    val appearance: Appearance = Appearance(),
    val draft: Appearance? = null,
    val previewing: Boolean = false,
    val dayLabel: String = currentDayLabel(),
    val data: ShipGoalPersistedData = ShipGoalPersistedData(),
    val metrics: GoalMetrics = computeMetrics(data.expenses, data.orders, data.goalConfig),
    val toast: ToastMessage? = null
)
