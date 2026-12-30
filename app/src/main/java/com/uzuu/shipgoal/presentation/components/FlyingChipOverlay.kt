package com.uzuu.shipgoal.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uzuu.shipgoal.presentation.theme.ShipColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

private val ChipFlyEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val ImpactEase = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

data class FlyingChipFlight(
    val id: Long,
    val start: Offset,
    val end: Offset,
    val label: String
)

class FlyingChipController {
    val activeFlights = mutableStateListOf<FlyingChipFlight>()
    private var nextId = 1L

    fun launch(start: Offset, end: Offset, label: String) {
        if (start == Offset.Zero || end == Offset.Zero) return
        activeFlights.add(FlyingChipFlight(id = nextId++, start = start, end = end, label = label))
    }

    fun remove(id: Long) {
        activeFlights.removeAll { it.id == id }
    }
}

@Composable
fun rememberFlyingChipController(): FlyingChipController = remember { FlyingChipController() }

@Composable
fun FlyingChipOverlay(
    controller: FlyingChipController,
    onImpact: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        controller.activeFlights.forEach { flight ->
            key(flight.id) {
                FlightParticle(
                    flight = flight,
                    onImpact = onImpact,
                    onFinished = { controller.remove(flight.id) }
                )
            }
        }
    }
}

@Composable
private fun FlightParticle(
    flight: FlyingChipFlight,
    onImpact: () -> Unit,
    onFinished: () -> Unit
) {
    val colors = ShipColors
    val density = LocalDensity.current
    val pulseProgress = remember(flight.id) { Animatable(0f) }
    val flyProgress = remember(flight.id) { Animatable(0f) }
    val deltaProgress = remember(flight.id) { Animatable(0f) }
    var showDelta by remember(flight.id) { mutableStateOf(false) }

    val dx = flight.end.x - flight.start.x
    val dy = flight.end.y - flight.start.y
    val arcX = dx * 0.42f + (if (dx >= 0f) -with(density) { 18.dp.toPx() } else with(density) { 18.dp.toPx() })
    val arcY = min(dy * 0.55f - with(density) { 46.dp.toPx() }, -with(density) { 34.dp.toPx() })

    LaunchedEffect(flight.id) {
        launch {
            pulseProgress.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.tween(340, easing = ImpactEase)
            )
        }
        flyProgress.animateTo(
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.tween(350, easing = ChipFlyEase)
        )
        onImpact()
        showDelta = true
        deltaProgress.animateTo(
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.tween(560, easing = ImpactEase)
        )
        delay(20.milliseconds)
        onFinished()
    }

    if (pulseProgress.value < 0.99f) {
        val p = pulseProgress.value
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = (18f + 26f * p).dp.toPx()
            drawCircle(
                color = colors.Income.copy(alpha = (1f - p) * 0.85f),
                radius = r,
                center = flight.start,
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }

    if (flyProgress.value < 0.99f) {
        val t = flyProgress.value
        val oneMinusT = 1f - t
        val ctrlX = flight.start.x + arcX
        val ctrlY = flight.start.y + arcY
        val curX = oneMinusT * oneMinusT * flight.start.x + 2 * oneMinusT * t * ctrlX + t * t * flight.end.x
        val curY = oneMinusT * oneMinusT * flight.start.y + 2 * oneMinusT * t * ctrlY + t * t * flight.end.y
        val scale = if (t < 0.48f) 0.92f + 0.22f * (t / 0.48f) else 1.14f - 0.46f * ((t - 0.48f) / 0.52f)
        val alpha = if (t < 0.7f) 1f else (1f - (t - 0.7f) / 0.3f).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (curX - with(density) { 28.dp.toPx() }).roundToInt(),
                        y = (curY - with(density) { 14.dp.toPx() }).roundToInt()
                    )
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                }
                .shadow(10.dp, RoundedCornerShape(999.dp), ambientColor = colors.Income, spotColor = colors.Income)
                .background(colors.Income, RoundedCornerShape(999.dp))
                .padding(horizontal = 11.dp, vertical = 5.dp)
        ) {
            Text(
                text = flight.label,
                color = colors.InkOnPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }

    if (showDelta && deltaProgress.value < 0.99f) {
        val dt = deltaProgress.value
        val offsetY = with(density) { (-6f - 28f * dt).dp.toPx() }
        val deltaAlpha = if (dt < 0.28f) dt / 0.28f else (1f - (dt - 0.28f) / 0.72f).coerceIn(0f, 1f)
        val deltaScale = if (dt < 0.28f) 0.85f + 0.21f * (dt / 0.28f) else 1.06f - 0.1f * ((dt - 0.28f) / 0.72f)

        Text(
            text = flight.label,
            color = colors.Income,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (flight.end.x - with(density) { 20.dp.toPx() }).roundToInt(),
                        y = (flight.end.y - with(density) { 28.dp.toPx() } + offsetY).roundToInt()
                    )
                }
                .graphicsLayer {
                    alpha = deltaAlpha
                    scaleX = deltaScale
                    scaleY = deltaScale
                }
        )
    }
}
