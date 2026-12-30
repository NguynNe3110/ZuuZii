package com.uzuu.shipgoal.presentation.entry

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uzuu.shipgoal.domain.model.GoalRole
import com.uzuu.shipgoal.domain.model.Wallet
import com.uzuu.shipgoal.domain.model.formatVnd
import com.uzuu.shipgoal.presentation.components.*
import com.uzuu.shipgoal.presentation.theme.*
import java.time.LocalDate

private val keyRows = listOf(
    listOf("7", "8", "9", "date"), listOf("4", "5", "6", "+"),
    listOf("1", "2", "3", "−"), listOf("0", "000", "⌫", "save")
)

@Composable
internal fun EntryEditor(
    state: EntryUiState, wallets: List<Wallet>, ink: Color, keyHeight: Dp, keyboardOpen: Boolean,
    modifier: Modifier, event: (EntryUiEvent) -> Unit
) {
    val c = ShipColors
    val focus = LocalFocusManager.current
    val date = if (state.day == LocalDate.now()) "Hôm nay" else state.day.moneyLabel()
    val amountScale = remember { Animatable(1f) }
    LaunchedEffect(state.digits, state.previous) {
        if (state.digits.isNotEmpty()) {
            amountScale.snapTo(1.055f)
            amountScale.animateTo(1f, tween(145, easing = FastOutSlowInEasing))
        }
    }
    Column(modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        HorizontalDivider(color = c.BorderStrong)
        Row(Modifier.fillMaxWidth().heightIn(min = 42.dp), verticalAlignment = Alignment.CenterVertically) {
            if (state.previous != null) {
                Label(
                    formatVnd(state.previous) + if (state.add) " +" else " −",
                    14, FontWeight.Medium, c.TextMuted, Modifier.weight(.42f)
                )
            }
            BasicText(
                if (state.digits.isEmpty()) "0" else formatVnd(state.amount).removeSuffix("đ"),
                Modifier.weight(.58f).graphicsLayer {
                    transformOrigin = TransformOrigin(1f, .5f)
                    scaleX = amountScale.value
                    scaleY = amountScale.value
                }.semantics { contentDescription = "Số tiền " + formatVnd(state.amount) },
                maxLines = 1, autoSize = TextAutoSize.StepBased(14.sp, 28.sp, .5.sp),
                style = TextStyle(
                    color = if (state.digits.isEmpty()) c.TextMuted else ink,
                    fontFamily = ShipFont, fontWeight = FontWeight.Medium, textAlign = TextAlign.End
                )
            )
        }
        BasicTextField(
            state.note, { event(EntryUiEvent.EditNote(it)) },
            Modifier.fillMaxWidth().heightIn(min = 42.dp).background(c.SurfaceElevated, RoundedCornerShape(11.dp))
                .border(1.dp, if (keyboardOpen) ink else c.Border, RoundedCornerShape(11.dp))
                .padding(horizontal = 11.dp).semantics { contentDescription = "Ghi chú" },
            textStyle = TextStyle(color = c.Text, fontFamily = ShipFont, fontSize = 14.sp),
            singleLine = true, cursorBrush = SolidColor(ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() })
        ) { editor ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (state.note.isBlank()) Label("Ghi chú", color = c.TextMuted)
                editor()
            }
        }
        val visibleWallets = remember(wallets, state.walletId) {
            wallets.filter { !it.archived || it.id == state.walletId }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            visibleWallets.forEach { w ->
                val active = w.id == state.walletId
                val pillShape = RoundedCornerShape(9.dp)
                Box(
                    Modifier
                        .clip(pillShape)
                        .background(if (active) ink else c.SurfaceElevated)
                        .border(1.dp, if (active) ink else c.Border, pillShape)
                        .clickable { event(EntryUiEvent.SelectWallet(w.id)) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Label(
                        w.name, 12, if (active) FontWeight.SemiBold else FontWeight.Normal,
                        if (active) c.InkOnPrimary else c.Text
                    )
                }
            }
        }
        if (state.incoming) {
            Column(
                Modifier.fillMaxWidth()
                    .background(c.SurfaceElevated, RoundedCornerShape(10.dp))
                    .border(1.dp, c.Border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val isDelivery = state.goalRole == GoalRole.DELIVERY
                Row(
                    Modifier.fillMaxWidth().clickable { event(EntryUiEvent.ToggleGoalDelivery(!isDelivery)) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isDelivery,
                        onCheckedChange = { event(EntryUiEvent.ToggleGoalDelivery(it)) }
                    )
                    Column(Modifier.weight(1f)) {
                        Label("Tính vào tiền công ngày này", 13, FontWeight.Medium, c.Text)
                        if (state.goalRole == GoalRole.LEGACY_UNKNOWN) {
                            Label("Giao dịch cũ chưa phân loại — hãy xác nhận", 11, color = c.Amber)
                        }
                    }
                }
                if (isDelivery) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 14.dp)
                            .clickable { event(EntryUiEvent.ToggleCountsAsOrder(!state.countsAsOrder)) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = state.countsAsOrder,
                            onCheckedChange = { event(EntryUiEvent.ToggleCountsAsOrder(it)) }
                        )
                        Label("Đây là một đơn riêng", 12, FontWeight.Normal, c.TextMuted)
                    }
                }
            }
        }
        state.error?.let {
            Label(
                it,
                12,
                color = c.Danger,
                lines = 2,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        AnimatedVisibility(
            !keyboardOpen, enter = expandVertically(tween(180)) + fadeIn(),
            exit = shrinkVertically(tween(110)) + fadeOut(tween(90))
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                keyRows.forEach { keys ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        keys.forEach { key ->
                            NumberButton(
                                key,
                                ink,
                                date + "\n" + state.time,
                                Modifier.weight(1f).heightIn(min = keyHeight)
                            ) {
                                focus.clearFocus()
                                event(
                                    when (key) {
                                        "date" -> EntryUiEvent.ShowDialog(EntryDialog.DATE)
                                        "⌫" -> EntryUiEvent.Backspace
                                        "+", "−" -> EntryUiEvent.Calculate(add = key == "+")
                                        "save" -> EntryUiEvent.Save
                                        else -> EntryUiEvent.TypeDigits(key)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberButton(key: String, ink: Color, date: String, modifier: Modifier, click: () -> Unit) {
    val c = ShipColors
    val save = key == "save"
    val shape = if (save && c.Detailed) c.compact else RoundedCornerShape(8.dp)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) .91f else 1f,
        spring(dampingRatio = .64f, stiffness = 900f), label = "key-feedback"
    )
    val fill = if (save || pressed) ink else if (c.IsDark) c.SurfaceElevated else c.Surface
    val color = if (save || pressed) c.InkOnPrimary else if (key == "date") ink else c.Text
    val decoration = if (save && c.Detailed) Modifier.shipCuffs().rim(c, shape, primary = true) else Modifier
    Box(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale }.then(decoration)
            .background(fill, shape).border(1.dp, if (save) ink else c.Border, shape).clip(shape)
            .semantics {
                when (key) {
                    "save" -> contentDescription = "Lưu giao dịch"
                    "⌫" -> contentDescription = "Xóa chữ số"
                    "date" -> contentDescription = "Ngày giờ, " + date
                }
            }.clickable(source, null, role = Role.Button, onClick = click),
        contentAlignment = Alignment.Center
    ) {
        when (key) {
            "save" -> Symbol(Glyph.Check, 23.dp, color)
            "date" -> Label(
                date,
                if (date.length > 14) 10 else 12,
                FontWeight.Medium,
                color,
                align = TextAlign.Center,
                lines = 2
            )

            else -> Label(key, 21, FontWeight.Medium, color)
        }
    }
}
