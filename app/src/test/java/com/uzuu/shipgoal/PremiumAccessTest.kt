package com.uzuu.shipgoal

import com.uzuu.shipgoal.domain.usecase.PremiumAccess
import com.uzuu.shipgoal.presentation.theme.Appearance
import com.uzuu.shipgoal.presentation.theme.ShipPalettes
import com.uzuu.shipgoal.presentation.theme.withAccess
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class PremiumAccessTest {
    @Test fun guestAndLateResponsesCannotGrantPremium() = runBlocking {
        val access = PremiumAccess(this)
        assertNull(access.currentSession())
        assertFalse(access.active.value)
        access.reset(true)
        val first = requireNotNull(access.currentSession())
        assertFalse(access.active.value)
        access.applyVerifiedExpiry(first, System.currentTimeMillis() + 60000)
        assertTrue(access.active.value)
        access.reset(false)
        assertFalse(access.active.value)
        access.reset(true)
        access.applyVerifiedExpiry(first, System.currentTimeMillis() + 60000)
        assertFalse(access.active.value)
        val second = requireNotNull(access.currentSession())
        access.applyVerifiedExpiry(second, 1)
        assertFalse(access.active.value)
        access.applyVerifiedExpiry(second, System.currentTimeMillis() + 60000)
        access.applyVerifiedExpiry(second, null)
        assertFalse(access.active.value)
    }

    @Test fun storedThemeNeverGrantsAccess() {
        val saved = Appearance(theme = ShipPalettes.entries.first { it.value.premium }.key)
        assertEquals("original", saved.withAccess(false).theme)
        assertEquals(saved, saved.withAccess(true))
    }
}
