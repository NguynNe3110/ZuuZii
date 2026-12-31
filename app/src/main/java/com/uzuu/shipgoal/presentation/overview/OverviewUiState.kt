package com.uzuu.shipgoal.presentation.overview

import com.uzuu.shipgoal.domain.usecase.Metric
import com.uzuu.shipgoal.domain.usecase.PeriodReport
import java.time.LocalDate

enum class ReportMode(val label: String) { MONTH("Tháng"), MONTHS("12 tháng"), YEAR("Năm") }

data class OverviewUiState(
    val today: LocalDate,
    val selected: LocalDate,
    val mode: ReportMode,
    val metric: Metric,
    val start: LocalDate,
    val endExclusive: LocalDate,
    val report: PeriodReport,
    val choosingPeriod: Boolean,
    val selectedWallet: String = "",
    val wallets: List<com.uzuu.shipgoal.domain.model.Wallet> = emptyList(),
    val choosingMetric: Boolean
) {
    val annual get() = mode != ReportMode.MONTH
}

internal class MonthlySummary(report: PeriodReport, metric: Metric, month: Int) {
    val totals = LongArray(12)
    val categories: List<Pair<String, Long>>
    val activeMonths: Int
    val average: Long
    val peak: Int?

    init {
        report.amounts.forEach { (day, amount) -> totals[day.monthValue - 1] += amount }
        activeMonths = totals.count { it > 0L }
        average = if (activeMonths == 0) 0 else (report.total + activeMonths / 2) / activeMonths
        peak = totals.indices.maxByOrNull { totals[it] }?.takeIf { totals[it] > 0 }?.plus(1)
        categories = report.rows.filterKeys { it.monthValue == month }.values.flatten().groupBy { it.category }
            .map { (name, rows) -> name to if (metric == Metric.COUNT) rows.size.toLong() else rows.sumOf { it.amount } }
            .sortedByDescending { it.second }
    }
}
