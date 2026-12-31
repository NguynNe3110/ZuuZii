package com.uzuu.shipgoal.presentation.cockpit

import com.uzuu.shipgoal.domain.model.GoalMode

sealed interface CockpitUiEvent {
    data object Retry : CockpitUiEvent
    data object ToggleChips : CockpitUiEvent
    data object ToggleTitle : CockpitUiEvent
    data object Submit : CockpitUiEvent
    data class Amount(val value: String) : CockpitUiEvent
    data class Title(val value: String) : CockpitUiEvent
    data class Add(val amount: Long) : CockpitUiEvent
    data class SaveChips(val amounts: List<Long>) : CockpitUiEvent
    data class Edit(val id: String) : CockpitUiEvent
    data class Rename(val id: String, val title: String) : CockpitUiEvent
    data class Remove(val id: String) : CockpitUiEvent
    data object ApplyGoal : CockpitUiEvent
    data class SelectQuickWallet(val id: String) : CockpitUiEvent
    data object ToggleGoalHistory : CockpitUiEvent
    data object ToggleGoalModeDialog : CockpitUiEvent
    data class SetGoalMode(val mode: GoalMode) : CockpitUiEvent
    data class SetFixedAmount(val digits: String) : CockpitUiEvent
}
