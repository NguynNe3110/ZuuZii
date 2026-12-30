package com.uzuu.shipgoal.core.navigation

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.uzuu.shipgoal.presentation.app.ShipGoalUiState
import com.uzuu.shipgoal.presentation.components.*
import com.uzuu.shipgoal.presentation.theme.*

internal enum class Destination(val title: String, val short: String, val icon: Glyph) {
    Today("Mục tiêu hôm nay", "Hôm nay", Glyph.Bolt),
    Ledger("Sổ thu chi", "Thu chi", Glyph.Wallet),
    Plan("Kế hoạch chi tiêu", "Kế hoạch", Glyph.Check),
    Overview("Tổng quan", "Tổng quan", Glyph.Chart),
    Settings("Cài đặt", "Cài đặt", Glyph.Gear)
}

@Composable
private fun TopLogo(look: Appearance) {
    val c = ShipColors
    val photo = look.logo == "photo" && look.photo.isNotBlank()
    val shape = if (c.Detailed) CircleShape else RoundedCornerShape(11.dp)
    val frame = if (photo) Modifier else Modifier.shipBezel(1.44f)
        .background(if (c.Detailed) c.SurfaceElevated else c.PrimarySoft, shape)
    Box(Modifier.size(34.dp).then(frame), contentAlignment = Alignment.Center) {
        AppLogo(look, if (photo) Modifier.fillMaxSize().clip(shape) else Modifier.size(22.4.dp))
    }
}

@Composable
private fun TopButton(icon: Glyph, description: String, enabled: Boolean = true, click: () -> Unit) {
    val c = ShipColors
    Box(Modifier.size(42.dp).clip(c.compact)
        .then(if (c.Detailed) Modifier.background(c.enamel) else Modifier.background(c.SurfaceElevated))
        .border(1.dp, c.Thread, c.compact).press(enabled, description, click),
        contentAlignment = Alignment.Center) {
        Symbol(icon, if (icon == Glyph.Refresh) 18.dp else 21.dp, c.Text)
    }
}

@Composable
internal fun ShipHeader(
    page: Destination, look: Appearance, state: ShipGoalUiState, onSettings: () -> Unit,
    onBack: () -> Unit, onApply: () -> Unit, onClear: () -> Unit, onReset: () -> Unit,
    onPickPreview: () -> Unit = onSettings
) {
    val c = ShipColors
    val preview = state.previewing
    val editing = page == Destination.Settings || preview
    var menu by remember { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }
    Row(
        Modifier.fillMaxWidth().background(c.Surface.copy(alpha = if (c.Detailed) 1f else .95f))
            .then(if (c.Detailed) Modifier.background(c.edge) else Modifier)
            .drawBehind { drawLine(c.Faint, Offset(0f, size.height - .5.dp.toPx()),
                Offset(size.width, size.height - .5.dp.toPx()), 1.dp.toPx()) }
            .statusBarsPadding().padding(horizontal = if (preview) 10.dp else 14.dp)
            .padding(top = if (preview) 8.dp else 9.dp, bottom = if (preview) 9.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (editing) TopButton(Glyph.BackIcon, "Quay lại", click = onBack) else TopLogo(look)
        Row(Modifier.weight(1f).then(if (preview) Modifier.press(action = onPickPreview) else Modifier),
            horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            if (preview) TopLogo(look)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Label(page.title, if (preview) 14 else 17, FontWeight.Bold, c.Text,
                    leading = if (preview) 18f else 22f, tracking = -.34f, lines = 2)
                if (preview) {
                    Label("Xem thử · " + ShipPalettes[look.theme]?.label + " ﹀", 11, FontWeight.Medium, c.Primary)
                } else if (!editing) Label(state.dayLabel, 12, color = c.TextMuted)
            }
        }
        if (editing) {
            FrameButton("Áp dụng", primary = true, size = 13, weight = FontWeight.SemiBold,
                padding = if (c.Detailed) 20.dp else 13.dp, onClick = onApply)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box {
                    TopButton(Glyph.Refresh, "Đặt lại", !state.isLoading) {
                        if (page == Destination.Today) menu = true else confirm = "sample"
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Khôi phục dữ liệu mẫu") },
                            onClick = { menu = false; confirm = "sample" })
                        DropdownMenuItem(text = { Text("Xóa các đơn hôm nay") }, enabled = state.data.orders.isNotEmpty(),
                            onClick = { menu = false; confirm = "orders" })
                    }
                }
                TopButton(Glyph.Gear, "Cài đặt", !state.isLoading, onSettings)
            }
        }
    }
    confirm?.let { action ->
        val reset = action == "sample"
        AlertDialog(onDismissRequest = { confirm = null },
            title = { Text(if (reset) "Khôi phục dữ liệu mẫu?" else "Xóa các đơn hôm nay?") },
            text = { Text(if (reset) "Toàn bộ đơn, giao dịch và kế hoạch hiện tại sẽ được thay bằng dữ liệu mẫu."
                else "Các đơn hôm nay cũng sẽ bị xóa khỏi sổ thu chi.") },
            confirmButton = {
                TextButton(onClick = { confirm = null; if (reset) onReset() else onClear() }) {
                    Text(if (reset) "Khôi phục" else "Xóa", color = c.Danger)
                }
            }, dismissButton = { TextButton(onClick = { confirm = null }) { Text("Hủy") } })
    }
}

@Composable
private fun Tab(destination: Destination, current: Destination, go: (Destination) -> Unit, modifier: Modifier) {
    val c = ShipColors
    val active = current == destination
    val ink = if (active) c.Primary else c.TextMuted
    val bg = when {
        !active -> Modifier
        c.Detailed -> Modifier.background(c.enamel).border(1.dp, c.Thread, c.compact).flourish(tab = true)
        else -> Modifier.background(c.PrimarySoft)
    }
    Box(modifier.heightIn(min = 56.dp).clip(c.compact).then(bg)
        .selectable(active, role = Role.Tab) { go(destination) }, contentAlignment = Alignment.Center) {
        if (active && !c.Detailed) Box(Modifier.align(Alignment.TopCenter).size(19.dp, 3.dp)
            .background(c.Primary, CircleShape))
        Column(horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (c.Detailed) 2.dp else 3.dp)) {
            Symbol(destination.icon, if (active && c.Detailed) 20.dp else 18.dp, ink)
            Text(destination.short, color = ink, fontWeight = FontWeight.SemiBold, fontSize = 10.75.sp,
                lineHeight = 15.6.sp, letterSpacing = 0.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun ShipBottomNav(page: Destination, go: (Destination) -> Unit, add: (Boolean) -> Unit, menu: TransactionMenuState) {
    val c = ShipColors
    val art = c.art
    val edge = if (art != null) Modifier.background(Brush.verticalGradient(listOf(c.PrimarySoft, Color.Transparent)))
        .drawBehind {
            drawRect(Brush.horizontalGradient(listOf(art.pigment, art.glint, art.gilt, art.glint, art.pigment)),
                size = size.copy(height = 2.dp.toPx()))
        }.filigree(250.dp, .48f, 2.dp)
        else Modifier.drawBehind { drawRect(c.Border, size = size.copy(height = 1.dp.toPx())) }
    Row(Modifier.fillMaxWidth().background(c.Surface).then(edge).navigationBarsPadding()
        .padding(horizontal = if (c.Detailed) 5.dp else 4.dp)
        .padding(top = 7.dp, bottom = if (c.Detailed) 5.dp else 1.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        Tab(Destination.Today, page, go, Modifier.weight(1f))
        Tab(Destination.Ledger, page, go, Modifier.weight(1f))
        AddTransaction(menu, add)
        Tab(Destination.Plan, page, go, Modifier.weight(1f))
        Tab(Destination.Overview, page, go, Modifier.weight(1f))
    }
}

@Composable
internal fun ShipRail(page: Destination, go: (Destination) -> Unit, add: (Boolean) -> Unit, menu: TransactionMenuState) {
    Column(Modifier.width(100.dp).fillMaxHeight().background(ShipColors.Surface)
        .systemBarsPadding().verticalScroll(rememberScrollState()).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Destination.entries.filter { it != Destination.Settings }.forEach {
            Tab(it, page, go, Modifier.fillMaxWidth())
        }
        AddTransaction(menu, add, rail = true)
    }
}
