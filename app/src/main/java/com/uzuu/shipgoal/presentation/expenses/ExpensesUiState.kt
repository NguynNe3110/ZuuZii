package com.uzuu.shipgoal.presentation.expenses

import com.uzuu.shipgoal.domain.model.*
import java.time.LocalDate

enum class PlanPicker { DEADLINE, WORKDAY }

data class ExpenseDraft(
    val id: String? = null,
    val title: String = "",
    val amount: String = "",
    val category: ExpenseCategory = ExpenseCategory.FOOD,
    val error: String? = null,
    val confirmDelete: Boolean = false
)

data class ExpensesUiState(
    val period: Horizon = Horizon.WEEK,
    val plan: SpendingPlan = ShipGoalPersistedData().plan(period, LocalDate.now()),
    val periods: List<Horizon> = Horizon.defaults,
    val picker: PlanPicker? = null,
    val draft: ExpenseDraft? = null,
    val preview: PlanImpactPreview? = null,
    val hasStagedChanges: Boolean = false
)
