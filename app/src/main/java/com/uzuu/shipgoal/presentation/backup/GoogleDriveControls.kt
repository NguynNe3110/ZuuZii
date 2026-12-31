package com.uzuu.shipgoal.presentation.backup

import android.accounts.Account
import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.uzuu.shipgoal.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.logging.Logger

@Composable
internal fun GoogleDriveControls(vm: BackupViewModel, busy: Boolean) {
    val activity = LocalActivity.current ?: return
    val scope = rememberCoroutineScope()
    val credentials = remember(activity) { CredentialManager.create(activity) }
    val client = remember(activity) { Identity.getAuthorizationClient(activity) }
    val account by vm.account.collectAsStateWithLifecycle()
    val ui by vm.uiState.collectAsStateWithLifecycle()
    var requesting by remember { mutableStateOf(false) }
    var upload by remember { mutableStateOf<Boolean?>(null) }
    var requestedAccount by remember { mutableStateOf<String?>(null) }
    var confirm by remember(account) { mutableStateOf(false) }
    val enabled = !busy && !requesting && upload == null

    fun attempt(action: suspend () -> Unit) {
        requesting = true
        vm.notice("")
        scope.launch {
            try {
                action()
            } catch (cancel: CancellationException) {
                upload = null
                throw cancel
            } catch (_: androidx.credentials.exceptions.NoCredentialException) {
                vm.notice("Không tìm thấy tài khoản Google. Hãy thêm tài khoản trong Cài đặt rồi thử lại.")
            } catch (_: GetCredentialCancellationException) {
                vm.notice("Đã hủy đăng nhập.")
            } catch (error: Exception) {
                upload = null
                val code = (error as? com.google.android.gms.common.api.ApiException)?.statusCode
                Logger.getLogger("GoogleDrive").warning("Google authorization failed: ${error.javaClass.simpleName}, status=$code")
                vm.notice("Không thể kết nối Google. Kiểm tra tài khoản, quyền Drive và kết nối mạng.")
            } finally {
                requesting = false
            }
        }
    }

    fun authorized(token: String?) {
        val direction = upload ?: return
        upload = null
        if (token.isNullOrBlank()) vm.notice("Chưa cấp quyền truy cập Drive.")
        else requestedAccount?.let { vm.sync(token, direction, it) }
    }

    val resolution = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        if (it.resultCode == Activity.RESULT_OK && it.data != null) {
            attempt { authorized(client.getAuthorizationResultFromIntent(it.data).accessToken) }
        } else authorized(null)
    }

    fun authorize(push: Boolean) {
        val email = account ?: return
        requestedAccount = email
        upload = push
        attempt {
            val request = AuthorizationRequest.builder()
                .setAccount(Account(email, "com.google"))
                .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive.appdata")))
                .build()
            val result = client.authorize(request).await()
            if (result.hasResolution()) {
                resolution.launch(IntentSenderRequest.Builder(requireNotNull(result.pendingIntent)).build())
            } else authorized(result.accessToken)
        }
    }

    LaunchedEffect(account) {
        if (account == null) upload = null
    }
    if (account == null) {
        Text("Đang dùng sổ khách. Đăng nhập để mở sổ Google đã lưu trên máy.", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(enabled = enabled, modifier = Modifier.fillMaxWidth(), onClick = {
            if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isBlank()) {
                vm.notice("Bản cài này chưa cấu hình đăng nhập Google.")
            } else attempt {
                val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
                val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                val result = credentials.getCredential(activity, request)
                val google = GoogleIdTokenCredential.createFrom(result.credential.data)
                // Use the subject from the platform credential only as a local namespace.
                // Drive access still requires a separate, account-bound authorization.
                val payload = java.util.Base64.getUrlDecoder().decode(google.idToken.split('.')[1])
                val claims = org.json.JSONObject(String(payload, Charsets.UTF_8))
                require(claims.getString("aud") == BuildConfig.GOOGLE_WEB_CLIENT_ID)
                require(claims.getString("email").equals(google.id, ignoreCase = true))
                val subject = claims.getString("sub").also { require(it.isNotBlank()) }
                val key = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(subject.toByteArray()).joinToString("") { "%02x".format(it) }
                vm.chooseAccount(google.id, key)
            }
        }) { Text("Đăng nhập bằng Google") }
    } else {
        Text(account.orEmpty(), style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = { confirm = true }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text("Lưu lên Google Drive")
        }
        OutlinedButton(onClick = { authorize(false) }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text("Khôi phục từ Drive")
        }
        TextButton(enabled = enabled, onClick = {
            attempt {
                vm.switchAccount(null)
                credentials.clearCredentialState(ClearCredentialStateRequest())
            }
        }) { Text("Đăng xuất") }
    }
    ui.accountChoice?.let { choice ->
        AlertDialog(
            onDismissRequest = { if (!busy) vm.dismissChoice() },
            title = { Text("Mở sổ Google") },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text(choice.email)
                    Text(if (choice.existing) "Mở sổ riêng đã lưu trên máy. Sổ khách được giữ riêng."
                        else "Mở sổ trống hoặc chuyển sổ khách vào tài khoản này. Khi chuyển, sổ khách sẽ trống.")
                    Text("Khi đăng xuất hoặc ứng dụng khởi động lại, hãy đăng nhập lại để mở sổ này.")
                    if (!choice.existing) TextButton(enabled = !busy, onClick = { vm.switchAccount(choice, true) }) {
                        Text("Chuyển sổ khách vào tài khoản")
                    }
                }
            },
            confirmButton = { TextButton(enabled = !busy, onClick = { vm.switchAccount(choice) }) {
                Text(if (choice.existing) "Mở sổ riêng" else "Mở sổ trống")
            } },
            dismissButton = { TextButton(enabled = !busy, onClick = vm::dismissChoice) { Text("Hủy") } }
        )
    }
    ui.page?.let { page ->
        val format = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss").withZone(ZoneId.systemDefault())
        AlertDialog(
            onDismissRequest = { if (!busy) vm.clearPage() },
            title = { Text("Chọn bản sao trên Drive") },
            text = {
                androidx.compose.foundation.layout.Column {
                    page.files.forEach { snapshot ->
                        TextButton(enabled = !busy, onClick = { vm.download(snapshot) }) {
                            Text(format.format(Instant.parse(snapshot.modified)) +
                                if (snapshot.checksum == null) " · bản cũ" else "")
                        }
                    }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            },
            confirmButton = { page.next?.let { next ->
                TextButton(enabled = !busy, onClick = { vm.listPage(next) }) { Text("Cũ hơn") }
            } },
            dismissButton = { TextButton(enabled = !busy, onClick = vm::clearPage) { Text("Đóng") } }
        )
    }
    if (requesting) LinearProgressIndicator(Modifier.fillMaxWidth())
    HorizontalDivider()
    if (confirm && account != null) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Lưu lên Google Drive?") },
            text = { Text("Tạo bản JSON chứa dữ liệu tài chính trong thư mục riêng của ứng dụng trên Drive của $account. Bản cũ được giữ lại. Tệp không có mật khẩu riêng.") },
            confirmButton = { TextButton(onClick = { confirm = false; authorize(true) }) { Text("Lưu lên Drive") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Hủy") } }
        )
    }
}
