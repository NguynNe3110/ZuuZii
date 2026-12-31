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

    private val transactions = UpdateTransactionUseCase()
    private var submitting = false

    init {
        viewModelScope.launch {
            session.celebrations.collect { _uiState.update { it.copy(celebration = it.celebration + 1) } }
        }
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
            is CockpitUiEvent.SelectQuickWallet -> updateData(transform = { data ->
                if (data.wallets.none { it.id == event.id && !it.archived }) data
                else data.copy(goalSettings = data.goalSettings.copy(driverWalletId = event.id))
            })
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
                else _uiState.update { it.copy(showGoalModeDialog = false) }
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
        }) { it.copy(showGoalModeDialog = false) }
    }

    private fun updateData(
        transform: (ShipGoalPersistedData) -> ShipGoalPersistedData,
        statePatch: (CockpitUiState) -> CockpitUiState = { it }
    ) {
        session.update(onSaved = { _uiState.update(statePatch) },
            onFailure = { feedback.show("Chưa lưu được. Hãy thử lại.") }, change = transform)
    }

    private fun toggleEditChips() {
        _uiState.update { it.copy(editingChips = !it.editingChips) }
    }

    private fun saveQuickChips(values: List<Long>) {
        val sanitized = List(4) { i ->
            (values.getOrNull(i) ?: DEFAULT_QUICK_CHIPS[i]).coerceIn(1000L, 999_999_999_999L)
        }
        if (sanitized == session.data.value.quickChips) {
            _uiState.update { it.copy(editingChips = false) }
            return
        }
        session.update(onSaved = {
            _uiState.update { it.copy(editingChips = false) }
            feedback.show("Đã cập nhật 4 nút cộng nhanh")
        }) { it.copy(quickChips = sanitized) }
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
        if (submitting) return false
        submitting = true
        addOrder(parsed, custom = true)
        return true
    }

    private fun addOrder(amount: Long, custom: Boolean = false) {
        if (amount !in 1..999_999_999_999L) return
        val draft = _uiState.value
        val order = DeliveryOrder(
            id = "o-${UUID.randomUUID()}", amount = amount, title = draft.draftOrderTitle.trim(),
            timeLabel = currentHHMM(), walletId = session.data.value.goalSettings.driverWalletId
        )
        val failed: (() -> Unit)? = if (!custom) null else ({
            submitting = false
            _uiState.update { it.copy(orderError = "Chưa lưu được. Hãy thử lại.") }
        })
        session.update(onSaved = {
            if (custom) submitting = false
            _uiState.update { state ->
                val sameDraft = state.draftOrderAmount == draft.draftOrderAmount &&
                        state.draftOrderTitle == draft.draftOrderTitle
                val next = if (sameDraft) state.copy(draftOrderAmount = "", draftOrderTitle = "",
                    orderError = null, showOrderTitle = false) else state
                next.copy(lastAddedOrderId = order.id)
            }
            val saved = session.data.value.entries().singleOrNull { it.id == order.id }
            if (saved != null) feedback.show("Đã cộng ${formatVnd(amount)}", "Hoàn tác") {
                session.update { transactions.removeIfCurrent(it, saved) }
            }
        }, onFailure = failed, addedOrderId = order.id) { current ->
            val named = order.copy(title = order.title.ifBlank { "Đơn #${current.orders.size + 1}" },
                walletId = current.goalSettings.driverWalletId)
            transactions(current, named.asEntry())
        }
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
                data.copy(orders = data.orders.map { if (it.id == orderId) it.copy(title = clean, revision = it.revision + 1) else it })
            },
            statePatch = { it.copy(editingOrderId = null) }
        )
    }

    private fun removeOrder(orderId: String) {
        val removed = session.data.value.orders.singleOrNull { it.id == orderId }?.asEntry() ?: return
        session.update(onSaved = {
            _uiState.update {
                it.copy(editingOrderId = it.editingOrderId?.takeUnless { id -> id == orderId },
                    lastAddedOrderId = it.lastAddedOrderId?.takeUnless { id -> id == orderId })
            }
            feedback.show("Đã gỡ ${formatVnd(removed.amount)}", "Khôi phục") {
                session.update { transactions.restoreIfAbsent(it, removed) }
            }
        }) { transactions.removeIfCurrent(it, removed) }
    }
}
