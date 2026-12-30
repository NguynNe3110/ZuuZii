package com.uzuu.shipgoal.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.uzuu.shipgoal.R
import kotlin.math.roundToInt

// Transparent motifs exported from the project's SVG artwork. Labels remain native.
private data class Art(val emblem: Int, val flourish: Int, val cuff: Int, val divider: Int, val bezel: Int, val day: Int, val night: Int)

private val artwork = mapOf(
    "stars" to Art(R.drawable.sg_stars_emblem, R.drawable.sg_stars_flourish, R.drawable.sg_stars_cuff, R.drawable.sg_stars_filigree, R.drawable.sg_stars_bezel, R.drawable.sg_stars_land_day, R.drawable.sg_stars_land_night),
    "tide" to Art(R.drawable.sg_tide_emblem, R.drawable.sg_tide_flourish, R.drawable.sg_tide_cuff, R.drawable.sg_tide_filigree, R.drawable.sg_tide_bezel, R.drawable.sg_tide_land_day, R.drawable.sg_tide_land_night),
    "mist" to Art(R.drawable.sg_mist_emblem, R.drawable.sg_mist_flourish, R.drawable.sg_mist_cuff, R.drawable.sg_mist_filigree, R.drawable.sg_mist_bezel, R.drawable.sg_mist_land_day, R.drawable.sg_mist_land_night),
    "moth" to Art(R.drawable.sg_moth_emblem, R.drawable.sg_moth_flourish, R.drawable.sg_moth_cuff, R.drawable.sg_moth_filigree, R.drawable.sg_moth_bezel, R.drawable.sg_moth_land_day, R.drawable.sg_moth_land_night),
    "pulse" to Art(R.drawable.sg_pulse_emblem, R.drawable.sg_pulse_flourish, R.drawable.sg_pulse_cuff, R.drawable.sg_pulse_filigree, R.drawable.sg_pulse_bezel, R.drawable.sg_pulse_land_day, R.drawable.sg_pulse_land_night),
    "koi" to Art(R.drawable.sg_koi_emblem, R.drawable.sg_koi_flourish, R.drawable.sg_koi_cuff, R.drawable.sg_koi_filigree, R.drawable.sg_koi_bezel, R.drawable.sg_koi_land_day, R.drawable.sg_koi_land_night),
    "bow" to Art(R.drawable.sg_bow_emblem, R.drawable.sg_bow_flourish, R.drawable.sg_bow_cuff, R.drawable.sg_bow_filigree, R.drawable.sg_bow_bezel, R.drawable.sg_bow_land_day, R.drawable.sg_bow_land_night),
    "berry" to Art(R.drawable.sg_berry_emblem, R.drawable.sg_berry_flourish, R.drawable.sg_berry_cuff, R.drawable.sg_berry_filigree, R.drawable.sg_berry_bezel, R.drawable.sg_berry_land_day, R.drawable.sg_berry_land_night),
    "cat" to Art(R.drawable.sg_cat_emblem, R.drawable.sg_cat_flourish, R.drawable.sg_cat_cuff, R.drawable.sg_cat_filigree, R.drawable.sg_cat_bezel, R.drawable.sg_cat_land_day, R.drawable.sg_cat_land_night),
    "luck" to Art(R.drawable.sg_luck_emblem, R.drawable.sg_luck_flourish, R.drawable.sg_luck_cuff, R.drawable.sg_luck_filigree, R.drawable.sg_luck_bezel, R.drawable.sg_luck_land_day, R.drawable.sg_luck_land_night),
    "bloom" to Art(R.drawable.sg_bloom_emblem, R.drawable.sg_bloom_flourish, R.drawable.sg_bloom_cuff, R.drawable.sg_bloom_filigree, R.drawable.sg_bloom_bezel, R.drawable.sg_bloom_land_day, R.drawable.sg_bloom_land_night),
    "pearl" to Art(R.drawable.sg_pearl_emblem, R.drawable.sg_pearl_flourish, R.drawable.sg_pearl_cuff, R.drawable.sg_pearl_filigree, R.drawable.sg_pearl_bezel, R.drawable.sg_pearl_land_day, R.drawable.sg_pearl_land_night),
)

internal val ShipColorScheme.compact: RoundedCornerShape
    get() = art?.let {
        RoundedCornerShape(it.firstRadius.dp, it.secondRadius.dp, it.firstRadius.dp, it.secondRadius.dp)
    } ?: RoundedCornerShape(12.dp)

internal val ShipColorScheme.enamel: Brush
    get() = Brush.verticalGradient(if (IsDark)
        listOf(SurfaceElevated.mix(Primary, .10f), SurfaceElevated, Surface)
    else listOf(Surface, SurfaceElevated, PrimarySoft))

internal val ShipColorScheme.edge: Brush
    get() = Brush.linearGradient(listOf(PrimarySoft, Color.Transparent))

@Composable
internal fun Emblem(size: Dp = 24.dp, modifier: Modifier = Modifier, jewel: Boolean = false) {
    val c = ShipColors
    if (!c.Detailed) return
    val art = artwork[c.ThemeKey] ?: return
    Image(ImageBitmap.imageResource(if (jewel && c.ThemeKey == "cat") R.drawable.sg_cat_paw else art.emblem), null, modifier.size(size))
}

@Composable
internal fun Modifier.filigree(
    width: Dp = 174.dp, fraction: Float = .42f, y: Dp = 0.dp,
    theme: String? = null, bottom: Boolean = false
): Modifier {
    val c = ShipColors
    if (!c.Detailed && theme == null) return this
    val art = artwork[theme ?: c.ThemeKey] ?: return this
    val image = ImageBitmap.imageResource(art.divider)
    return drawWithContent {
        drawContent()
        val w = minOf(width.toPx(), size.width * fraction).roundToInt()
        val h = (w * image.height.toFloat() / image.width).roundToInt()
        val top = if (bottom) size.height - h + y.toPx() else y.toPx() - h / 2f
        drawImage(image, dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), top.roundToInt()),
            dstSize = IntSize(w, h))
    }
}

@Composable
internal fun Modifier.shipCuffs(max: Dp = 18.dp): Modifier {
    val c = ShipColors
    if (!c.Detailed) return this
    val art = artwork[c.ThemeKey] ?: return this
    val image = ImageBitmap.imageResource(art.cuff)
    return drawWithContent {
        drawContent()
        val w = minOf(max.toPx(), size.width * .21f).roundToInt()
        val h = (size.height - 2.dp.toPx()).roundToInt().coerceAtLeast(1)
        val at = IntOffset(-1.dp.roundToPx(), 1.dp.roundToPx())
        drawImage(image, dstSize = IntSize(w, h), dstOffset = at)
        scale(-1f, 1f) { drawImage(image, dstSize = IntSize(w, h), dstOffset = at) }
    }
}

@Composable
internal fun Modifier.flourish(tab: Boolean = false): Modifier {
    val c = ShipColors
    if (!c.Detailed) return this
    val art = artwork[c.ThemeKey] ?: return this
    val image = ImageBitmap.imageResource(art.flourish)
    return drawWithContent {
        drawContent()
        val width = minOf((if (tab) 48 else 72).dp.toPx(), size.width * .65f)
        val bounds = IntSize(width.roundToInt(), (width * image.height / image.width).roundToInt())
        val cut = if (tab) 19.dp.toPx() else minOf(width, size.width * .3f)
        clipRect(right = cut, bottom = size.height) { drawImage(image, dstSize = bounds) }
        scale(-1f, 1f) {
            clipRect(right = cut, bottom = size.height) { drawImage(image, dstSize = bounds) }
        }
    }
}

@Composable
fun Modifier.shipFrame(compact: Boolean = false, theme: String? = null): Modifier =
    if (compact) shipCuffs() else filigree(theme = theme)

@Composable
fun Modifier.shipLandscape(
    theme: String? = null, alpha: Float = 1f, hero: Boolean = false, cover: Boolean = false
): Modifier {
    val colors = ShipColors
    if (!colors.Detailed && theme == null) return this
    val art = artwork[theme ?: colors.ThemeKey] ?: return this
    val image = ImageBitmap.imageResource(if (colors.IsDark) art.night else art.day)
    return drawWithContent {
        val ratio = image.width.toFloat() / image.height
        val width = if (cover || theme != null) maxOf(size.width, size.height * ratio) else size.width
        val height = width / ratio
        clipRect {
            drawImage(image, dstSize = IntSize(width.roundToInt(), height.roundToInt()),
                dstOffset = IntOffset(((size.width - width) / 2).roundToInt(),
                    if (theme != null) ((size.height - height) / 2).roundToInt() else 0), alpha = alpha)
            if (hero) {
                drawRect(Brush.verticalGradient(.27f to Color.Transparent, 1f to colors.Surface,
                    endY = minOf(height, size.height * .83f).coerceAtLeast(1f)))
                drawRect(Brush.radialGradient(.22f to colors.Surface, .91f to Color.Transparent,
                    center = Offset(size.width / 2f, size.height * .46f),
                    radius = minOf(size.width * .47f, size.height * .48f)))
            }
        }
        drawContent()
    }
}

@Composable
fun Modifier.shipBezel(scale: Float = 1f): Modifier {
    val colors = ShipColors
    if (!colors.Detailed) return this
    val art = artwork[colors.ThemeKey] ?: return this
    val bezel = ImageBitmap.imageResource(art.bezel)
    return drawWithContent {
        drawContent()
        val length = (size.minDimension * scale).roundToInt()
        drawImage(bezel, dstSize = IntSize(length, length),
            dstOffset = IntOffset(((size.width - length) / 2).roundToInt(), ((size.height - length) / 2).roundToInt()))
    }
}
