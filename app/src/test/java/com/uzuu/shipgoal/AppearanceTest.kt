package com.uzuu.shipgoal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.uzuu.shipgoal.presentation.theme.*
import com.uzuu.shipgoal.presentation.overview.calendarColors
import com.uzuu.shipgoal.presentation.overview.calendarInk
import org.junit.Assert.*
import org.junit.Test

class AppearanceTest {
    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance() + .05f
        val y = b.luminance() + .05f
        return maxOf(x, y) / minOf(x, y)
    }

    @Test fun bothModesKeepReadableMoneyAndText() {
        assertEquals(20, ShipPalettes.size)
        assertEquals(12, ShipPalettes.values.count { it.premium })
        for (key in ShipPalettes.keys) for (dark in listOf(false, true)) {
            val c = resolveColors(Appearance(theme = key), dark)
            assertEquals(dark, c.IsDark)
            for (ink in listOf(c.Income, c.Expense, c.Text, c.TextMuted, c.Primary)) {
                for (surface in listOf(c.Surface, c.SurfaceElevated, c.Bg)) {
                    assertTrue("$key dark=$dark, $ink on $surface", contrast(ink, surface) >= 4.5f)
                }
            }
            assertTrue(contrast(c.InkOnPrimary, c.Primary) >= 4.5f)
            assertNotEquals(c.Income, c.Expense)
        }
    }

    @Test fun calendarLevelsHaveLegibleNumbersInEveryTheme() {
        for (key in ShipPalettes.keys) for (dark in listOf(false, true)) {
            val c = resolveColors(Appearance(theme = key), dark)
            for (tone in listOf(c.Income, c.Expense, c.Sky)) {
                val scale = calendarColors(tone, c)
                assertEquals(5, scale.distinct().size)
                scale.forEach { fill ->
                    assertTrue("$key, dark=$dark, $fill", contrast(calendarInk(fill, c), fill) >= 4.5f)
                }
            }
        }
    }

    @Test fun systemPreferenceAndManualOverridesStayIndependent() {
        val rose = Appearance(theme = "bow")
        assertEquals(Color(0xFF285595), resolveColors(rose, false).Income)
        assertEquals(Color(0xFF92BCF5), resolveColors(rose, true).Income)
        val selected = rose.copy(mode = "dark", income = "iris")
        assertEquals(resolveColors(selected, false), resolveColors(selected, true))
        assertEquals(resolveColors(selected, true).Income, resolveColors(selected.copy(theme = "luck"), true).Income)
        assertTrue(resolveColors(selected, false).Detailed)
        assertFalse(resolveColors(selected.copy(simpleArt = true), true).Detailed)
        for (accent in listOf("#000000", "#ffffff", "#ff96c3")) {
            for (dark in listOf(false, true)) {
                val c = resolveColors(rose.copy(accent = accent), dark)
                assertTrue(contrast(c.InkOnPrimary, c.Primary) > 4.5f)
                assertTrue(contrast(c.Primary, c.Surface) > 4.5f)
            }
        }
    }
}