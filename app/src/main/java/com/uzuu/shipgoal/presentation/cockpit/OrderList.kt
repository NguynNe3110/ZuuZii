package com.uzuu.shipgoal.presentation.cockpit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uzuu.shipgoal.domain.model.DeliveryOrder
import com.uzuu.shipgoal.domain.model.formatVnd
import com.uzuu.shipgoal.presentation.components.*
import com.uzuu.shipgoal.presentation.theme.*

internal fun LazyListScope.orderList(state: CockpitUiState, event: (CockpitUiEvent) -> Unit, topGap: Dp) {
    val orders = state.data.orders
    item("orders_header") {
        val c = ShipColors
        val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
        Column(Modifier.fillMaxWidth().padding(top = topGap).filigree(195.dp, .54f)
            .background(c.Surface, shape)
            .then(if (c.Detailed) Modifier.background(c.edge, shape) else Modifier)
            .drawBehind {
                clipRect {
                    drawRoundRect(if (c.Detailed) c.Thread else c.Border, size = size.copy(height = size.height + 32.dp.toPx()),
                        cornerRadius = CornerRadius(16.dp.toPx()), style = Stroke(2.dp.toPx()))
                    if (c.Detailed) drawRoundRect(c.Faint, topLeft = Offset(3.5.dp.toPx(), 3.5.dp.toPx()),
                        size = size.copy(width = size.width - 7.dp.toPx(), height = size.height + 32.dp.toPx()),
                        cornerRadius = CornerRadius(13.dp.toPx()), style = Stroke(1.dp.toPx()))
                }
            }
            .padding(horizontal = 15.dp).padding(top = if (c.Detailed) 22.dp else 15.dp, bottom = 1.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Đã nhập (${orders.size})", 15, Modifier.weight(1f), jewel = true)
                Label("Chạm nhãn để sửa tên", if (c.Detailed) 11 else 12, color = c.TextMuted)
            }
            if (c.Detailed) HorizontalDivider(Modifier.padding(top = 10.dp), color = c.Faint)
        }
    }
    if (orders.isEmpty()) item("orders_empty") {
        Box(Modifier.orderGroup(true).padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
            Label("Chưa có đơn nào hôm nay", 13, color = ShipColors.TextMuted)
        }
    }
    itemsIndexed(orders, key = { _, row -> "order-" + row.id }) { i, order ->
        Column(Modifier.orderGroup(i == orders.lastIndex)) {
            OrderRow(order, state.editingOrderId == order.id, state.lastAddedOrderId == order.id, event)
        }
    }
}

// Draw one continuous card while keeping the rows lazy, even for long workdays.
@Composable
private fun Modifier.orderGroup(last: Boolean): Modifier {
    val c = ShipColors
    val border = if (c.Detailed) c.Thread else c.Border
    val r = if (last) 16.dp else 0.dp
    val shape = RoundedCornerShape(bottomStart = r, bottomEnd = r)
    return fillMaxWidth().background(c.Surface, shape)
        .drawBehind {
            val half = .5.dp.toPx()
            val radius = r.toPx()
            for (x in listOf(half, size.width - half)) {
                drawLine(border, Offset(x, 0f), Offset(x, size.height - radius), 1.dp.toPx())
                if (c.Detailed) {
                    val x2 = if (x == half) 3.5.dp.toPx() else x - 3.dp.toPx()
                    drawLine(c.Faint, Offset(x2, 0f), Offset(x2, size.height - radius), 1.dp.toPx())
                }
            }
        }
        .then(if (last) Modifier.drawBehind {
            clipRect(top = size.height - r.toPx()) {
                drawRoundRect(border, topLeft = Offset(0f, -16.dp.toPx()),
                    size = size.copy(height = size.height + 16.dp.toPx()),
                    cornerRadius = CornerRadius(16.dp.toPx()), style = Stroke(2.dp.toPx()))
            }
        } else Modifier)
        .padding(horizontal = 15.dp).padding(top = 9.dp, bottom = if (last) 15.dp else 0.dp)
}

@Composable
private fun OrderRow(order: DeliveryOrder, editing: Boolean, fresh: Boolean, event: (CockpitUiEvent) -> Unit) {
    val c = ShipColors
    val halo = remember(order.id) { Animatable(0f) }
    LaunchedEffect(fresh) {
        if (fresh) {
            halo.snapTo(1f)
            halo.animateTo(0f, tween(720))
        }
    }
    val tag = if (c.Detailed) c.compact else RoundedCornerShape(50)
    val fill = if (c.IsDark) Color.White.copy(alpha = .03f) else c.Surface
    Row(Modifier.fillMaxWidth().clip(c.compact).background(fill)
        .drawBehind { drawRect(c.Primary.copy(alpha = .13f * halo.value)) }
        .border(1.dp, if (editing) c.Primary else c.Faint, c.compact)
        .padding(horizontal = if (c.Detailed) 9.dp else 13.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f, fill = false).heightIn(min = 36.dp)
                .background(if (c.Detailed) c.Surface else Color.White.copy(alpha = .05f), tag)
                .border(1.dp, c.Faint, tag).clip(tag)
                .press { event(CockpitUiEvent.Edit(order.id)) }
                .padding(horizontal = 11.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Label(order.title.ifBlank { "Đơn" }, 13, FontWeight.SemiBold, c.Text, Modifier.weight(1f, false))
                Symbol(Glyph.Edit, 13.dp, c.TextDim)
            }
            Label(order.timeLabel.ifBlank { "Chưa rõ giờ" }, 11, color = c.TextDim)
        }
        BasicText("+" + formatVnd(order.amount), Modifier.widthIn(max = 117.dp), maxLines = 1,
            autoSize = TextAutoSize.StepBased(10.sp, 14.sp, .5.sp),
            style = TextStyle(color = c.Income, fontWeight = FontWeight.Bold, fontFamily = ShipFont))
        Box(Modifier.size(36.dp).clip(c.compact).press(description = "Xóa đơn " + formatVnd(order.amount)) {
            event(CockpitUiEvent.Remove(order.id))
        }, contentAlignment = Alignment.Center) { Symbol(Glyph.Trash, 18.dp, c.TextDim) }
    }
    AnimatedVisibility(editing) {
        var title by rememberSaveable(order.id) { mutableStateOf(order.title) }
        Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TitleChoices(title) { title = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val save = { event(CockpitUiEvent.Rename(order.id, title)) }
                CompactInput(title, { title = it.take(50) }, "Nhãn đơn hàng", Modifier.weight(1f), done = save)
                FrameButton("Lưu", primary = true, height = 44.dp, onClick = save)
            }
        }
    }
}
