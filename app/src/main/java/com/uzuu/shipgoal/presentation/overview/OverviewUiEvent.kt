package com.uzuu.shipgoal.presentation.overview

import com.uzuu.shipgoal.domain.usecase.Metric
import java.time.LocalDate
import java.time.YearMonth

sealed interface OverviewUiEvent {
    data class SelectDay(val date: LocalDate) : OverviewUiEvent
    data class SelectMetric(val metric: Metric) : OverviewUiEvent
    data class SelectPeriod(val period: YearMonth) : OverviewUiEvent
    data class SetAnnual(val annual: Boolean) : OverviewUiEvent
    data object PreviousPeriod : OverviewUiEvent
    data object NextPeriod : OverviewUiEvent
    data class SelectWallet(val id: String) : OverviewUiEvent
    data object ShowPeriodPicker : OverviewUiEvent
    data object ShowMetricPicker : OverviewUiEvent
    data object DismissPicker : OverviewUiEvent
}
