package io.github.fyro.argus

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChargeSessionTest {

    private val t0 = 1_766_300_000_000L

    @Test
    fun firstTimeEverIsANewSession() {
        assertTrue(ChargeSession.isNewSession(t0, 0L))
    }

    @Test
    fun regularPassesWhileChargingAreTheSameSession() {
        assertFalse(ChargeSession.isNewSession(t0 + 30_000, t0))
        assertFalse(ChargeSession.isNewSession(t0 + ChargeSession.GAP_MS, t0))
    }

    @Test
    fun longSilenceMeansUnpluggedThenReplugged() {
        assertTrue(ChargeSession.isNewSession(t0 + ChargeSession.GAP_MS + 1, t0))
        assertTrue(ChargeSession.isNewSession(t0 + 3_600_000, t0))
    }

    @Test
    fun clockGoingBackwardsCountsAsNewSession() {
        assertTrue(ChargeSession.isNewSession(t0 - 1, t0))
    }
}
