package com.uzuu.shipgoal.domain.model

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

/** Stable keys are shared with the original ledger, including ISO dates for custom periods. */
@ConsistentCopyVisibility
data class Horizon private constructor(val id: String, val label: String, val date: LocalDate? = null) {
    fun end(today: LocalDate): LocalDate = when (this) {
        TODAY -> today
        TOMORROW -> today.plusDays(1)
        WEEK -> today.plusDays(14L - today.dayOfWeek.value)
        MONTH -> YearMonth.from(today).plusMonths(1).atEndOfMonth()
        YEAR -> LocalDate.of(today.year + 1, 12, 31)
        else -> requireNotNull(date)
    }

    companion object {
        val TODAY = Horizon("today", "Hôm nay")
        val TOMORROW = Horizon("tomorrow", "Ngày mai")
        val WEEK = Horizon("week", "Tuần sau")
        val MONTH = Horizon("month", "Tháng sau")
        val YEAR = Horizon("year", "Năm sau")
        val defaults = listOf(TODAY, TOMORROW, WEEK, MONTH, YEAR)
        val dashboard = listOf(TODAY, WEEK, MONTH)
        fun custom(day: LocalDate) = Horizon(day.toString(), day.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), day)
        fun fromId(id: String): Horizon = defaults.firstOrNull { it.id == id } ?: custom(LocalDate.parse(id))
    }
}

data class SpendingPlan(
    val horizon: Horizon, val today: LocalDate, val end: LocalDate,
    val days: List<LocalDate>, val items: List<ExpenseItem>
) {
    val total = items.sumOf { if (it.active) it.amount else 0L }
    val dailyAmount = total.toDouble() / days.size
    val todayAmount = if (today in days) dailyAmount else 0.0
    val share = dailyAmount.roundToLong()
}

fun GoalConfig.daysFor(period: Horizon, today: LocalDate): List<LocalDate> {
    val end = period.end(today)
    workdays[period]?.takeIf { it.isNotEmpty() && it.last() <= end && (it.last() >= today || end < today) }
        ?.let { return it }
    if (end <= today) return listOf(end)
    val count = when (period) {
        Horizon.WEEK -> if (strategy == GoalStrategy.COLLECT_ALL) 1 else shipDaysPerWeek.coerceIn(1, 7)
        Horizon.MONTH -> shipDaysPerWeek.coerceIn(1, 7) * 4
        else -> 1
    }
    val span = ChronoUnit.DAYS.between(today, end)
    return List(count) { index -> today.plusDays(index * span / (count - 1).coerceAtLeast(1)) }
}

fun ShipGoalPersistedData.plan(period: Horizon, today: LocalDate): SpendingPlan =
    SpendingPlan(period, today, period.end(today), goalConfig.daysFor(period, today),
        expenses.filter { it.horizon == period })
