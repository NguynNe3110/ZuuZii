package com.uzuu.shipgoal.presentation.app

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
        session.appearance,
        session.draft,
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
                    SaveFailure.Ledger -> feedback.show("Chưa lưu được dữ liệu.", "Thử lại", session::retrySave)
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
                session.applyAppearance()
                feedback.show("Đã áp dụng giao diện")
            }

            ShipGoalUiEvent.ClearOrders -> {
                val orders = session.data.value.orders
                session.update { it.copy(orders = emptyList()) }
                feedback.show("Đã xóa các đơn hôm nay", "Hoàn tác") {
                    session.update { it.copy(orders = it.orders + orders) }
                }
            }

            ShipGoalUiEvent.ResetSample -> {
                session.update { SampleDataProvider.defaultData() }
                feedback.show("Đã khôi phục dữ liệu mẫu")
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
            is ShipGoalUiEvent.SaveEntry -> {
                if (overlay.value !is AppOverlay.Entry) return
                overlay.value = null
                session.update { transactions(it, event.entry) }
                feedback.show("Đã lưu " + formatVnd(event.entry.amount))
            }

            is ShipGoalUiEvent.DeleteEntry -> {
                if (overlay.value !is AppOverlay.Entry) return
                overlay.value = null
                session.update { transactions.remove(it, event.entry.id) }
                feedback.show("Đã xóa giao dịch", "Hoàn tác") {
                    session.update { transactions(it, event.entry) }
                }
            }
        }
    }

    private fun openEntry(income: Boolean, initial: MoneyEntry?) {
        if (session.status.value == SessionStatus.Ready && overlay.value == null) {
            overlay.value = AppOverlay.Entry(
                income = income,
                initial = initial,
                entries = session.ledger.value.entries,
                wallets = session.data.value.wallets
            )
        }
    }
}
