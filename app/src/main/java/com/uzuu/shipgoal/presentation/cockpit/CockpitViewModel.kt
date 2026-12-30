package com.uzuu.shipgoal.presentation.cockpit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uzuu.shipgoal.domain.model.*
import com.uzuu.shipgoal.domain.usecase.*
import com.uzuu.shipgoal.presentation.app.Feedback
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class CockpitViewModel @Inject constructor(
    private val session: ShipGoalSession,
    private val calculateGoal: CalculateGoalUseCase,
    private val feedback: Feedback
) : ViewModel() {
    private val _uiState = MutableStateFlow(CockpitUiState(data = session.data.value))
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            session.status.collect { status ->
                _uiState.update {
                    it.copy(
                        isLoading = status == SessionStatus.Loading,
                        errorMessage = if (status == SessionStatus.ReadFailed) "Không đọc được dữ liệu. Hãy thử lại." else null
                    )
                }
            }
        }
        viewModelScope.launch {
            combine(session.data, session.today) { data, _ -> data }.collect { data ->
                _uiState.update { it.copy(data = data, metrics = calculateGoal(data)) }
            }
        }
    }

    fun onEvent(event: CockpitUiEvent): Boolean {
        when (event) {
            CockpitUiEvent.Retry -> session.reload()
            CockpitUiEvent.ToggleChips -> toggleEditChips()
            CockpitUiEvent.ToggleTitle -> toggleOrderTitleInput()
            CockpitUiEvent.Submit -> return submitCustomOrder()
            is CockpitUiEvent.Amount -> setDraftOrderAmount(event.value)
            is CockpitUiEvent.Title -> setDraftOrderTitle(event.value)
            is CockpitUiEvent.Add -> addOrder(event.amount)
            is CockpitUiEvent.SaveChips -> saveQuickChips(event.amounts)
            is CockpitUiEvent.Edit -> toggleEditOrderTitle(event.id)
            is CockpitUiEvent.Rename -> renameOrder(event.id, event.title)
            is CockpitUiEvent.Remove -> removeOrder(event.id)
            CockpitUiEvent.ToggleGoalHistory -> _uiState.update { it.copy(showGoalHistory = !it.showGoalHistory) }
            CockpitUiEvent.ToggleGoalModeDialog -> _uiState.update {
                it.copy(
                    showGoalModeDialog = !it.showGoalModeDialog,
                    draftMode = it.data.goalSettings.mode,
                    draftFixedAmount = it.data.goalSettings.fixedAmount.toString()
                )
            }

            is CockpitUiEvent.SetGoalMode -> _uiState.update { it.copy(draftMode = event.mode) }
            CockpitUiEvent.ApplyGoal -> {
                val state = uiState.value
                if (!state.showGoalModeDialog) return false
                val settings = state.proposedSettings ?: return false
                if (settings != state.data.goalSettings) updateGoalSettings(settings.mode, settings.fixedAmount)
                _uiState.update { it.copy(showGoalModeDialog = false) }
            }

            is CockpitUiEvent.SetFixedAmount -> {
                val digits = event.digits.filter { it.isDigit() }.take(12)
                _uiState.update { it.copy(draftFixedAmount = digits) }

            }
        }
        return true
    }

    private fun updateGoalSettings(
        mode: GoalMode = session.data.value.goalSettings.mode,
        fixedAmount: Long = session.data.value.goalSettings.fixedAmount
    ) {
        val today = java.time.LocalDate.now()
        updateData(transform = { data ->
            val nextSettings = data.goalSettings.copy(mode = mode, fixedAmount = fixedAmount)
            val metrics = computeMetrics(data.expenses, data.orders, data.goalConfig, today, data.records, nextSettings)
            val nextDays = syncGoalDay(data.goalDays, today, nextSettings, metrics.dailyTarget, replaceToday = true)
            data.copy(goalSettings = nextSettings, goalDays = nextDays)
        })
    }

    private fun updateData(
        transform: (ShipGoalPersistedData) -> ShipGoalPersistedData,
        statePatch: (CockpitUiState) -> CockpitUiState = { it }
    ) {
        session.update(transform)
        _uiState.update(statePatch)
    }

    private fun toggleEditChips() {
        _uiState.update { it.copy(editingChips = !it.editingChips) }
    }

    private fun saveQuickChips(values: List<Long>) {
        val sanitized = List(4) { i ->
            (values.getOrNull(i) ?: DEFAULT_QUICK_CHIPS[i]).coerceIn(1000L, 999_999_999_999L)
        }
        updateData(transform = { it.copy(quickChips = sanitized) }) { state ->
            state.copy(editingChips = false)
        }
        feedback.show("Đã cập nhật 4 nút cộng nhanh")
    }

    private fun toggleOrderTitleInput() {
        _uiState.update { it.copy(showOrderTitle = !it.showOrderTitle) }
    }

    private fun setDraftOrderTitle(title: String) {
        _uiState.update { it.copy(draftOrderTitle = title) }
    }

    private fun setDraftOrderAmount(amount: String) {
        val digitsOnly = amount.filter { it.isDigit() }
        _uiState.update { it.copy(draftOrderAmount = digitsOnly, orderError = null) }
    }

    private fun submitCustomOrder(): Boolean {
        val state = _uiState.value
        val parsed = state.draftOrderAmount.toLongOrNull() ?: 0L
        if (parsed !in 1..999_999_999_999L) {
            _uiState.update { it.copy(orderError = "Nhập từ 1 đến 999.999.999.999 đồng.") }
            return false
        }
        addOrder(parsed, state.draftOrderTitle)
        return true
    }

    private fun addOrder(amount: Long, customTitle: String = _uiState.value.draftOrderTitle) {
        if (amount !in 1..999_999_999_999L) return
        val cleanAmount = amount
        val currentOrders = session.data.value.orders
        val nextNum = currentOrders.size + 1
        val title = customTitle.trim().ifEmpty { "Đơn #$nextNum" }
        val newOrder = DeliveryOrder(
            id = "o-${UUID.randomUUID().toString().take(8)}",
            amount = cleanAmount,
            title = title,
            timeLabel = currentHHMM(),
            walletId = session.data.value.goalSettings.driverWalletId
        )
        updateData(
            transform = { it.copy(orders = listOf(newOrder) + it.orders) },
            statePatch = {
                it.copy(
                    draftOrderAmount = "",
                    draftOrderTitle = "",
                    orderError = null,
                    showOrderTitle = false,
                    lastAddedOrderId = newOrder.id
                )
            }
        )
        feedback.show(
            message = "Đã cộng ${formatVnd(newOrder.amount)}",
            actionLabel = "Hoàn tác",
            onAction = { removeOrder(newOrder.id, silent = true) }
        )
    }

    private fun toggleEditOrderTitle(orderId: String) {
        _uiState.update {
            it.copy(editingOrderId = if (it.editingOrderId == orderId) null else orderId)
        }
    }

    private fun renameOrder(orderId: String, newTitle: String) {
        val clean = newTitle.trim().ifEmpty { "Đơn" }
        updateData(
            transform = { data ->
                data.copy(orders = data.orders.map { if (it.id == orderId) it.copy(title = clean) else it })
            },
            statePatch = { it.copy(editingOrderId = null) }
        )
    }

    private fun removeOrder(orderId: String, silent: Boolean = false) {
        val currentOrders = session.data.value.orders
        val idx = currentOrders.indexOfFirst { it.id == orderId }
        if (idx < 0) return
        val removed = currentOrders[idx]

        updateData(
            transform = { data ->
                data.copy(orders = data.orders.filterNot { it.id == orderId })
            },
            statePatch = {
                it.copy(
                    editingOrderId = if (it.editingOrderId == orderId) null else it.editingOrderId,
                    lastAddedOrderId = if (it.lastAddedOrderId == orderId) null else it.lastAddedOrderId
                )
            }
        )

        if (!silent) {
            feedback.show(
                message = "Đã gỡ ${formatVnd(removed.amount)}",
                actionLabel = "Khôi phục",
                onAction = {
                    updateData(transform = { data ->
                        val mutable = data.orders.toMutableList()
                        mutable.add(idx.coerceIn(0, mutable.size), removed)
                        data.copy(orders = mutable)
                    })
                }
            )
        }
    }
}
