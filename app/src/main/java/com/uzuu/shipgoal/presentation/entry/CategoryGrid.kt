package com.uzuu.shipgoal.presentation.entry

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uzuu.shipgoal.presentation.components.*
import com.uzuu.shipgoal.presentation.theme.*

@Composable
internal fun CategoryGrid(
    categories: List<String>, chosen: String, ink: Color, compact: Boolean,
    event: (EntryUiEvent) -> Unit
) {
    val c = ShipColors
    val focus = LocalFocusManager.current
    val side by animateDpAsState(if (compact) 45.dp else 50.dp, tween(200), label = "category-side")
    val gap by animateDpAsState(if (compact) 8.dp else 14.dp, tween(200), label = "category-gap")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(gap)) {
        (categories + "").chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { label ->
                    val create = label.isEmpty()
                    val active = !create && label == chosen
                    val scale = remember { Animatable(1f) }
                    LaunchedEffect(active) {
                        if (active) {
                            scale.snapTo(.9f)
                            scale.animateTo(1.1f, tween(125))
                            scale.animateTo(1f, spring(dampingRatio = .6f, stiffness = 450f))
                        }
                    }
                    val fill by animateColorAsState(when {
                        active -> ink
                        !c.IsDark -> c.Surface
                        else -> c.SurfaceElevated
                    }, tween(180), label = "category")
                    Column(Modifier.weight(1f).selectable(active, role = Role.RadioButton) {
                        focus.clearFocus()
                        event(if (create) EntryUiEvent.ShowDialog(EntryDialog.CREATE_CATEGORY)
                            else EntryUiEvent.SelectCategory(label))
                    }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val shape = if (c.Detailed) c.compact else CircleShape
                        val line = when {
                            create -> Modifier.drawBehind {
                                drawRoundRect(ink, cornerRadius = CornerRadius(if (c.Detailed) 12.dp.toPx() else size.minDimension / 2),
                                    style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 6f))))
                            }
                            active -> Modifier.border(2.dp, ink, shape).padding(3.dp)
                            c.Detailed -> Modifier.border(1.dp, c.Faint, shape)
                            else -> Modifier
                        }
                        Box(Modifier.size(side).graphicsLayer { scaleX = scale.value; scaleY = scale.value },
                            contentAlignment = Alignment.Center) {
                            val tone = categoryTones[label]
                            val glyphInk = when {
                                active -> c.InkOnPrimary
                                create -> ink
                                !c.IsDark -> c.TextMuted
                                tone != null -> tone.mix(c.Text, .27f)
                                else -> c.Income
                            }
                            Box(Modifier.fillMaxSize().then(line).clip(shape).background(fill),
                                contentAlignment = Alignment.Center) {
                                Symbol(if (create) Glyph.Plus else moneyGlyph(label), 24.dp, glyphInk)
                            }
                            if (active) Emblem(18.dp, Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-5).dp))
                        }
                        Label(if (create) "Tạo mới" else label, 12, color = c.Text, align = TextAlign.Center, lines = 2)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
