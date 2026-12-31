package com.uzuu.shipgoal.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.uzuu.shipgoal.domain.model.MoneyEntry
import com.uzuu.shipgoal.domain.model.formatVnd
import com.uzuu.shipgoal.presentation.theme.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.uzuu.shipgoal.presentation.theme.shipFrame
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val dayFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy")
internal fun LocalDate.moneyLabel(): String = format(dayFormat)
internal fun YearMonth.moneyLabel(): String = "Tháng $monthValue / $year"

internal val incomeCategories = listOf("Giao hàng", "Tiền lương", "Tiền boa", "Tiền thưởng", "Bán hàng", "Thu khác")
internal val spendingCategories = listOf(
    "Ăn uống", "Xăng xe", "Nhà ở", "Mua sắm", "Hóa đơn", "Công nghệ",
    "Đi lại", "Học tập", "Quà tặng", "Giải trí", "Sức khỏe", "Khác"
)

internal fun moneyIcon(category: String): ImageVector = when (category) {
    "Giao hàng" -> Icons.Rounded.Bolt
    "Tiền lương", "Hóa đơn" -> Icons.Rounded.AccountBalanceWallet
    "Tiền boa" -> Icons.Rounded.FavoriteBorder
    "Tiền thưởng" -> Icons.Rounded.Star
    "Bán hàng", "Mua sắm" -> Icons.Rounded.ShoppingBag
    "Ăn uống" -> Icons.Rounded.LocalCafe
    "Xăng xe" -> Icons.Rounded.LocalGasStation
    "Nhà ở" -> Icons.Rounded.Home
    "Công nghệ" -> Icons.Rounded.Memory
    "Đi lại" -> Icons.Rounded.DirectionsCar
    "Học tập" -> Icons.AutoMirrored.Rounded.MenuBook
    "Quà tặng" -> Icons.Rounded.CardGiftcard
    "Giải trí" -> Icons.Rounded.MusicNote
    "Sức khỏe" -> Icons.Rounded.LocalHospital
    else -> Icons.Rounded.Category
}

@Composable
internal fun TransactionLine(entry: MoneyEntry, timeline: Boolean, onEdit: (MoneyEntry) -> Unit, walletName: String?) {
    val c = ShipColors
    val ink = if (entry.income) c.Income else c.Expense
    val hasNote = entry.note.isNotBlank() && entry.note != entry.category
    val detail = listOfNotNull(
        entry.category.takeIf { hasNote }, entry.time.takeUnless { timeline || it.isBlank() }, walletName,
        when (entry.goalRole) {
            com.uzuu.shipgoal.domain.model.GoalRole.DELIVERY -> if (entry.countsAsOrder) "Đơn chạy" else "Tiền công"
            com.uzuu.shipgoal.domain.model.GoalRole.LEGACY_UNKNOWN -> "Chưa phân loại"
            else -> null
        }
    ).joinToString(" · ")
    val gutters = if (timeline) 12.dp else 0.dp
    Row(Modifier.fillMaxWidth().padding(horizontal = gutters)
        .heightIn(min = if (timeline) 58.dp else 64.dp)
        .clip(if (c.Detailed) c.compact else RoundedCornerShape(6.dp))
        .press { onEdit(entry) }, horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (timeline) Label(entry.time, 11, color = c.TextMuted, modifier = Modifier.width(36.dp))
        Box(Modifier.width(if (timeline) 32.dp else 38.dp), contentAlignment = Alignment.Center) {
            if (timeline) Box(Modifier.height(58.dp).width(1.dp).background(c.Thread))
            val badge = if (timeline && !c.Detailed) 32.dp else 38.dp
            Box(Modifier.requiredSize(badge).background(if (timeline) c.Surface else c.SurfaceElevated, CircleShape)) { MoneyBadge(entry.category, entry.income, badge) }
        }
        Column(Modifier.weight(1f).padding(vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Label(if (hasNote) entry.note else entry.category, 13, color = c.Text, lines = 2)
            if (detail.isNotEmpty()) Label(detail, if (timeline) 11 else 12,
                if (timeline && c.Detailed) FontWeight.Medium else FontWeight.Normal, c.TextMuted, lines = 2)
        }
        BasicText((if (entry.income) "+" else "-") + formatVnd(entry.amount),
            modifier = Modifier.widthIn(max = 118.dp), maxLines = 1,
            autoSize = TextAutoSize.StepBased(10.sp, 13.sp, .5.sp),
            style = TextStyle(fontFamily = ShipFont, textAlign = TextAlign.End, color = ink,
                fontWeight = FontWeight.SemiBold))
        Label("›", 13, color = c.Text)
    }
}

@Composable
internal fun PeriodButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = ShipColors
    val shape = if (c.Detailed) c.compact else RoundedCornerShape(11.dp)
    val outer = if (c.Detailed) Modifier.shipCuffs().rim(c, shape).clip(shape).background(c.enamel)
        else Modifier.clip(shape).background(c.Surface).border(1.dp, c.BorderStrong, shape)
    Box(modifier.heightIn(min = 42.dp).then(outer).press(action = onClick)
        .padding(horizontal = if (c.Detailed) 20.dp else 11.dp, vertical = 5.dp), contentAlignment = Alignment.Center) {
        BasicText(label + " ⌄", maxLines = 1, autoSize = TextAutoSize.StepBased(11.sp, 15.sp, .5.sp),
            style = TextStyle(fontFamily = ShipFont, fontWeight = FontWeight.Bold, color = c.Text))
    }
}
