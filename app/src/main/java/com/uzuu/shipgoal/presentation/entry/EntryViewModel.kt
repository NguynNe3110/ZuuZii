package com.uzuu.shipgoal.presentation.entry

import androidx.lifecycle.ViewModel
import com.uzuu.shipgoal.domain.model.GoalRole
import com.uzuu.shipgoal.domain.model.MoneyEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val MAX_MONEY = 999_999_999_999L

@HiltViewModel
class EntryViewModel @Inject constructor() : ViewModel() {
    private val _uiState = MutableStateFlow(EntryUiState())
    val uiState: StateFlow<EntryUiState> = _uiState.asStateFlow()

    // A terminal event returns a command to the host. Never retain callbacks to the Activity.
    fun onEvent(event: EntryUiEvent): EntryResult? {
        val state = _uiState.value
        _uiState.value = when (event) {
            is EntryUiEvent.Open -> {
                if (event.session == state.session) return null
                EntryUiState(
                    session = event.session, original = event.initial,
                    incoming = event.initial?.income ?: event.income,
                    walletId = event.initial?.walletId ?: event.defaultWallet ?: if (event.income) "bank" else "cash"
                )
            }

            is EntryUiEvent.SelectType -> if (event.incoming == state.incoming) state else
                state.copy(
                    incoming = event.incoming,
                    category = "",
                    goalRole = if (event.incoming) state.goalRole else GoalRole.NONE,
                    countsAsOrder = if (event.incoming) state.countsAsOrder else false,
                    error = null
                )

            is EntryUiEvent.SelectCategory -> {
                val name = event.name.trim()
                if (name.isBlank()) return null
                state.copy(category = name, categoryName = "", dialog = null, error = null)
            }

            is EntryUiEvent.EditCategoryName -> state.copy(categoryName = event.name.take(32))
            is EntryUiEvent.EditNote -> state.copy(note = event.text.take(100))
            is EntryUiEvent.TypeDigits -> {
                if (event.digits.any { it !in '0'..'9' }) return null
                val digits = (state.digits + event.digits).trimStart('0')
                if (digits.length <= 12) state.copy(digits = digits, error = null)
                else state.copy(error = "Số tiền tối đa 12 chữ số.")
            }

            EntryUiEvent.Backspace -> if (state.digits.isNotEmpty()) {
                state.copy(digits = state.digits.dropLast(1), error = null)
            } else {
                state.copy(
                    digits = state.previous?.toString().orEmpty(), previous = null,
                    add = true, error = null
                )
            }

            is EntryUiEvent.Calculate -> if (state.result in 0L..MAX_MONEY) {
                state.copy(previous = state.result, digits = "", add = event.add, error = null)
            } else state.copy(error = "Hãy kiểm tra lại phép tính.")

            is EntryUiEvent.SetDay -> state.copy(day = event.day, dialog = EntryDialog.TIME)
            is EntryUiEvent.SetTime -> state.copy(
                time = event.time.format(DateTimeFormatter.ofPattern("HH:mm")), dialog = null
            )

            is EntryUiEvent.SelectWallet -> state.copy(walletId = event.walletId)
            is EntryUiEvent.ToggleGoalDelivery -> {
                val role = if (event.enabled) GoalRole.DELIVERY else GoalRole.NONE
                if (!state.incoming) return null
                state.copy(
                    goalRole = role,
                    countsAsOrder = event.enabled && state.countsAsOrder
                )
            }

            is EntryUiEvent.ToggleCountsAsOrder -> state.copy(
                countsAsOrder = event.enabled && state.goalRole == GoalRole.DELIVERY
            )

            is EntryUiEvent.ShowDialog -> state.copy(dialog = event.dialog, categoryName = "")
            EntryUiEvent.RequestClose -> when {
                state.dialog != null -> state.copy(dialog = null, categoryName = "")
                state.hasChanges -> state.copy(dialog = EntryDialog.DISCARD)
                else -> return EntryResult.Cancel
            }

            EntryUiEvent.Cancel -> return EntryResult.Cancel
            EntryUiEvent.Delete -> return state.original?.let { EntryResult.Delete(it) }
            EntryUiEvent.Save -> when {
                state.category.isBlank() -> state.copy(error = "Chọn danh mục để lưu.")
                state.result !in 1L..MAX_MONEY -> state.copy(error = "Nhập số tiền từ 1đ đến 999.999.999.999đ.")
                state.day.isAfter(LocalDate.now()) -> state.copy(error = "Chọn hôm nay hoặc một ngày trước đó.")
                else -> return EntryResult.Save(
                    MoneyEntry(
                        id = state.original?.id ?: state.session.ifBlank { UUID.randomUUID().toString() },
                        date = state.day, time = state.time, amount = state.result,
                        income = state.incoming, category = state.category, note = state.note.trim(),
                        order = state.incoming && state.goalRole == GoalRole.DELIVERY && state.countsAsOrder,
                        walletId = state.walletId,
                        goalRole = if (state.incoming) state.goalRole else GoalRole.NONE,
                        countsAsOrder = state.incoming && state.goalRole == GoalRole.DELIVERY && state.countsAsOrder
                    )
                )
            }
        }
        return null
    }
}
