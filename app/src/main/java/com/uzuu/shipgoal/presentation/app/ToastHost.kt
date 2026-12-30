package com.uzuu.shipgoal.presentation.app

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.uzuu.shipgoal.presentation.components.*
import com.uzuu.shipgoal.presentation.theme.*

@Composable
internal fun ToastHost(toast: ToastMessage?, modifier: Modifier = Modifier, action: () -> Unit) {
    val c = ShipColors
    AnimatedContent(toast, modifier, contentAlignment = Alignment.BottomCenter,
        transitionSpec = {
            (slideInVertically(tween(310, easing = EaseOutCubic)) { it } +
                fadeIn(tween(140)) + scaleIn(tween(320, easing = EaseOutBack), .88f))
                .togetherWith(fadeOut(tween(140)) + slideOutVertically(tween(160)) { it / 2 })
                .using(null)
        }, label = "feedback") { current ->
        if (current == null) {
            Spacer(Modifier.size(0.dp))
            return@AnimatedContent
        }
        val button = current.actionLabel
        val shape = if (c.Detailed) c.compact else RoundedCornerShape(16.dp)
        Surface(shape = shape, border = BorderStroke(1.dp, c.Thread), color = c.ToastBg,
            shadowElevation = if (c.Detailed) 12.dp else 8.dp, modifier = Modifier.widthIn(max = 430.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }) {
            Row(Modifier.heightIn(min = 48.dp)
                .then(if (c.Detailed) Modifier.background(c.edge) else Modifier)
                .padding(start = 10.dp, end = if (button != null) 5.dp else 16.dp)
                .padding(vertical = if (button == null) 7.dp else 4.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                val seal = if (c.Detailed) Modifier.size(34.dp).shipBezel(1.05f)
                    else Modifier.size(28.dp).background(c.PrimarySoft, CircleShape)
                Box(seal, contentAlignment = Alignment.Center) {
                    Symbol(if (button == null) Glyph.Bell else Glyph.Check,
                        if (c.Detailed) 15.dp else 17.dp, if (c.Detailed) c.Text else c.Primary)
                }
                Label(current.message, 13, FontWeight.SemiBold, c.Text,
                    Modifier.weight(1f, fill = false), lines = 4)
                if (button != null) {
                    Box(Modifier.heightIn(min = 44.dp).clip(c.compact).background(c.PrimarySoft)
                        .press(enabled = current === toast, action = action).padding(horizontal = 11.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center) {
                        Label(button, 13, FontWeight.Bold, c.Primary)
                    }
                }
            }
        }
    }
}
