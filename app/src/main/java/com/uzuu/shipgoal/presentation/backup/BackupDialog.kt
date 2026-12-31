package com.uzuu.shipgoal.presentation.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate

@Composable
internal fun BackupDialog(
    onDismiss: () -> Unit,
    viewModel: BackupViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val send = viewModel::onEvent
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) send(BackupUiEvent.ExportFile(uri))
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) send(BackupUiEvent.ImportFile(uri))
    }
    val close = {
        if (!state.busy) {
            send(BackupUiEvent.Close)
            onDismiss()
        }
    }
    LaunchedEffect(state.restored) {
        if (state.restored) close()
    }

    val pending = state.pending
    if (pending != null) {
        val cancel = { send(BackupUiEvent.CancelRestore) }
        AlertDialog(
            onDismissRequest = cancel,
            title = { Text("Thay thế dữ liệu hiện tại?") },
            text = {
                Text("Bản sao có ${pending.wallets.size} ví, ${pending.transfers.size} lần chuyển, ${pending.orders.size} đơn, ${pending.records.size} giao dịch khác và " +
                    "${pending.expenses.size} khoản dự kiến. Khôi phục sẽ thay thế toàn bộ sổ. Bản trước khi thay được giữ trên máy.")
            },
            confirmButton = {
                TextButton(onClick = { send(BackupUiEvent.ConfirmRestore) }) { Text("Khôi phục") }
            },
            dismissButton = { TextButton(onClick = cancel) { Text("Hủy") } }
        )
        return
    }

    AlertDialog(
        onDismissRequest = close,
        title = { Text("Sao lưu và khôi phục") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Bản sao gồm đơn, thu chi, kế hoạch và các nút cộng nhanh. Giao diện được lưu riêng.")
                GoogleDriveControls(viewModel, state.busy)
                TextButton(enabled = !state.busy, onClick = viewModel::undoRestore) {
                    Text("Xem bản trước lần khôi phục gần nhất")
                }
                if (state.message.isNotBlank()) Text(state.message)
                Button(
                    onClick = { save.launch("ShipGoal-${LocalDate.now()}.json") },
                    modifier = Modifier.fillMaxWidth(), enabled = !state.busy
                ) { Text("Xuất tệp JSON") }
                OutlinedButton(
                    onClick = { open.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    modifier = Modifier.fillMaxWidth(), enabled = !state.busy
                ) { Text("Nhập từ tệp") }
                TextButton(onClick = { send(BackupUiEvent.ToggleManual) }, enabled = !state.busy) {
                    Text("Sao chép hoặc dán JSON")
                }
                if (state.manual) {
                    TextButton(onClick = { send(BackupUiEvent.CopyJson) }, enabled = !state.busy) {
                        Text("Sao chép dữ liệu hiện tại")
                    }
                    OutlinedTextField(
                        value = state.text, onValueChange = { send(BackupUiEvent.EditJson(it)) },
                        label = { Text("Dán bản sao lưu") }, maxLines = 4, enabled = !state.busy
                    )
                    TextButton(
                        onClick = { send(BackupUiEvent.ImportJson) },
                        enabled = !state.busy && state.text.isNotBlank()
                    ) { Text("Nhập dữ liệu") }
                }
                if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = close, enabled = !state.busy) { Text("Đóng") } }
    )
}
