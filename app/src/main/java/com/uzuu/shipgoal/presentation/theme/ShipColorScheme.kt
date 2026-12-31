package com.uzuu.shipgoal.presentation.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

typealias Appearance = com.uzuu.shipgoal.domain.model.Appearance

// 2. Resolve semantic roles before building MaterialTheme. No mutable process-wide palette.
@Immutable
data class ShipColorScheme(
    val ThemeKey: String,
    val IsDark: Boolean,
    val Detailed: Boolean,
    val Bg: Color,
    val Surface: Color,
    val SurfaceElevated: Color,
    val SurfaceHover: Color,
    val Border: Color,
    val BorderStrong: Color,
    val Text: Color,
    val TextMuted: Color,
    val TextDim: Color,
    val Primary: Color,
    val PrimarySoft: Color,
    val Amber: Color,
    val Sky: Color,
    val Violet: Color,
    val Income: Color,
    val Expense: Color,
    val Danger: Color,
    val InkOnPrimary: Color,
    val ArcStart: Color,
    val ArcMiddle: Color,
    val ArcEnd: Color
) {
    internal val art get() = if (Detailed) ornamentPalettes[ThemeKey] else null
    val Thread = art?.let { if (IsDark) Surface.mix(it.trim, .60f) else it.lightThread } ?: BorderStrong
    val Faint = art?.let { if (IsDark) Surface.mix(it.trim, .32f) else it.lightFaint } ?: Border
    val PrimaryStrong = Primary.mix(Text, .12f)
    val PrimaryBright = ArcMiddle
    val AmberSoft = Amber.copy(alpha = .14f)
    val AmberBright = Amber.mix(Text, .12f)
    val AmberDeep = Amber.mix(Bg, .1f)
    val SkySoft = Sky.copy(alpha = .14f)
    val SkyBright = Sky.mix(Text, .12f)
    val VioletSoft = Violet.copy(alpha = .14f)
    val DangerSoft = Danger.copy(alpha = .14f)
    val SurfaceGlass = Surface.copy(alpha = .96f)
    val ToastBg = SurfaceElevated
}

internal fun Color.mix(other: Color, amount: Float): Color = Color(
    red + (other.red - red) * amount,
    green + (other.green - green) * amount,
    blue + (other.blue - blue) * amount
)

private fun Color.readable(dark: Boolean): Color {
    // Preserve hue, bounding luminance even for black or white selected as an accent.
    val target = luminance().let { if (dark) it.coerceIn(.43f, .545f) else it.coerceAtMost(.097f) }
    if (luminance() == target) return this
    val lighter = luminance() < target
    val end = if (lighter) Color.White else Color.Black
    var lo = 0f
    var hi = 1f
    repeat(10) {
        val mid = (lo + hi) / 2
        if ((mix(end, mid).luminance() < target) == lighter) lo = mid else hi = mid
    }
    return mix(end, hi)
}

fun resolveColors(look: Appearance, systemDark: Boolean): ShipColorScheme {
    val key = look.theme.takeIf { it in ShipPalettes } ?: "original"
    val palette = ShipPalettes.getValue(key)
    val dark = when (look.mode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }
    val custom = look.accent.removePrefix("#").takeIf { it.length == 6 }
        ?.toIntOrNull(16)?.let { Color(it or 0xFF000000.toInt()) }
    val primary = custom?.readable(dark) ?: if (dark) palette.darkInk else palette.lightInk
    val wash = custom?.mix(Color.White, .68f) ?: palette.wash
    val detailed = palette.premium && !look.simpleArt
    val ornament = if (detailed) ornamentPalettes[key] else null
    val bg = when {
        dark -> palette.darkBackground
        detailed && key == "cat" -> BaseColors.catBackground
        detailed && key == "berry" -> BaseColors.berryBackground
        else -> BaseColors.canvas.mix(wash, .37f)
    }
    val surface = when {
        dark -> palette.darkSurface
        detailed && key == "cat" -> BaseColors.catPaper
        detailed && key == "berry" -> BaseColors.berryPaper
        detailed -> Color.White.mix(wash, .09f)
        else -> Color.White
    }
    val text = when {
        dark -> BaseColors.text.dark.mix(primary, .09f)
        detailed -> BaseColors.detailedInk.mix(primary, .30f)
        else -> BaseColors.text.light
    }
    val muted = when {
        dark -> BaseColors.muted.dark.mix(primary, .08f)
        detailed -> BaseColors.detailedMuted.mix(primary, .38f)
        else -> BaseColors.muted.light
    }
    val sky = if (!dark && detailed && key == "berry") BaseColors.berrySky else BaseColors.sky.resolve(dark)
    val pink = custom != null && custom.red >= custom.blue && custom.blue > custom.green &&
        custom.red - custom.green >= .078f
    val pair = if (pink) ShipPalettes.getValue("pink") else palette
    val income = incomeTones[look.income] ?: incomeTones.getValue(pair.income)
    val arc = if (!dark && custom == null) palette.arc else emptyList()
    val paint = primary
    return ShipColorScheme(
        ThemeKey = key, IsDark = dark, Detailed = detailed,
        Bg = bg, Surface = surface,
        SurfaceElevated = if (dark) surface.mix(BaseColors.elevatedTint, .07f) else Color.White.mix(wash, if (detailed) .31f else .25f),
        SurfaceHover = if (dark) surface.mix(BaseColors.hoverTint, .14f) else Color.White.mix(wash, .55f),
        Border = if (dark) muted.copy(alpha = .23f) else primary.copy(alpha = .16f),
        BorderStrong = if (dark) (ornament?.trim ?: primary).copy(alpha = .4f) else primary.copy(alpha = if (detailed) .36f else .31f),
        Text = text, TextMuted = muted, TextDim = if (!dark && detailed) muted else BaseColors.dim.resolve(dark),
        Primary = primary, PrimarySoft = if (dark) primary.copy(alpha = .12f) else Color.White.mix(wash, .48f),
        Amber = BaseColors.amber.resolve(dark),
        Sky = sky, Violet = BaseColors.violet.resolve(dark),
        Income = income.resolve(dark), Expense = pair.expense.resolve(dark),
        Danger = BaseColors.danger.resolve(dark),
        InkOnPrimary = BaseColors.onPrimary.resolve(dark),
        ArcStart = arc.getOrNull(0) ?: if (dark) paint.mix(sky, .43f) else sky,
        ArcMiddle = arc.getOrNull(1) ?: paint,
        ArcEnd = arc.getOrNull(2) ?: if (dark) paint.mix(text, .3f) else text
    )
}

internal fun Appearance.withAccess(premium: Boolean): Appearance =
    if (!premium && ShipPalettes[theme]?.premium == true) copy(theme = "original", accent = "") else this
