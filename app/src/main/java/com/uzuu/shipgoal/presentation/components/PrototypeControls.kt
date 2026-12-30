package com.uzuu.shipgoal.presentation.components

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uzuu.shipgoal.presentation.theme.*

@Composable
internal fun Label(
    text: String, size: Int = 14, weight: FontWeight = FontWeight.Normal,
    color: Color = LocalContentColor.current, modifier: Modifier = Modifier,
    lines: Int = 1, align: TextAlign? = null, leading: Float = size * 1.45f, tracking: Float = 0f
) {
    Text(text, modifier, color = color, fontSize = size.sp, fontWeight = weight, fontFamily = ShipFont,
        lineHeight = leading.sp, letterSpacing = tracking.sp, textAlign = align,
        maxLines = lines, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun Modifier.press(
    enabled: Boolean = true, description: String? = null, action: () -> Unit
): Modifier {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val highlight = ShipColors.Primary.copy(alpha = .13f)
    return this.then(if (description == null) Modifier else Modifier.semantics { contentDescription = description })
        .background(if (down) highlight else Color.Transparent)
        .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = action)
}

internal fun Modifier.rim(c: ShipColorScheme, shape: Shape, primary: Boolean = false): Modifier =
    if (!c.Detailed) this else this.border(if (primary) 3.dp else 4.dp, if (primary) c.Surface else c.Faint, shape)
        .then(if (!primary) Modifier.border(3.dp, c.Surface, shape) else Modifier)
        .border(1.dp, c.Thread, shape)

@Composable
internal fun FrameButton(
    text: String, modifier: Modifier = Modifier, primary: Boolean = false, enabled: Boolean = true,
    active: Boolean = false, decorated: Boolean = primary || active, small: Boolean = false,
    size: Int = if (small) 12 else 14, height: Dp = if (small) 36.dp else 42.dp,
    padding: Dp = if (primary) 12.dp else 10.dp, weight: FontWeight = if (small || active) FontWeight.SemiBold else FontWeight.Bold,
    ink: Color? = null, onClick: () -> Unit
) {
    val c = ShipColors
    val shape = when {
        c.Detailed -> c.compact
        small -> RoundedCornerShape(50)
        else -> RoundedCornerShape(11.dp)
    }
    val fill = when {
        primary -> c.Primary
        active -> c.PrimarySoft
        small && !c.Detailed -> Color.White.copy(alpha = .05f)
        else -> c.SurfaceElevated
    }
    val border = when {
        active -> if (c.Detailed) c.Primary else c.BorderStrong
        c.Detailed -> c.Faint
        primary -> Color.Transparent
        small -> c.BorderStrong
        else -> c.Border
    }
    val content = ink ?: when {
        primary -> c.InkOnPrimary
        active -> c.Primary
        small && !c.Detailed -> c.TextMuted
        else -> c.Text
    }
    val ornate = c.Detailed && decorated
    val outline = if (ornate) Modifier.shipCuffs(if (active) 10.dp else 18.dp) else Modifier
    Box(modifier.heightIn(min = height).then(outline)
        .then(if (ornate) Modifier.rim(c, shape, primary) else Modifier)
        .clip(shape).background(fill).border(1.dp, border, shape)
        .then(if (ornate && primary) Modifier.background(Brush.verticalGradient(
            listOf(Color.White.copy(alpha = .13f), Color.Transparent, Color.Black.copy(alpha = .06f))))
            else Modifier)
        .press(enabled, action = onClick).padding(horizontal = padding, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Label(text, size, weight, if (enabled) content else content.copy(alpha = .45f))
    }
}

@Composable
internal fun SectionTitle(title: String, size: Int = 16, modifier: Modifier = Modifier, emblemSize: Dp = 25.dp, jewel: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Emblem(emblemSize, jewel = jewel)
        Label(title, size, FontWeight.Bold, ShipColors.Text, tracking = -.02f * size, lines = 2)
    }
}
