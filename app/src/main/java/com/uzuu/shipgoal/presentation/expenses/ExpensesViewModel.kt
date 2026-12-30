package com.uzuu.shipgoal.presentation.expenses

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uzuu.shipgoal.domain.model.*
import com.uzuu.shipgoal.domain.usecase.ShipGoalSession
import com.uzuu.shipgoal.domain.usecase.UpdatePlanUseCase
import com.uzuu.shipgoal.presentation.app.Feedback
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ExpensesViewModel @Inject constructor(
    private val session: ShipGoalSession,
    private val changes: UpdatePlanUseCase,
    private val saved: SavedStateHandle,
    private val feedback: Feedback
) : ViewModel() {
    private val staged = MutableStateFlow<ShipGoalPersistedData?>(null)
    private val state = MutableStateFlow(
        ExpensesUiState(
            period = Horizon.fromId(saved.get<String>("period") ?: Horizon.WEEK.id)
        )
    )
    val uiState = state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(session.data, session.today, staged) { data, today, draftData ->
                Triple(data, today, draftData)
            }.collect { (data, today, draftData) ->
                publish(state.value.period, data, today, draftData)
            }
        }
    }

    private fun publish(
        period: Horizon,
        data: ShipGoalPersistedData,
        today: LocalDate,
        draftData: ShipGoalPersistedData? = staged.value
    ) {
        val active = draftData?.let { data.copy(expenses = it.expenses, goalConfig = it.goalConfig) } ?: data
        val periods =
            (Horizon.defaults + active.goalConfig.workdays.keys + active.expenses.map { it.horizon } + period).distinct()
        val preview = draftData?.let { previewPlanChange(data, active, today) }
        state.update {
            it.copy(
                period = period,
                periods = periods,
                plan = active.plan(period, today),
                preview = preview,
                hasStagedChanges = draftData != null
            )
        }
    }

    private fun stage(transform: (ShipGoalPersistedData) -> ShipGoalPersistedData) {
        val base = staged.value ?: session.data.value
        val current = session.data.value
        staged.value = transform(base).takeUnless {
            it.expenses == current.expenses && it.goalConfig == current.goalConfig
        }
    }

    private fun select(period: Horizon) {
        saved["period"] = period.id
        state.update { it.copy(draft = null, picker = null) }
        publish(period, session.data.value, session.today.value, staged.value)
    }

    private fun edit(change: (ExpenseDraft) -> ExpenseDraft) {
        state.update { it.copy(draft = it.draft?.let(change)) }
    }

    fun onEvent(event: ExpensesUiEvent) {
        val period = state.value.period
        val today = session.today.value
        when (event) {
            is ExpensesUiEvent.Filter -> select(event.filter)
            is ExpensesUiEvent.Pick -> state.update { it.copy(picker = event.kind) }
            is ExpensesUiEvent.ChooseDay -> {
                when (state.value.picker) {
                    PlanPicker.DEADLINE -> if (event.day >= today) {
                        select(if (event.day == today) Horizon.TODAY else Horizon.custom(event.day))
                    }

                    PlanPicker.WORKDAY -> stage { changes.workday(it, period, event.day, true, today) }
                    null -> Unit
                }
                state.update { it.copy(picker = null) }
            }

            is ExpensesUiEvent.RemoveDay -> stage { changes.workday(it, period, event.day, false, today) }
            is ExpensesUiEvent.Toggle -> stage { changes.toggle(it, event.id) }
            is ExpensesUiEvent.Edit -> {
                val item = event.item
                val draft = if (item == null) ExpenseDraft() else
                    ExpenseDraft(item.id, item.title, item.amount.toString(), item.category)
                state.update { it.copy(draft = draft) }
            }

            is ExpensesUiEvent.Title -> edit {
                it.copy(
                    title = event.value.take(90),
                    error = null,
                    confirmDelete = false
                )
            }

            is ExpensesUiEvent.Amount -> edit {
                it.copy(amount = event.value.filter(Char::isDigit).take(13), error = null, confirmDelete = false)
            }

            is ExpensesUiEvent.Category -> edit { it.copy(category = event.value, confirmDelete = false) }
            ExpensesUiEvent.Dismiss -> state.update { it.copy(picker = null, draft = null) }
            ExpensesUiEvent.Submit -> save(period, state.value.draft ?: return)
            ExpensesUiEvent.Remove -> {
                val draft = state.value.draft ?: return
                val id = draft.id ?: return
                if (!draft.confirmDelete) edit { it.copy(confirmDelete = true) } else {
                    stage { changes.remove(it, id) }
                    state.update { it.copy(draft = null) }
                }
            }

            ExpensesUiEvent.DiscardPlan -> {
                staged.value = null
                feedback.show("Đã hủy thay đổi kế hoạch")
            }

            ExpensesUiEvent.ApplyPlan -> {
                val pending = staged.value ?: return
                session.update(onSaved = {
                    staged.compareAndSet(pending, null)
                    feedback.show("Đã áp dụng thay đổi kế hoạch")
                }, onFailure = { feedback.show("Chưa lưu được. Hãy áp dụng lại kế hoạch.") }) { current ->
                    if (staged.value !== pending) return@update current
                    val metrics = computeMetrics(
                        pending.expenses,
                        current.orders,
                        pending.goalConfig,
                        today,
                        current.records,
                        current.goalSettings
                    )
                    val syncedDays = syncGoalDay(
                        current.goalDays,
                        today,
                        current.goalSettings,
                        metrics.dailyTarget,
                        replaceToday = true
                    )
                    current.copy(
                        expenses = pending.expenses,
                        goalConfig = pending.goalConfig,
                        goalDays = syncedDays
                    )
                }
            }
        }
    }

    private fun save(period: Horizon, draft: ExpenseDraft) {
        val amount = draft.amount.toLongOrNull()
        val error = when {
            draft.title.isBlank() -> "Nhập tên khoản cần chi."
            amount == null || amount !in 1..999_999_999_999L -> "Nhập số tiền nguyên từ 1 đến 999.999.999.999đ."
            else -> null
        }
        if (error != null) return edit { it.copy(error = error) }
        val activeData = staged.value ?: session.data.value
        val old = activeData.expenses.find { it.id == draft.id }
        val item = ExpenseItem(
            draft.id ?: UUID.randomUUID().toString(), draft.title.trim(),
            requireNotNull(amount), period, draft.category, old?.active ?: true
        )
        stage { changes.save(it, item) }
        state.update { it.copy(draft = null) }
    }
}
