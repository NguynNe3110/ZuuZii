package com.uzuu.shipgoal.presentation.expenses

import android.app.DatePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uzuu.shipgoal.domain.model.*
import com.uzuu.shipgoal.presentation.cockpit.CompactInput
import com.uzuu.shipgoal.presentation.components.*
import com.uzuu.shipgoal.presentation.theme.ShipColors
import com.uzuu.shipgoal.presentation.theme.compact
import java.time.LocalDate
import java.time.ZoneId

@Composable
internal fun PlanDatePicker(plan: SpendingPlan, kind: PlanPicker, event: (ExpensesUiEvent) -> Unit) {
    val context = LocalContext.current
    val callback by rememberUpdatedState(event)
    DisposableEffect(kind, plan.horizon, context) {
        val day = if (kind == PlanPicker.DEADLINE) plan.horizon.date?.coerceAtLeast(plan.today) ?: plan.today
            else plan.today
        val zone = ZoneId.systemDefault()
        val dialog = DatePickerDialog(context, { _, y, m, d ->
            callback(ExpensesUiEvent.ChooseDay(LocalDate.of(y, m + 1, d)))
        }, day.year, day.monthValue - 1, day.dayOfMonth)
        dialog.datePicker.minDate = plan.today.atStartOfDay(zone).toInstant().toEpochMilli()
        if (kind == PlanPicker.WORKDAY) dialog.datePicker.maxDate = plan.end.atStartOfDay(zone).toInstant().toEpochMilli()
        dialog.setOnCancelListener { callback(ExpensesUiEvent.Dismiss) }
        dialog.show()
        onDispose { dialog.dismiss() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlanEditor(period: Horizon, draft: ExpenseDraft, event: (ExpensesUiEvent) -> Unit) {
    val c = ShipColors
    val close = { event(ExpensesUiEvent.Dismiss) }
    val titleFocus = remember { FocusRequester() }
    val amountFocus = remember { FocusRequester() }
    val save = { event(ExpensesUiEvent.Submit) }
    var categories by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = close, containerColor = c.Surface, contentColor = c.Text,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), dragHandle = null,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle((if (draft.id == null) "Thêm khoản" else "Sửa khoản") + " · " + period.label,
                    modifier = Modifier.weight(1f))
                FrameButton("Hủy", weight = FontWeight.Normal, onClick = close)
            }
            Label("Tên khoản cần chi")
            CompactInput(draft.title, { event(ExpensesUiEvent.Title(it)) }, "Ví dụ: Tiền thuê nhà",
                Modifier.fillMaxWidth().focusRequester(titleFocus), done = { amountFocus.requestFocus() })
            Label("Số tiền (đ)")
            CompactInput(draft.amount, { event(ExpensesUiEvent.Amount(it)) }, "0",
                Modifier.fillMaxWidth().focusRequester(amountFocus), numeric = true, done = save)
            Label("Danh mục")
            Box {
                Row(Modifier.fillMaxWidth().heightIn(min = 42.dp).background(c.SurfaceElevated, c.compact)
                    .border(1.dp, c.Border, c.compact).clip(c.compact).press { categories = true }
                    .padding(horizontal = 11.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Label(draft.category.label)
                    Label("⌄")
                }
                DropdownMenu(categories, { categories = false }) {
                    ExpenseCategory.entries.forEach { value ->
                        DropdownMenuItem(text = { Label(value.label) }, leadingIcon = { MoneyBadge(value.label, size = 30.dp) },
                            onClick = { event(ExpensesUiEvent.Category(value)); categories = false })
                    }
                }
            }
            draft.error?.let {
                Label(it, 12, color = c.Danger, lines = 3)
                LaunchedEffect(it) { (if (draft.title.isBlank()) titleFocus else amountFocus).requestFocus() }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                if (draft.id != null) TextButton(onClick = { event(ExpensesUiEvent.Remove) }) {
                    Label(if (draft.confirmDelete) "Xác nhận xóa" else "Xóa khoản", 13, FontWeight.SemiBold, c.Danger)
                }
                FrameButton("Lưu kế hoạch", primary = true, padding = 18.dp, onClick = save)
            }
        }
    }
}
