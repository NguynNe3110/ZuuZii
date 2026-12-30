package com.uzuu.shipgoal.domain.usecase

import com.uzuu.shipgoal.domain.model.*
import java.time.LocalDate
import javax.inject.Inject

class UpdatePlanUseCase @Inject constructor() {
    fun workday(
        data: ShipGoalPersistedData, period: Horizon, day: LocalDate, add: Boolean,
        today: LocalDate = LocalDate.now()
    ): ShipGoalPersistedData {
        val current = data.goalConfig.daysFor(period, today)
        if (add && (day !in today..period.end(today) || day in current)) return data
        if (!add && (current.size < 2 || day !in current)) return data
        val days = if (add) (current + day).sorted() else current - day
        val config = data.goalConfig.copy(workdays = data.goalConfig.workdays + (period to days))
        return data.copy(goalConfig = config)
    }

    fun save(data: ShipGoalPersistedData, item: ExpenseItem): ShipGoalPersistedData {
        require(item.amount in 1L..999_999_999_999L && item.title.isNotBlank())
        val existing = data.expenses.indexOfFirst { it.id == item.id }
        return data.copy(expenses = if (existing < 0) listOf(item) + data.expenses
            else data.expenses.toMutableList().apply { set(existing, item) })
    }

    fun remove(data: ShipGoalPersistedData, id: String) =
        data.copy(expenses = data.expenses.filterNot { it.id == id })

    fun toggle(data: ShipGoalPersistedData, id: String) =
        data.copy(expenses = data.expenses.map { if (it.id == id) it.copy(active = !it.active) else it })
}
