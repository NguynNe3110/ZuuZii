package com.uzuu.shipgoal.presentation.cockpit

import com.uzuu.shipgoal.domain.model.*

data class CockpitUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val data: ShipGoalPersistedData = ShipGoalPersistedData(),
    val metrics: GoalMetrics = computeMetrics(data.expenses, data.orders, data.goalConfig),
    val editingChips: Boolean = false,
    val showOrderTitle: Boolean = false,
    val draftOrderTitle: String = "",
    val draftOrderAmount: String = "",
    val orderError: String? = null,
    val editingOrderId: String? = null,
    val celebration: Int = 0,
    val lastAddedOrderId: String? = null,
    val showGoalHistory: Boolean = false,
    val showGoalModeDialog: Boolean = false,
    val draftMode: GoalMode = data.goalSettings.mode,
    val draftFixedAmount: String = data.goalSettings.fixedAmount.toString()
) {
    val proposedSettings: GoalSettings?
        get() {
            val current = data.goalSettings
            if (draftMode == GoalMode.PLAN) return current.copy(mode = draftMode)
            val amount = draftFixedAmount.toLongOrNull() ?: return null
            if (amount !in 1..999_999_999_999L) return null
            return current.copy(mode = draftMode, fixedAmount = amount)
        }
}
