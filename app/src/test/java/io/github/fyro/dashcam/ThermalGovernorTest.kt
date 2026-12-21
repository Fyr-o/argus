package io.github.fyro.dashcam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThermalGovernorTest {

    @Test
    fun `baisse à 45, remonte seulement sous 40`() {
        val g = ThermalGovernor()
        assertFalse(g.onTemperature(44.9f))
        assertTrue(g.onTemperature(45f))
        assertTrue(g.reduced)
        assertFalse(g.onTemperature(47f))
        assertFalse(g.onTemperature(42f))
        assertTrue(g.reduced)
        assertTrue(g.onTemperature(39.5f))
        assertFalse(g.reduced)
    }

    @Test
    fun `température inconnue, rien ne change`() {
        val g = ThermalGovernor()
        assertFalse(g.onTemperature(null))
        assertEquals(false, g.reduced)
    }
}
