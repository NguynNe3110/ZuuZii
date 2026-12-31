package com.uzuu.shipgoal.presentation.backup

import com.uzuu.shipgoal.data.local.datasource.ShipGoalLocalDataSource
import com.uzuu.shipgoal.data.mapper.LocalLedger
import com.uzuu.shipgoal.data.remote.DriveSnapshot
import com.uzuu.shipgoal.domain.model.ShipGoalPersistedData
import com.uzuu.shipgoal.domain.usecase.forDay
import java.time.LocalDate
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
    private val drive: com.uzuu.shipgoal.data.remote.DriveBackup,
    private val local: ShipGoalLocalDataSource,
    private val documents: BackupDocuments
) : ViewModel() {
    private val state = MutableStateFlow(BackupUiState())
    val uiState = state.asStateFlow()

    val account = session.account
    private var expected: ShipGoalPersistedData? = null
    private var driveToken: String? = null

    fun notice(message: String) = state.update { it.copy(message = message) }

    fun chooseAccount(email: String, profile: String) {
        if (account.value != null || state.value.busy) return
        execute("Không thể mở tài khoản trên máy.") {
            val existing = local.exists(profile)
            state.update { it.copy(accountChoice = AccountChoice(email, profile, existing)) }
        }
    }

    fun dismissChoice() = state.update { it.copy(accountChoice = null) }

    fun switchAccount(choice: AccountChoice?, moveGuest: Boolean = false) {
        if (state.value.busy || choice != state.value.accountChoice) return
        val before = session.data.value
        clearPage()
        execute("Không chuyển được sổ. Sổ hiện tại vẫn giữ nguyên.") {
            session.replaceLedger(before, choice?.email) {
                withContext(Dispatchers.IO) { local.openProfile(choice?.profile, moveGuest) }
            }
            expected = null
            state.value = BackupUiState(busy = true, message = if (choice == null)
                "Đã trở về sổ khách. Đăng nhập lại để mở sổ Google."
                else "Đã mở sổ riêng trên máy. Chọn Khôi phục từ Drive nếu cần.")
            java.util.logging.Logger.getLogger("Backup").fine("Local ledger profile switched")
        }
    }

    fun clearPage() {
        driveToken = null
        state.update { it.copy(page = null) }
    }

    fun sync(token: String, upload: Boolean, email: String) {
        if (state.value.busy || account.value != email) return
        if (session.status.value != SessionStatus.Ready || session.previewing.value) {
            notice("Hãy thoát xem thử và chờ sổ tải xong.")
            return
        }
        if (upload) {
            execute("Chưa xác nhận được bản sao. Kiểm tra Drive và giới hạn 5 MiB.") {
                val json = encode()
                withContext(Dispatchers.Default) { backup.restore(json) }
                check(account.value == email)
                drive.upload(token, json)
                notice("Đã tạo bản sao mới trên Google Drive.")
            }
        } else {
            driveToken = token
            listPage(null)
        }
    }

    fun listPage(cursor: String?) {
        val token = driveToken ?: return
        if (state.value.busy) return
        execute("Không đọc được danh sách. Hãy cấp lại quyền Drive.") {
            val page = drive.list(token, cursor)
            if (page.files.isEmpty() && page.next == null) {
                clearPage()
                notice("Chưa có bản sao trên Drive.")
            } else state.update { it.copy(page = page) }
        }
    }

    fun download(snapshot: DriveSnapshot) {
        val token = driveToken ?: return
        if (state.value.busy || state.value.page?.files?.contains(snapshot) != true) return
        clearPage()
        prepareRestore { drive.download(token, snapshot) }
    }

    fun undoRestore() {
        if (state.value.busy) return
        execute("Không đọc được bản dự phòng trên máy.") {
            val raw = local.previous()
            if (raw == null) notice("Sổ này chưa có bản dự phòng.")
            else {
                val saved = withContext(Dispatchers.Default) { LocalLedger.decode(raw).forDay(LocalDate.now()) }
                expected = session.data.value
                state.update { it.copy(pending = saved) }
            }
        }
    }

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
            BackupUiEvent.CancelRestore -> {
                expected = null
                state.update { it.copy(pending = null) }
            }
            BackupUiEvent.ConfirmRestore -> {
                val validated = state.value.pending ?: return
                val before = expected ?: return
                val replacement = validated
                state.update { it.copy(pending = null) }
                expected = null
                execute("Chưa thể thay sổ. Kiểm tra dữ liệu hiện tại rồi thử lại.") {
                    if (replacement != before) {
                        session.replaceLedger(before, account.value) {
                            withContext(Dispatchers.IO) {
                                local.replace(LocalLedger.encode(before), LocalLedger.encode(replacement))
                            }
                            replacement
                        }
                    }
                    state.value = BackupUiState(restored = true)
                    feedback.show("Đã khôi phục dữ liệu")
                }
            }
            BackupUiEvent.Close -> {
                expected = null
                clearPage()
                state.value = BackupUiState()
            }
        }
    }

    private suspend fun encode(): String {
        check(session.status.value == SessionStatus.Ready && !session.previewing.value)
        val snapshot = session.data.value
        return withContext(Dispatchers.Default) { backup.export(snapshot) }
    }

    private fun prepareRestore(read: suspend () -> String) {
        execute("Chọn bản sao ShipGoal hợp lệ, tối đa 5 MB. Dữ liệu hiện tại được giữ nguyên.") {
            val before = session.data.value
            val json = read()
            val decoded = withContext(Dispatchers.Default) { backup.restore(json) }
            expected = before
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
            } catch (error: Exception) {
                clearPage()
                java.util.logging.Logger.getLogger("Backup").warning("Backup operation failed: ${error.javaClass.simpleName}")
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
