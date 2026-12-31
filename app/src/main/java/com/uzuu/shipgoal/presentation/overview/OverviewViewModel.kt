package com.uzuu.shipgoal.presentation.overview

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uzuu.shipgoal.domain.usecase.Ledger
import com.uzuu.shipgoal.domain.usecase.Metric
import com.uzuu.shipgoal.domain.usecase.ShipGoalSession
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class OverviewViewModel @Inject constructor(
    session: ShipGoalSession,
    private val savedState: SavedStateHandle
) : ViewModel() {
    private val wallet = savedState.getStateFlow("Overview.wallet", "")
    private val selected = savedState.getStateFlow(DAY, LocalDate.now().toEpochDay())
    private val mode = savedState.getStateFlow(MODE, ReportMode.MONTH)
    private val metric = savedState.getStateFlow(METRIC, Metric.SPENDING.name)
    private val picker = savedState.getStateFlow(PICKER, "")

    private val scoped = combine(session.ledger, session.data, wallet) { ledger, data, id ->
        val selectedId = id.takeIf { key -> data.wallets.any { it.id == key } }.orEmpty()
        Triple(ledger.forWallet(selectedId), data.wallets, selectedId)
    }

    val uiState: StateFlow<OverviewUiState> = combine(
        scoped, selected, mode, metric, picker
    ) { ledger, selected, mode, metric, picker ->
        stateFor(ledger.first, selected, mode, metric, picker).copy(wallets = ledger.second, selectedWallet = ledger.third)
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000),
        stateFor(session.ledger.value, selected.value, mode.value, metric.value, picker.value)
    )

    fun onEvent(event: OverviewUiEvent) {
        when (event) {
            is OverviewUiEvent.SelectWallet -> savedState["Overview.wallet"] = event.id
            OverviewUiEvent.ShowMetricPicker -> savedState[PICKER] = METRIC
            OverviewUiEvent.ShowPeriodPicker -> savedState[PICKER] = DAY
            OverviewUiEvent.DismissPicker -> savedState[PICKER] = ""
            is OverviewUiEvent.SetMode -> savedState[MODE] = event.mode
            is OverviewUiEvent.SelectMetric -> {
                savedState[METRIC] = event.metric.name
                savedState[PICKER] = ""
            }
            is OverviewUiEvent.SelectPeriod -> {
                val today = LocalDate.now()
                val current = if (mode.value != ReportMode.MONTH) event.period.year == today.year
                    else event.period == YearMonth.from(today)
                selectDay(if (current) today else event.period.atDay(1))
                savedState[PICKER] = ""
            }
            is OverviewUiEvent.SelectDay -> selectDay(event.date)
            OverviewUiEvent.PreviousPeriod -> {
                val start = uiState.value.start
                selectDay(if (mode.value != ReportMode.MONTH) start.minusYears(1) else start.minusMonths(1))
            }
            OverviewUiEvent.NextPeriod -> selectDay(uiState.value.endExclusive)
        }
    }

    private fun selectDay(day: LocalDate) {
        if (day.year >= 1900 && day <= LocalDate.now()) savedState[DAY] = day.toEpochDay()
    }

    private fun stateFor(
        ledger: Ledger, epochDay: Long, mode: ReportMode, metricName: String, picker: String
    ): OverviewUiState {
        val today = LocalDate.now()
        val day = LocalDate.ofEpochDay(epochDay).coerceAtMost(today)
        val annual = mode != ReportMode.MONTH
        val start = if (annual) day.withDayOfYear(1) else day.withDayOfMonth(1)
        val end = if (annual) start.plusYears(1) else start.plusMonths(1)
        val metric = Metric.valueOf(metricName)
        return OverviewUiState(
            today = today, selected = day, mode = mode, metric = metric,
            start = start, endExclusive = end, report = ledger.report(start, end, metric),
            choosingPeriod = picker == DAY, choosingMetric = picker == METRIC
        )
    }

    private companion object {
        const val DAY = "overview.day"
        const val MODE = "overview.mode"
        const val METRIC = "overview.metric"
        const val PICKER = "overview.picker"
    }
}
