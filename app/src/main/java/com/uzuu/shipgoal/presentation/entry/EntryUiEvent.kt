package com.uzuu.shipgoal.presentation.entry

import com.uzuu.shipgoal.domain.model.MoneyEntry
import java.time.LocalDate
import java.time.LocalTime

sealed interface EntryUiEvent {
    data class Open(val session: String, val initial: MoneyEntry?, val income: Boolean, val defaultWallet: String? = null) : EntryUiEvent
    data class SelectType(val incoming: Boolean) : EntryUiEvent
    data class SelectCategory(val name: String) : EntryUiEvent
    data class EditCategoryName(val name: String) : EntryUiEvent
    data class EditNote(val text: String) : EntryUiEvent
    data class TypeDigits(val digits: String) : EntryUiEvent
    data class Calculate(val add: Boolean) : EntryUiEvent
    data class SetDay(val day: LocalDate) : EntryUiEvent
    data class SetTime(val time: LocalTime) : EntryUiEvent
    data class SelectWallet(val walletId: String) : EntryUiEvent
    data class ToggleGoalDelivery(val enabled: Boolean) : EntryUiEvent
    data class ToggleCountsAsOrder(val enabled: Boolean) : EntryUiEvent
    data class ShowDialog(val dialog: EntryDialog?) : EntryUiEvent
    data object Backspace : EntryUiEvent
    data object Save : EntryUiEvent
    data object Delete : EntryUiEvent
    data object RequestClose : EntryUiEvent
    data object Cancel : EntryUiEvent
}

sealed interface EntryResult {
    data class Save(val entry: MoneyEntry) : EntryResult
    data class Delete(val entry: MoneyEntry) : EntryResult
    data object Cancel : EntryResult
}
