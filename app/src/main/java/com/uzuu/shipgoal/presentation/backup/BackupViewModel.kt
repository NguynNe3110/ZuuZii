package com.uzuu.shipgoal.presentation.backup

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uzuu.shipgoal.domain.usecase.BackupUseCase
import com.uzuu.shipgoal.domain.usecase.SessionStatus
import com.uzuu.shipgoal.domain.usecase.ShipGoalSession
import com.uzuu.shipgoal.presentation.app.Feedback
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val backup: BackupUseCase,
    private val session: ShipGoalSession,
    private val feedback: Feedback,
    private val documents: BackupDocuments
) : ViewModel() {
    private val state = MutableStateFlow(BackupUiState())
    val uiState = state.asStateFlow()

    fun onEvent(event: BackupUiEvent) {
        if (state.value.busy) return
        when (event) {
            BackupUiEvent.ToggleManual -> state.update { it.copy(manual = !it.manual) }
            is BackupUiEvent.EditJson -> state.update { it.copy(text = event.text, message = "") }
            is BackupUiEvent.ExportFile -> execute("Không ghi được tệp. Vui lòng chọn nơi lưu khác.") {
                val json = encode()
                withContext(Dispatchers.IO) { documents.write(event.uri, json) }
                state.update { it.copy(message = "Đã xuất bản sao lưu.") }
            }
            BackupUiEvent.CopyJson -> execute("Không sao chép được. Hãy dùng Xuất tệp JSON.") {
                val json = encode()
                if (withContext(Dispatchers.Default) { json.toByteArray().size > 350_000 }) {
                    state.update { it.copy(message = "Bản sao lớn. Hãy dùng Xuất tệp JSON.") }
                } else {
                    documents.copy(json)
                    state.update { it.copy(message = "Đã sao chép.") }
                }
            }
            is BackupUiEvent.ImportFile -> prepareRestore {
                withContext(Dispatchers.IO) { documents.read(event.uri) }
            }
            BackupUiEvent.ImportJson -> prepareRestore { state.value.text }
            BackupUiEvent.CancelRestore -> state.update { it.copy(pending = null) }
            BackupUiEvent.ConfirmRestore -> {
                val validated = state.value.pending ?: return
                if (session.status.value != SessionStatus.Ready || session.previewing.value) {
                    state.update { it.copy(pending = null, message = "Chưa thể khôi phục. Vui lòng thử lại.") }
                    return
                }
                val restored = {
                    state.value = BackupUiState(restored = true)
                    feedback.show("Đã khôi phục dữ liệu")
                }
                if (validated == session.data.value) restored()
                else if (!state.value.busy) {
                    val before = session.data.value
                    state.update { it.copy(busy = true) }
                    session.update(onSaved = restored, onFailure = {
                        state.update { it.copy(busy = false, message = "Chưa lưu được. Hãy thử lại.") }
                    }) { current ->
                        if (current != before) {
                            state.update { it.copy(busy = false, message = "Sổ đã thay đổi. Hãy xác nhận lại.") }
                            current
                        } else validated
                    }
                }
            }
            BackupUiEvent.Close -> state.value = BackupUiState()
        }
    }

    private suspend fun encode(): String {
        check(session.status.value == SessionStatus.Ready && !session.previewing.value)
        val snapshot = session.data.value
        return withContext(Dispatchers.Default) { backup.export(snapshot) }
    }

    private fun prepareRestore(read: suspend () -> String) {
        execute("Chọn bản sao ShipGoal hợp lệ, tối đa 5 MB. Dữ liệu hiện tại được giữ nguyên.") {
            val json = read()
            val decoded = withContext(Dispatchers.Default) { backup.restore(json) }
            state.update { it.copy(pending = decoded) }
        }
    }

    private fun execute(failure: String, action: suspend () -> Unit) {
        state.update { it.copy(busy = true, message = "") }
        viewModelScope.launch {
            try {
                action()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                state.update { it.copy(message = failure) }
            } finally {
                state.update { it.copy(busy = false) }
            }
        }
    }
}

/** Platform handles stay outside the screen and the domain backup format. */
class BackupDocuments @Inject constructor(@ApplicationContext private val context: Context) {
    fun write(uri: Uri, json: String) {
        requireNotNull(context.contentResolver.openOutputStream(uri, "wt"))
            .bufferedWriter().use { it.write(json) }
    }

    fun read(uri: Uri): String = requireNotNull(context.contentResolver.openInputStream(uri)).use { stream ->
        val bytes = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            require(bytes.size() + count <= 5 * 1024 * 1024)
            bytes.write(buffer, 0, count)
        }
        bytes.toString("UTF-8")
    }

    fun copy(json: String) {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText("ShipGoal", json))
    }
}
