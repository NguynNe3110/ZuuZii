package com.uzuu.shipgoal.presentation.app

import com.uzuu.shipgoal.domain.model.MoneyEntry

sealed interface ShipGoalUiEvent {
    data object Resume : ShipGoalUiEvent
    data object StartPreview : ShipGoalUiEvent
    data object EndPreview : ShipGoalUiEvent
    data object Apply : ShipGoalUiEvent
    data object Discard : ShipGoalUiEvent
    data object ClearOrders : ShipGoalUiEvent
    data object ResetSample : ShipGoalUiEvent
    data object PreviewToast : ShipGoalUiEvent
    data object Undo : ShipGoalUiEvent
    data object OpenPreviewPalette : ShipGoalUiEvent
    data object OpenBackup : ShipGoalUiEvent
    data object DismissOverlay : ShipGoalUiEvent
    data class NewEntry(val income: Boolean) : ShipGoalUiEvent
    data class EditEntry(val entry: MoneyEntry) : ShipGoalUiEvent
    data class SaveEntry(val entry: MoneyEntry) : ShipGoalUiEvent
    data class DeleteEntry(val entry: MoneyEntry) : ShipGoalUiEvent
}
