package com.uzuu.shipgoal.presentation.ledger

import androidx.core.graphics.toColorInt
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
    var opening by rememberSaveable { mutableStateOf("") }
    var default by rememberSaveable { mutableStateOf(state.settings.defaultWalletId == id) }
    var driver by rememberSaveable { mutableStateOf(state.settings.driverWalletId == id) }
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    val defaultId = if (default) id else state.settings.defaultWalletId?.takeUnless { it == id }
    val driverId = if (driver) id else state.settings.driverWalletId
    val draft = base.copy(
        name = name.trim(), icon = icon, color = color,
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
                        IconToggleButton(icon == key, { icon = key }, Modifier.weight(1f)) {
                            Icon(
                                item.second,
                                item.first
                            )
                        }
                    }
                }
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
                enabled = dirty && !duplicate && draft.name.isNotEmpty() && !invalidAmount,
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
