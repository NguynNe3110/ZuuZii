package com.uzuu.shipgoal.presentation.ledger

import androidx.core.graphics.toColorInt
import androidx.core.graphics.scale
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.uzuu.shipgoal.domain.model.Wallet
import java.util.UUID
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.uzuu.shipgoal.presentation.settings.readLogo
import com.uzuu.shipgoal.presentation.settings.encodeLogo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val symbols = mapOf(
    "bank" to ("Ngân hàng" to Icons.Rounded.AccountBalance),
    "cash" to ("Tiền mặt" to Icons.Rounded.Payments),
    "wallet" to ("Điện thoại" to Icons.Rounded.Smartphone),
    "driver" to ("Kiện hàng" to Icons.Rounded.Inventory2),
    "shop" to ("Cửa hàng" to Icons.Rounded.Storefront)
)
private val palette = mapOf(
    "#2563EB" to "Xanh dương", "#16A34A" to "Xanh lá", "#DB2777" to "Hồng",
    "#EA580C" to "Cam", "#7C3AED" to "Tím"
)

@Composable
internal fun WalletBadge(wallet: Wallet) {
    val image by produceState<Bitmap?>(null, wallet.photo) {
        value = null
        if (wallet.photo.length in 1..100000) value = withContext(Dispatchers.Default) {
            runCatching {
                val bytes = Base64.decode(wallet.photo, Base64.NO_WRAP)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth in 1..512 && bounds.outHeight in 1..512)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size) else null
            }.getOrNull()
        }
    }
    image?.let {
        Image(it.asImageBitmap(), null, Modifier.size(36.dp).clip(CircleShape))
        return
    }
    val tint = remember(wallet.color) {
        runCatching { Color(wallet.color.toColorInt()) }.getOrDefault(Color.Gray)
    }
    Icon(
        symbols[wallet.icon]?.second ?: Icons.Rounded.AccountBalanceWallet, null,
        Modifier.size(36.dp).background(tint.copy(alpha = .14f), CircleShape).padding(7.dp), tint = tint
    )
}

@Composable
internal fun WalletEditor(original: Wallet?, state: LedgerUiState, event: (LedgerUiEvent) -> Unit) {
    val id = rememberSaveable { original?.id ?: UUID.randomUUID().toString() }
    val base = original ?: Wallet(id, "")
    var name by rememberSaveable { mutableStateOf(base.name) }
    var icon by rememberSaveable { mutableStateOf(base.icon) }
    var color by rememberSaveable { mutableStateOf(base.color) }
    var photo by rememberSaveable { mutableStateOf(base.photo) }
    var photoError by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            photoError = false
            try {
                photo = withContext(Dispatchers.IO) {
                    val bitmap = readLogo(resolver, uri)
                    val side = minOf(bitmap.width, bitmap.height)
                    val square = Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
                    encodeLogo(square.scale(96, 96), false, 1f)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                photoError = true
            } finally {
                busy = false
            }
        }
    }
    val validColor = color.matches(Regex("#[0-9a-fA-F]{6}"))
    var opening by rememberSaveable { mutableStateOf("") }
    var default by rememberSaveable { mutableStateOf(state.settings.defaultWalletId == id) }
    var driver by rememberSaveable { mutableStateOf(state.settings.driverWalletId == id) }
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    val defaultId = if (default) id else state.settings.defaultWalletId?.takeUnless { it == id }
    val driverId = if (driver) id else state.settings.driverWalletId
    val draft = base.copy(
        name = name.trim(), icon = icon, color = color, photo = photo,
        openingBalance = original?.openingBalance ?: opening.toLongOrNull()
    )
    val dirty =
        draft != base || opening.isNotEmpty() || defaultId != state.settings.defaultWalletId || driverId != state.settings.driverWalletId
    val duplicate = state.wallets.any { it.id != id && it.name.equals(draft.name, true) }
    val invalidAmount = opening.isNotEmpty() && opening.toLongOrNull() == null
    fun close() = event(LedgerUiEvent.OpenTool(LedgerToolDialog.Wallets))
    fun cancel() {
        if (dirty) confirm = "discard" else close()
    }
    AlertDialog(
        onDismissRequest = ::cancel,
        title = { Text(if (original == null) "Tạo ví mới" else "Sửa ví") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WalletBadge(draft)
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        name, { name = it.take(40) }, label = { Text("Tên ví") },
                        singleLine = true, isError = duplicate, modifier = Modifier.weight(1f)
                    )
                }
                if (duplicate) Text("Tên ví đã được dùng.", color = MaterialTheme.colorScheme.error)
                Text("Biểu tượng", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    symbols.forEach { (key, item) ->
                        IconToggleButton(photo.isEmpty() && icon == key, { icon = key; photo = ""; photoError = false }, Modifier.weight(1f), enabled = !busy) {
                            Icon(
                                item.second,
                                item.first
                            )
                        }
                    }
                }
                Row {
                    TextButton(enabled = !busy, onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text(if (busy) "Đang xử lý…" else if (photo.isEmpty()) "Chọn ảnh ví" else "Đổi ảnh") }
                    if (photo.isNotEmpty()) TextButton(enabled = !busy, onClick = { photo = ""; photoError = false }) { Text("Bỏ ảnh") }
                }
                if (photoError) Text("Chọn ảnh JPEG, PNG hoặc WebP tối đa 5 MB.", color = MaterialTheme.colorScheme.error)
                Text("Màu ví", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth()) {
                    palette.forEach { (hex, label) ->
                        Box(
                            Modifier.weight(1f).height(48.dp)
                                .selectable(color == hex, role = Role.RadioButton) { color = hex }
                                .semantics { contentDescription = label }, contentAlignment = Alignment.Center
                        ) {
                            Box(
                                Modifier.size(32.dp)
                                    .background(Color(hex.toColorInt()), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (color == hex) Icon(Icons.Rounded.Check, null, tint = Color.White)
                            }
                        }
                    }
                }
                OutlinedTextField(color.removePrefix("#"), { raw ->
                    val hex = raw.removePrefix("#")
                    if (hex.length <= 6 && hex.all { it.digitToIntOrNull(16) != null }) color = "#" + hex.uppercase()
                }, prefix = { Text("#") }, label = { Text("Màu tùy chỉnh · RRGGBB") },
                    singleLine = true, isError = !validColor, modifier = Modifier.fillMaxWidth())
                if (original == null) OutlinedTextField(
                    opening, {
                    if (it.matches(Regex("-?[0-9]{0,12}"))) opening = it
                }, label = { Text("Số dư ban đầu (đ)") }, singleLine = true, isError = invalidAmount,
                    supportingText = { Text(if (invalidAmount) "Nhập số nguyên." else "Để trống nếu chưa biết số dư.") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(default, { default = it }); Text("Mặc định khi nhập")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        driver,
                        { driver = it },
                        enabled = state.settings.driverWalletId != id
                    ); Text("Nhận đơn nhanh")
                }
                if (original != null) {
                    if (id == state.settings.driverWalletId || id == state.settings.defaultWalletId) {
                        Text(
                            "Chọn ví khác cho vai trò hiện tại trước khi lưu trữ.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else TextButton(onClick = { confirm = "archive" }, enabled = !dirty) { Text("Lưu trữ ví") }
                }
                state.toolError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        dismissButton = { TextButton(onClick = ::cancel) { Text("Hủy") } },
        confirmButton = {
            TextButton(
                enabled = !busy && validColor && dirty && !duplicate && draft.name.isNotEmpty() && !invalidAmount,
                onClick = { event(LedgerUiEvent.SaveWallet(original, draft, defaultId, driverId)) }) { Text("Lưu ví") }
        })
    if (confirm != null) {
        val archive = confirm == "archive"
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (archive) "Lưu trữ ví này?" else "Bỏ thay đổi ví?") },
            text = { Text(if (archive) "Ví sẽ ẩn khi nhập. Lịch sử vẫn còn và số dư không chuyển sang ví khác." else "Thay đổi chưa lưu sẽ bị mất.") },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Quay lại") } },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    if (archive) event(
                        LedgerUiEvent.SaveWallet(
                            original,
                            base.copy(archived = true),
                            defaultId,
                            driverId
                        )
                    ) else close()
                }) { Text(if (archive) "Lưu trữ" else "Bỏ thay đổi") }
            })
    }
}

@Composable
internal fun WalletFilter(wallets: List<Wallet>, selected: String, select: (String) -> Unit) {
    if (wallets.isEmpty()) return
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected.isEmpty(), { select("") }, label = { Text("Tất cả ví") })
        wallets.sortedBy { it.archived }.forEach { wallet ->
            FilterChip(wallet.id == selected, { select(wallet.id) }, label = {
                Text(wallet.name + if (wallet.archived) " · Đã lưu trữ" else "")
            })
        }
    }
}
