package com.uzuu.shipgoal.domain.usecase

import com.uzuu.shipgoal.domain.model.MoneyEntry
import com.uzuu.shipgoal.domain.model.ShipGoalPersistedData
import com.uzuu.shipgoal.domain.model.entries
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class Totals(val income: Long, val spent: Long) {
    val balance get() = income - spent
}

data class LedgerDay(val entries: List<MoneyEntry>) {
    val totals = Totals(
        entries.sumOf { if (it.income) it.amount else 0L },
        entries.sumOf { if (it.income) 0L else it.amount }
    )
}

data class LedgerMonth(val days: Map<LocalDate, LedgerDay>) {
    val totals = Totals(
        days.values.sumOf { it.totals.income },
        days.values.sumOf { it.totals.spent }
    )
}

enum class Metric { SPENDING, INCOME, COUNT }

data class PeriodReport(val rows: Map<LocalDate, List<MoneyEntry>>, val amounts: Map<LocalDate, Long>) {
    val total = amounts.values.sum()
    val peak = amounts.values.maxOrNull() ?: 0L
}

class Ledger(val entries: List<MoneyEntry>) {
    private val days = entries.groupBy { it.date }.mapValues { LedgerDay(it.value) }
    private val periods = days.entries.groupBy { YearMonth.from(it.key) }.mapValues { (_, group) ->
        LedgerMonth(group.associate { it.key to it.value })
    }
    val months = periods.keys.sortedDescending()
    fun forWallet(id: String) = if (id.isEmpty()) this else Ledger(entries.filter { it.walletId == id })
    fun month(period: YearMonth) = periods[period] ?: LedgerMonth(emptyMap())

    fun report(start: LocalDate, endExclusive: LocalDate, metric: Metric): PeriodReport {
        val rows = days.asSequence().filter { it.key >= start && it.key < endExclusive }
            .associate { (date, day) ->
                date to day.entries.filter { it.income == (metric == Metric.INCOME) }
            }.filterValues { it.isNotEmpty() }
        return PeriodReport(rows, rows.mapValues { (_, day) ->
            if (metric == Metric.COUNT) day.size.toLong() else day.sumOf { it.amount }
        })
    }
}

class BuildLedgerUseCase @Inject constructor() {
    operator fun invoke(data: ShipGoalPersistedData) = Ledger(
        data.entries().sortedWith(compareByDescending<MoneyEntry> { it.date }.thenByDescending { it.time })
    )
}
