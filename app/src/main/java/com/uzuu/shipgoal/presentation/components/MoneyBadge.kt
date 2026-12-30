package com.uzuu.shipgoal.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uzuu.shipgoal.presentation.theme.*

internal fun moneyGlyph(category: String): Glyph = when (category) {
    "Giao hàng" -> Glyph.Bolt
    "Tiền lương", "Hóa đơn" -> Glyph.Wallet
    "Tiền tip", "Tiền boa" -> Glyph.Heart
    "Tiền thưởng", "Thưởng" -> Glyph.Star
    "Bán hàng", "Mua sắm" -> Glyph.Bag
    "Ăn uống" -> Glyph.Coffee
    "Xăng xe" -> Glyph.Fuel
    "Nhà ở" -> Glyph.Home
    "Công nghệ", "Tài khoản AI" -> Glyph.Cpu
    "Đi lại" -> Glyph.Ride
    "Học tập" -> Glyph.Book
    "Quà tặng" -> Glyph.Gift
    "Giải trí" -> Glyph.Music
    "Sức khỏe" -> Glyph.Plus
    else -> Glyph.Package
}

@Composable
internal fun MoneyBadge(category: String, income: Boolean = false, size: Dp = 38.dp, framed: Boolean = true) {
    val c = ShipColors
    val key = if (category == "Tài khoản AI") "Công nghệ" else category
    val color = if (income) c.Income else categoryTones[key] ?: categoryTones.getValue("Khác")
    val ink = if (c.IsDark || income) color else color.mix(c.Text, .53f)
    val frame = if (c.Detailed && framed) Modifier.border(1.dp, c.Faint, CircleShape).padding(3.dp) else Modifier
    Box(Modifier.size(size).then(frame).background(color.copy(alpha = .15f), CircleShape),
        contentAlignment = Alignment.Center) {
        Symbol(moneyGlyph(category), if (size < 38.dp) 18.dp else 20.dp, ink)
    }
}
