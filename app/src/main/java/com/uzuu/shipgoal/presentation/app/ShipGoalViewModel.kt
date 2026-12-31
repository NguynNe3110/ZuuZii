package com.uzuu.shipgoal.presentation.app

import com.uzuu.shipgoal.presentation.theme.withAccess
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uzuu.shipgoal.domain.model.*
import com.uzuu.shipgoal.domain.usecase.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ShipGoalViewModel @Inject constructor(
    private val session: ShipGoalSession,
    private val calculateGoal: CalculateGoalUseCase,
    private val transactions: UpdateTransactionUseCase,
    private val feedback: Feedback
) : ViewModel() {
    private val day = MutableStateFlow(currentDayLabel())
    private val overlay = MutableStateFlow<AppOverlay?>(null)
    private val content = combine(session.data, session.status, day, overlay) { data, status, label, dialog ->
        ShipGoalUiState(
            overlay = dialog, data = data, metrics = calculateGoal(data), dayLabel = label,
            isLoading = status != SessionStatus.Ready
        )
    }

    val uiState = combine(
        content,
        combine(session.appearance, session.premium.active) { look, premium -> look.withAccess(premium) },
        combine(session.draft, session.premium.active) { look, premium -> look?.withAccess(premium) },
        session.previewing,
        feedback.toast
    ) { state, look, draft, previewing, toast ->
        state.copy(appearance = look, draft = draft, previewing = previewing, toast = toast)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, ShipGoalUiState())

    init {
        viewModelScope.launch {
            session.failures.collect { failure ->
                when (failure) {
                    SaveFailure.Appearance -> feedback.show("Không lưu được giao diện. Vui lòng thử lại.")
                    is SaveFailure.Ledger -> feedback.show("Chưa lưu được dữ liệu.", "Thử lại", failure.retry)
                }
            }
        }
    }

    fun onEvent(event: ShipGoalUiEvent) {
        when (event) {
            ShipGoalUiEvent.Resume -> {
                day.value = currentDayLabel()
                session.refreshDay()
            }

            ShipGoalUiEvent.StartPreview -> {
                feedback.dismiss(); session.startPreview()
            }

            ShipGoalUiEvent.EndPreview -> {
                feedback.dismiss(); session.endPreview()
            }

            ShipGoalUiEvent.Discard -> {
                feedback.dismiss(); session.discard()
            }

            ShipGoalUiEvent.Apply -> {
                session.applyAppearance { feedback.show("Đã áp dụng giao diện") }
            }

            ShipGoalUiEvent.ClearOrders -> {
                val orders = session.data.value.orders
                session.update(onSaved = {
                    feedback.show("Đã xóa các đơn hôm nay", "Hoàn tác") {
                        session.update { current ->
                            orders.fold(current) { data, order -> transactions.restoreIfAbsent(data, order.asEntry()) }
                        }
                    }
                }) { current ->
                    if (!current.orders.containsAll(orders)) return@update current
                    orders.fold(current) { data, order -> transactions.removeIfCurrent(data, order.asEntry()) }
                }
            }

            ShipGoalUiEvent.ResetSample -> {
                val before = session.data.value
                session.update(onSaved = { feedback.show("Đã khôi phục dữ liệu mẫu") }) {
                    if (it == before) SampleDataProvider.defaultData() else it
                }
            }

            ShipGoalUiEvent.PreviewToast -> feedback.show("Thông báo mẫu")
            ShipGoalUiEvent.Undo -> feedback.action()
            ShipGoalUiEvent.OpenPreviewPalette -> {
                if (session.previewing.value && overlay.value == null) overlay.value = AppOverlay.PreviewPalette
            }

            ShipGoalUiEvent.OpenBackup -> {
                if (session.status.value == SessionStatus.Ready && !session.previewing.value) {
                    overlay.value = AppOverlay.Backup
                }
            }

            ShipGoalUiEvent.DismissOverlay -> overlay.value = null
            is ShipGoalUiEvent.NewEntry -> openEntry(event.income, null)
            is ShipGoalUiEvent.EditEntry -> openEntry(event.entry.income, event.entry)
            is ShipGoalUiEvent.SaveEntry -> submitEntry(event.entry, deleting = false)
            is ShipGoalUiEvent.DeleteEntry -> submitEntry(event.entry, deleting = true)
        }
    }

    private fun submitEntry(row: MoneyEntry, deleting: Boolean) {
        val form = overlay.value as? AppOverlay.Entry ?: return
        if (form.saving) return
        val pending = form.copy(saving = true, saveError = null)
        overlay.value = pending
        fun failed(message: String) {
            overlay.compareAndSet(pending, form.copy(saving = false, saveError = message))
        }
        session.update(onSaved = {
            overlay.compareAndSet(pending, null)
            if (deleting) feedback.show("Đã xóa giao dịch", "Hoàn tác") {
                session.update { transactions.restoreIfAbsent(it, row) }
            } else feedback.show("Đã lưu " + formatVnd(row.amount))
        }, onFailure = { failed("Chưa lưu được. Hãy thử lại.") },
            addedOrderId = row.id.takeIf { !deleting && form.initial == null && row.countsAsOrder }
        ) { data ->
            if (data.entries().singleOrNull { it.id == row.id } != form.initial) {
                failed("Giao dịch đã thay đổi. Hãy mở lại để kiểm tra.")
                return@update data
            }
            val next = if (deleting) transactions.removeIfCurrent(data, row) else transactions(data, row)
            if (next == data) overlay.compareAndSet(pending, null)
            next
        }
    }

    private fun openEntry(income: Boolean, initial: MoneyEntry?) {
        if (session.status.value == SessionStatus.Ready && overlay.value == null) {
            overlay.value = AppOverlay.Entry(
                income = income,
                initial = initial,
                entries = session.ledger.value.entries,
                wallets = session.data.value.wallets,
                defaultWallet = session.data.value.entryWallet(income)
            )
        }
    }
}
