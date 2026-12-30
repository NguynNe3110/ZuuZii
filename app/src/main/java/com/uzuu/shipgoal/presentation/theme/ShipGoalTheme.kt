package com.uzuu.shipgoal.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.uzuu.shipgoal.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.runtime.SideEffect
import android.app.Activity

private val LocalShipColors = staticCompositionLocalOf { resolveColors(Appearance(), false) }
val ShipColors: ShipColorScheme
    @Composable @ReadOnlyComposable get() = LocalShipColors.current

internal val ShipFont = FontFamily(
    Font(R.font.bevietnampro_regular, FontWeight.Normal),
    Font(R.font.bevietnampro_medium, FontWeight.Medium),
    Font(R.font.bevietnampro_semibold, FontWeight.SemiBold),
    Font(R.font.bevietnampro_bold, FontWeight.Bold),
    Font(R.font.bevietnampro_extrabold, FontWeight.ExtraBold)
)
internal val ShipMono = FontFamily(Font(R.font.jetbrainsmono, FontWeight.Bold))

private fun type(size: Int, weight: FontWeight, height: Float = size * 1.45f, spacing: Float = 0f) =
    TextStyle(fontFamily = ShipFont, fontSize = size.sp, fontWeight = weight,
        lineHeight = height.sp, letterSpacing = spacing.sp)

val ShipTypography = Typography(
    displayLarge = type(48, FontWeight.ExtraBold),
    displayMedium = type(40, FontWeight.ExtraBold),
    displaySmall = type(32, FontWeight.ExtraBold, 38f, -.96f),
    headlineLarge = type(28, FontWeight.Bold),
    headlineMedium = type(24, FontWeight.Bold),
    headlineSmall = type(20, FontWeight.Bold),
    titleLarge = type(18, FontWeight.Bold),
    titleMedium = type(17, FontWeight.Bold, 22f, -.34f),
    titleSmall = type(15, FontWeight.Bold),
    bodyLarge = type(14, FontWeight.Normal),
    bodyMedium = type(14, FontWeight.Normal),
    bodySmall = type(12, FontWeight.Normal),
    labelLarge = type(14, FontWeight.SemiBold),
    labelMedium = type(12, FontWeight.SemiBold),
    labelSmall = type(11, FontWeight.SemiBold)
)

// 3. A single immutable scheme feeds both Material components and custom drawing.
@Composable
fun ShipGoalTheme(look: Appearance = Appearance(), content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val colors = remember(look, systemDark) { resolveColors(look, systemDark) }
    val scheme = remember(colors) {
        with(colors) {
            (if (IsDark) darkColorScheme() else lightColorScheme()).copy(
                primary = Primary, onPrimary = InkOnPrimary,
                primaryContainer = PrimarySoft, onPrimaryContainer = Primary,
                secondary = Sky, onSecondary = InkOnPrimary,
                secondaryContainer = SurfaceHover, onSecondaryContainer = Text,
                tertiary = Amber, onTertiary = InkOnPrimary,
                tertiaryContainer = SurfaceElevated, onTertiaryContainer = Text,
                background = Bg, onBackground = Text,
                surface = Surface, onSurface = Text,
                surfaceVariant = SurfaceElevated, onSurfaceVariant = TextMuted,
                surfaceContainerLowest = Bg, surfaceContainerLow = Surface,
                surfaceContainer = SurfaceElevated, surfaceContainerHigh = SurfaceElevated,
                surfaceContainerHighest = SurfaceHover, surfaceTint = Primary,
                outline = TextDim, outlineVariant = BorderStrong,
                error = Danger, onError = InkOnPrimary,
                errorContainer = DangerSoft, onErrorContainer = Danger
            )
        }
    }
    val view = LocalView.current
    val window = (view.context as? Activity)?.window
    if (!view.isInEditMode && window != null) {
        SideEffect {
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !colors.IsDark
                isAppearanceLightNavigationBars = !colors.IsDark
            }
        }
    }
    // Match the prototype's minimum readable sizes, and honour enlarged system text.
    val density = LocalDensity.current
    val appDensity = remember(density) { Density(density.density, density.fontScale.coerceAtLeast(1f)) }
    CompositionLocalProvider(
        LocalDensity provides appDensity,
        LocalShipColors provides colors,
        androidx.compose.material3.LocalContentColor provides colors.Text
    ) {
        MaterialTheme(colorScheme = scheme, typography = ShipTypography, content = content)
    }
}
