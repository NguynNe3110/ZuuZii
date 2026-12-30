package com.uzuu.shipgoal.presentation.entry

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.uzuu.shipgoal.presentation.components.moneyLabel
import com.uzuu.shipgoal.domain.model.formatVnd
import com.uzuu.shipgoal.presentation.theme.ShipColors
import java.time.LocalDate
import java.time.LocalTime

@Composable
internal fun EntryDialogs(state: EntryUiState, onEvent: (EntryUiEvent) -> Unit) {
    val c = ShipColors
    val initial = state.original
    val day = state.day
    val time = state.time
    val dismissDialog = { onEvent(EntryUiEvent.ShowDialog(null)) }
    if (state.dialog == EntryDialog.DATE || state.dialog == EntryDialog.TIME) {
        val context = LocalContext.current
        DisposableEffect(state.dialog) {
            val dialog = if (state.dialog == EntryDialog.DATE) {
                DatePickerDialog(context, { _, y, m, d ->
                    onEvent(EntryUiEvent.SetDay(LocalDate.of(y, m + 1, d)))
                }, day.year, day.monthValue - 1, day.dayOfMonth).apply {
                    datePicker.maxDate = System.currentTimeMillis()
                }
            } else {
                val t = runCatching { LocalTime.parse(time) }.getOrElse { LocalTime.now() }
                TimePickerDialog(context, { _, hour, minute ->
                    onEvent(EntryUiEvent.SetTime(LocalTime.of(hour, minute)))
                }, t.hour, t.minute, true)
            }
            dialog.setOnCancelListener { dismissDialog() }
            dialog.show()
            onDispose { dialog.dismiss() }
        }
    }
    if (state.dialog == EntryDialog.CREATE_CATEGORY) {
        val name = state.categoryName
        AlertDialog(
            onDismissRequest = dismissDialog, title = { Text("Tạo danh mục") },
            text = { OutlinedTextField(name, { onEvent(EntryUiEvent.EditCategoryName(it)) }, label = { Text("Tên danh mục") }, singleLine = true) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    onEvent(EntryUiEvent.SelectCategory(name))
                }) { Text("Chọn") }
            },
            dismissButton = { TextButton(onClick = dismissDialog) { Text("Hủy") } }
        )
    }
    if (state.dialog == EntryDialog.DELETE && initial != null) AlertDialog(
        onDismissRequest = dismissDialog, title = { Text("Xóa giao dịch?") },
        text = { Text(state.error ?: "${initial.category} · ${formatVnd(initial.amount)} · ${initial.date.moneyLabel()}") },
        confirmButton = { TextButton(onClick = { onEvent(EntryUiEvent.Delete) }) { Text("Xóa", color = c.Danger) } },
        dismissButton = { TextButton(onClick = dismissDialog) { Text("Hủy") } }
    )
    if (state.dialog == EntryDialog.DISCARD) AlertDialog(
        onDismissRequest = dismissDialog,
        title = { Text("Bỏ thay đổi?") },
        text = { Text("Nội dung vừa nhập chưa được lưu vào sổ thu chi.") },
        confirmButton = {
            TextButton(onClick = { onEvent(EntryUiEvent.Cancel) }) { Text("Bỏ thay đổi", color = c.Danger) }
        },
        dismissButton = { TextButton(onClick = dismissDialog) { Text("Nhập tiếp") } }
    )
}
