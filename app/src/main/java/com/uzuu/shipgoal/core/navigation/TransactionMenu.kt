package com.uzuu.shipgoal.core.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.uzuu.shipgoal.presentation.components.*
import com.uzuu.shipgoal.presentation.theme.*
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
private fun Modifier.roundAction(ink: Color, active: Boolean): Modifier {
    val c = ShipColors
    return shipBezel(1.52f).drawBehind {
        val r = size.minDimension / 2
        if (active) {
            drawCircle(Brush.radialGradient(listOf(ink.copy(alpha = .64f), Color.Transparent),
                radius = r * 1.88f), r * 1.88f)
            drawCircle(c.Text, r + 8.dp.toPx())
        }
        if (c.Detailed) drawCircle(c.Thread, r + 6.dp.toPx())
        drawCircle(if (c.Detailed) c.Surface else c.Bg, r + 5.dp.toPx())
        if (c.Detailed) {
            drawCircle(Brush.radialGradient(.72f to ink, .93f to ink.mix(c.Bg, .46f), .95f to c.Surface, radius = r))
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .18f), Color.Transparent),
                center = Offset(size.width * .4f, size.height * .32f), radius = r))
        } else drawCircle(ink, r)
    }
}

@Stable
internal class TransactionMenuState {
    var center by mutableStateOf(Offset.Zero)
    var open by mutableStateOf(false)
    var aimed by mutableStateOf<Boolean?>(null)
    fun close() {
        open = false
        aimed = null
    }
}

// Offsets are in dp from the actual centre of the + button, in the same space as the two choices.
internal fun transactionTarget(dx: Float, dy: Float, rail: Boolean): Boolean? = when {
    -dy !in 22f..158f -> null
    rail -> when (dx) {
        in 8f..104f -> false
        in 105f..210f -> true
        else -> null
    }
    abs(dx) !in 15f..135f -> null
    else -> dx > 0
}

@Composable
internal fun AddTransaction(menu: TransactionMenuState, onAdd: (Boolean) -> Unit, rail: Boolean = false) {
    val c = ShipColors
    val add by rememberUpdatedState(onAdd)
    val haptic = LocalHapticFeedback.current
    Box(Modifier.size(56.dp).offset(y = if (rail) 0.dp else (-15).dp)
        .onGloballyPositioned { menu.center = it.positionInRoot() + Offset(it.size.width / 2f, it.size.height / 2f) }
        .roundAction(c.Primary, false)
        .semantics {
            role = Role.Button
            contentDescription = "Thêm giao dịch"
            onClick { add(false); true }
            onLongClick("Chọn thu hoặc chi") { menu.open = true; true }
            customActions = listOf(
                CustomAccessibilityAction("Ghi khoản thu") { add(true); true },
                CustomAccessibilityAction("Ghi khoản chi") { add(false); true }
            )
        }
        .pointerInput(menu, rail) {
            awaitEachGesture {
                val first = awaitFirstDown()
                first.consume()
                var moved = false
                var finished = false
                val deadline = first.uptimeMillis + 220L
                var last = first.uptimeMillis
                fun reveal() {
                    if (!menu.open) {
                        menu.open = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
                try {
                    while (true) {
                        // Pointer jitter must not restart the hold delay.
                        val change = if (menu.open) awaitPointerEvent() else
                            withTimeoutOrNull((deadline - last).coerceAtLeast(1L)) { awaitPointerEvent() }
                        if (change == null) { reveal(); continue }
                        val event = change.changes.firstOrNull { it.id == first.id } ?: break
                        if (event.isConsumed || change.changes.size > 1) break
                        last = event.uptimeMillis
                        event.consume()
                        if ((event.position - first.position).getDistance() > 12.dp.toPx()) {
                            moved = true
                            reveal()
                        }
                        if (last >= deadline) reveal()
                        val delta = event.position - Offset(size.width / 2f, size.height / 2f)
                        val choice = if (menu.open && moved)
                            transactionTarget(delta.x / density, delta.y / density, rail) else null
                        if (choice != null && choice != menu.aimed) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        menu.aimed = choice
                        if (!event.pressed) {
                            when {
                                choice != null -> { menu.close(); add(choice) }
                                moved -> menu.close()
                                !menu.open -> add(false)
                            }
                            finished = true
                            break
                        }
                    }
                } finally {
                    if (!finished) menu.close()
                }
            }
        }, contentAlignment = Alignment.Center) {
        Symbol(Glyph.Plus, if (c.Detailed) 26.dp else 24.dp, c.InkOnPrimary,
            stroke = if (c.Detailed) 2.5f else 2.2f)
    }
}

/** Draw in the same window as the button so that the opening gesture keeps its pointer. */
@Composable
internal fun TransactionMenu(menu: TransactionMenuState, rail: Boolean, add: (Boolean) -> Unit, transfer: () -> Unit) {
    val c = ShipColors
    val transition = updateTransition(menu.open, label = "quick-transaction")
    val progress by transition.animateFloat(
        transitionSpec = { tween(if (targetState) 210 else 145, easing = FastOutSlowInEasing) },
        label = "unfold"
    ) { if (it) 1f else 0f }
    BackHandler(menu.open) { menu.close() }
    if (!transition.currentState && !transition.targetState && progress == 0f) return
    var origin by remember { mutableStateOf(Offset.Zero) }
    val anchor = menu.center - origin
    Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }
        .semantics { paneTitle = "Chọn loại giao dịch"; isTraversalGroup = true }) {
        Box(Modifier.matchParentSize()
            .graphicsLayer { alpha = progress }
            .background(Brush.verticalGradient(0f to Color.Black.copy(alpha = .08f),
                .5f to Color.Black.copy(alpha = .23f), 1f to Color.Black.copy(alpha = .58f)))
            .clickable(remember { MutableInteractionSource() }, indication = null,
                onClickLabel = "Đóng menu") { menu.close() })
        FrameButton("Chuyển ví", Modifier.width(128.dp).absoluteOffset {
            IntOffset((anchor.x + (if (rail) 41 else -64).dp.toPx()).roundToInt(),
                (anchor.y - 196.dp.toPx()).roundToInt().coerceAtLeast(0))
        }.graphicsLayer { alpha = progress }, primary = true) {
            menu.close()
            transfer()
        }
        listOf(false, true).forEach { income ->
            val tone = if (income) c.Income else c.Expense
            val title = if (income) "Thu nhập" else "Khoản chi"
            val selected = menu.aimed == income
            val focus by animateFloatAsState(if (selected) 1.14f else 1f, tween(120), label = "quick-target")
            val dx = if (rail) (if (income) 157 else 53) else (if (income) 52 else -52)
            Column(
                Modifier.width(100.dp).height(98.dp)
                    .absoluteOffset {
                        IntOffset((anchor.x + (dx * progress - 50).dp.toPx()).roundToInt(),
                            (anchor.y - (67 * progress + 71).dp.toPx()).roundToInt())
                    }
                    .graphicsLayer {
                        alpha = progress
                        scaleX = .7f + .3f * progress
                        scaleY = scaleX
                    }
                    .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
                        if (menu.open) { menu.close(); add(income) }
                    },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween
            ) {
                Label(title, 12, FontWeight.Bold, if (selected) c.InkOnPrimary else c.Text,
                    Modifier.offset(y = if (selected) (-5).dp else 0.dp)
                        .background(if (selected) tone else c.Bg, c.compact)
                        .border(1.dp, tone, c.compact).padding(horizontal = 8.dp, vertical = 5.dp))
                Box(Modifier.size(54.dp).graphicsLayer { scaleX = focus; scaleY = focus }
                    .roundAction(tone, selected), contentAlignment = Alignment.Center) {
                    Symbol(if (income) Glyph.ArrowIn else Glyph.ArrowOut, 22.dp, c.InkOnPrimary)
                }
            }
        }
        Box(Modifier.size(56.dp).absoluteOffset {
            IntOffset((anchor.x - 28.dp.toPx()).roundToInt(), (anchor.y - 28.dp.toPx()).roundToInt())
        }.roundAction(c.Primary, true).clip(CircleShape)
            .press(description = "Đóng menu") { menu.close() }, contentAlignment = Alignment.Center) {
            Symbol(Glyph.Plus, 26.dp, c.InkOnPrimary, Modifier.graphicsLayer { rotationZ = 45f * progress }, 2.4f)
        }
    }
}
