package com.uzuu.shipgoal.presentation.expenses

import com.uzuu.shipgoal.domain.model.*
import java.time.LocalDate

sealed interface ExpensesUiEvent {
    data class Filter(val filter: Horizon) : ExpensesUiEvent
    data class Pick(val kind: PlanPicker) : ExpensesUiEvent
    data class ChooseDay(val day: LocalDate) : ExpensesUiEvent
    data class RemoveDay(val day: LocalDate) : ExpensesUiEvent
    data class Edit(val item: ExpenseItem? = null) : ExpensesUiEvent
    data class Title(val value: String) : ExpensesUiEvent
    data class Amount(val value: String) : ExpensesUiEvent
    data class Category(val value: ExpenseCategory) : ExpensesUiEvent
    data class Toggle(val id: String) : ExpensesUiEvent
    data object Dismiss : ExpensesUiEvent
    data object Submit : ExpensesUiEvent
    data object Remove : ExpensesUiEvent
    data object ApplyPlan : ExpensesUiEvent
    data object DiscardPlan : ExpensesUiEvent
}
