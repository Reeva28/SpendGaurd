package com.spendguard

import com.spendguard.service.PauseGate
import com.spendguard.service.PauseGate.Decision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PauseGateTest {
    private val s = 1_000L
    private val m = 60 * s

    @Test fun openingFoodAppStartsFiveMinutePause() {
        val g = PauseGate()
        assertEquals(Decision.Pause(5 * m), g.onFoodAppOpened(0))
        assertTrue(g.isPausing(1 * m))
    }

    @Test fun comingBackContinuesSameCountdown() {
        val g = PauseGate()
        g.onFoodAppOpened(0)
        assertEquals(Decision.Pause(5 * m), g.onFoodAppOpened(2 * m)) // not reset to 7 min
    }

    @Test fun afterCountdownFoodAppsAreFreeFor30Min() {
        val g = PauseGate()
        g.onFoodAppOpened(0)
        assertEquals(Decision.Free, g.onFoodAppOpened(5 * m))
        assertEquals(Decision.Free, g.onFoodAppOpened(34 * m))
        assertEquals(Decision.Pause(35 * m + 5 * m), g.onFoodAppOpened(35 * m)) // fresh pause later
    }

    @Test fun countdownRunsOutWhileAway() {
        val g = PauseGate()
        g.onFoodAppOpened(0)
        assertEquals(Decision.Free, g.onFoodAppOpened(10 * m))
        assertFalse(g.isPausing(10 * m))
    }

    @Test fun staleCountdownLongAgoStartsANewPause() {
        val g = PauseGate()
        g.onFoodAppOpened(0)
        assertEquals(Decision.Pause(3 * 60 * m + 5 * m), g.onFoodAppOpened(3 * 60 * m))
    }

    @Test fun guestsUnlocksImmediately() {
        val g = PauseGate()
        g.onFoodAppOpened(0)
        g.bypass(1 * m)
        assertFalse(g.isPausing(1 * m))
        assertEquals(Decision.Free, g.onFoodAppOpened(20 * m))
    }

    @Test fun stateSurvivesRestart() {
        val g = PauseGate()
        g.onFoodAppOpened(0)
        val restored = PauseGate(state = g.state)
        assertEquals(Decision.Pause(5 * m), restored.onFoodAppOpened(1 * m))
    }

    @Test fun guestsCode() {
        assertTrue(PauseGate.isGuestsCode("guests"))
        assertTrue(PauseGate.isGuestsCode("  Guests "))
        assertTrue(PauseGate.isGuestsCode("GUEST"))
        assertFalse(PauseGate.isGuestsCode("gue"))
        assertFalse(PauseGate.isGuestsCode("no guests"))
    }
}
