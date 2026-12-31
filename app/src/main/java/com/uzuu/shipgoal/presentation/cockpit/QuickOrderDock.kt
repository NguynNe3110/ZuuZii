package com.uzuu.shipgoal.presentation.cockpit

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uzuu.shipgoal.domain.model.QUICK_ORDER_TITLES
import com.uzuu.shipgoal.domain.model.formatShortK
import com.uzuu.shipgoal.presentation.components.*
import com.uzuu.shipgoal.presentation.theme.*

@Composable
internal fun QuickOrderDock(
    state: CockpitUiState, event: (CockpitUiEvent) -> Unit, add: (Long?, Offset) -> Unit, radius: Dp
) {
    val c = ShipColors
    val shape = RoundedCornerShape(bottomStart = radius, bottomEnd = radius)
    var submitCenter by remember { mutableStateOf(Offset.Zero) }
    val focus = LocalFocusManager.current
    val submit = { add(null, submitCenter); focus.clearFocus() }
    Column(Modifier.fillMaxWidth().clip(shape).dockBackground().border(1.dp, c.Thread, shape)
        .animateContentSize().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            SectionTitle("Thêm đơn", 15, jewel = true)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FrameButton(state.draftOrderTitle.ifBlank { "Nhãn" }, Modifier.widthIn(max = 125.dp),
                    small = true, active = state.showOrderTitle, decorated = false, padding = 11.dp) {
                    event(CockpitUiEvent.ToggleTitle)
                }
                FrameButton(if (state.editingChips) "Xong" else "Tùy chỉnh nút", small = true,
                    active = state.editingChips, decorated = false, padding = 11.dp) {
                    event(CockpitUiEvent.ToggleChips)
                }
            }
        }
        val wallets = state.data.wallets.filterNot { it.archived }
        val quickWallet = wallets.find { it.id == state.data.goalSettings.driverWalletId }
        var picking by rememberSaveable { mutableStateOf(false) }
        Box(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(c.compact)
                .background(c.SurfaceElevated).press { picking = true }.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (quickWallet != null) com.uzuu.shipgoal.presentation.ledger.WalletBadge(quickWallet)
                Label("Ví nhận nhanh · " + (quickWallet?.name ?: "Chọn ví"), 13, FontWeight.SemiBold,
                    c.Text, Modifier.weight(1f), lines = 2)
                Label("⌄", 16, color = c.TextMuted)
            }
            androidx.compose.material3.DropdownMenu(expanded = picking, onDismissRequest = { picking = false },
                containerColor = c.Surface) {
                wallets.forEach { wallet ->
                    androidx.compose.material3.DropdownMenuItem(
                        leadingIcon = { com.uzuu.shipgoal.presentation.ledger.WalletBadge(wallet) },
                        text = { Label(wallet.name, color = if (quickWallet == wallet) c.Primary else c.Text, lines = 2) },
                        onClick = {
                            picking = false
                            if (wallet != quickWallet) event(CockpitUiEvent.SelectQuickWallet(wallet.id))
                        })
                }
            }
        }
        if (state.editingChips) {
            val original = state.data.quickChips
            var values by rememberSaveable(original) { mutableStateOf(original.map { it.toString() }) }
            for (row in 0..1) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in row * 2..row * 2 + 1) {
                    CompactInput(values[i], { raw ->
                        values = values.toMutableList().also { it[i] = raw.filter(Char::isDigit).take(12) }
                    }, "Nút ${i + 1}", Modifier.weight(1f), numeric = true)
                }
            }
            FrameButton("Lưu 4 nút nhanh", Modifier.fillMaxWidth(), primary = true, height = 38.dp) {
                event(CockpitUiEvent.SaveChips(values.mapIndexed { i, v -> v.toLongOrNull() ?: original[i] }))
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.data.quickChips.forEach { amount ->
                    var center by remember { mutableStateOf(Offset.Zero) }
                    val styling = if (c.Detailed) Modifier.shipCuffs().rim(c, c.compact)
                        .clip(c.compact).background(c.enamel)
                    else Modifier.clip(c.compact).background(c.PrimarySoft).border(1.dp, c.BorderStrong, c.compact)
                    Box(Modifier.weight(1f).heightIn(min = 44.dp)
                        .onGloballyPositioned { center = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f) }
                        .then(styling).press { add(amount, center) }.padding(horizontal = if (c.Detailed) 9.dp else 4.dp),
                        contentAlignment = Alignment.Center) {
                        BasicText("+" + formatShortK(amount), maxLines = 1,
                            style = TextStyle(color = if (c.Detailed) c.Text else c.Primary, fontFamily = ShipFont,
                                fontWeight = if (c.Detailed) FontWeight.ExtraBold else FontWeight.Bold),
                            autoSize = TextAutoSize.StepBased(9.sp, 14.sp, .5.sp))
                    }
                }
            }
        }
        if (state.showOrderTitle) {
            TitleChoices(state.draftOrderTitle) { event(CockpitUiEvent.Title(it)) }
            CompactInput(state.draftOrderTitle, { event(CockpitUiEvent.Title(it.take(50))) },
                "Hoặc nhập nhãn (ví dụ Đơn xa)", Modifier.fillMaxWidth())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            CompactInput(state.draftOrderAmount, { event(CockpitUiEvent.Amount(it)) }, "Số tiền (ví dụ 38000)",
                Modifier.weight(1f), numeric = true, invalid = state.orderError != null, done = submit)
            FrameButton("Thêm", Modifier.width(if (c.Detailed) 85.dp else 77.dp)
                .onGloballyPositioned { submitCenter = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f) },
                primary = true, height = 44.dp, padding = 8.dp, onClick = submit)
        }
        state.orderError?.let { Label(it, 12, color = c.Danger, lines = 2) }
    }
}

@Composable
internal fun TitleChoices(current: String, select: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        for (name in QUICK_ORDER_TITLES) {
            FrameButton(name, small = true, height = 34.dp, active = current == name, padding = 8.dp,
                decorated = false, size = 11) { select(if (current == name) "" else name) }
        }
    }
}

@Composable
internal fun CompactInput(
    value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier,
    numeric: Boolean = false, invalid: Boolean = false, done: (() -> Unit)? = null
) {
    val c = ShipColors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val border = when { invalid -> c.Danger; focused -> c.Primary; c.Detailed -> c.Faint; else -> c.BorderStrong }
    val focus = LocalFocusManager.current
    BasicTextField(value, onChange,
        modifier.semantics { contentDescription = hint }.heightIn(min = 44.dp)
            .background(c.Bg, c.compact).border(1.dp, border, c.compact).padding(horizontal = 13.dp),
        interactionSource = interaction, singleLine = true, cursorBrush = SolidColor(c.Primary),
        textStyle = TextStyle(fontFamily = ShipFont, color = c.Text, fontSize = 14.sp),
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text,
            imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { done?.invoke() ?: focus.clearFocus() })
    ) { editor ->
        Box(contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Label(hint, color = if (c.IsDark) c.TextDim else c.TextMuted)
            editor()
        }
    }
}
