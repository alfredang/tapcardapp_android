package com.tertiaryinfotech.tapcard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionDurationTest {
    private val day = 86_400_000L

    @Test fun defaultIsSevenDaysUnlessBiometricWasOn() {
        assertEquals(SessionDuration.SEVEN_DAYS, SessionDuration.load(null, biometricEnabled = false))
        assertEquals(SessionDuration.ALWAYS, SessionDuration.load(null, biometricEnabled = true))
        assertEquals(SessionDuration.THIRTY_DAYS, SessionDuration.load(30, biometricEnabled = true))
    }

    @Test fun lapsesAfterItsLifetime() {
        val now = 100 * day
        assertFalse(SessionDuration.lapsed(SessionDuration.THREE_DAYS, now - 2 * day, now, 0, coldLaunch = true))
        assertTrue(SessionDuration.lapsed(SessionDuration.THREE_DAYS, now - 4 * day, now, 0, coldLaunch = false))
        assertFalse(SessionDuration.lapsed(SessionDuration.SEVEN_DAYS, 0, now, 0, coldLaunch = true))
    }

    @Test fun everyTimeMeansEachLaunchOrAMinuteAway() {
        assertTrue(SessionDuration.lapsed(SessionDuration.ALWAYS, 1, 2, 0, coldLaunch = true))
        assertFalse(SessionDuration.lapsed(SessionDuration.ALWAYS, 1, 2, 30_000, coldLaunch = false))
        assertTrue(SessionDuration.lapsed(SessionDuration.ALWAYS, 1, 2, 60_000, coldLaunch = false))
    }
}
