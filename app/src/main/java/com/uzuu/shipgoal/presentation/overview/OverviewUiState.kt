package com.uzuu.shipgoal.presentation.overview

import com.uzuu.shipgoal.domain.usecase.Metric
import com.uzuu.shipgoal.domain.usecase.PeriodReport
import java.time.LocalDate

data class OverviewUiState(
    val today: LocalDate,
    val selected: LocalDate,
    val annual: Boolean,
    val metric: Metric,
    val start: LocalDate,
    val endExclusive: LocalDate,
    val report: PeriodReport,
    val choosingPeriod: Boolean,
    val selectedWallet: String = "",
    val wallets: List<com.uzuu.shipgoal.domain.model.Wallet> = emptyList(),
    val choosingMetric: Boolean
)
