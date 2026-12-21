package io.github.fyro.dashcam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShockDetectorTest {

    private val g = ShockDetector.STANDARD_GRAVITY

    @Test
    fun `téléphone immobile, aucun choc`() {
        val detector = ShockDetector(thresholdG = 1.5f)
        val shocks = (0 until 500).count { detector.onSample(0f, g, 0f, it * 20L) }
        assertEquals(0, shocks)
    }

    @Test
    fun `vibrations de la route sous le seuil, aucun choc`() {
        val detector = ShockDetector(thresholdG = 1.5f)
        val shocks = (0 until 500).count {
            val bump = if (it % 2 == 0) 0.4f * g else -0.4f * g
            detector.onSample(0f, g + bump, 0f, it * 20L)
        }
        assertEquals(0, shocks)
    }

    @Test
    fun `un choc de 3 g est détecté une seule fois`() {
        val detector = ShockDetector(thresholdG = 2f, cooldownMs = 5_000)
        repeat(50) { detector.onSample(0f, g, 0f, it * 20L) }
        val hits = (50 until 60).count { detector.onSample(3f * g, g, 0f, it * 20L) }
        assertEquals(1, hits)
    }

    @Test
    fun `un nouveau choc compte après le délai`() {
        val detector = ShockDetector(thresholdG = 2f, cooldownMs = 1_000)
        repeat(50) { detector.onSample(0f, g, 0f, it * 20L) }
        assertTrue(detector.onSample(3f * g, g, 0f, 1_000))
        repeat(50) { detector.onSample(0f, g, 0f, 1_020 + it * 20L) }
        assertFalse(detector.onSample(3f * g, g, 0f, 1_500))
        repeat(50) { detector.onSample(0f, g, 0f, 1_520 + it * 20L) }
        assertTrue(detector.onSample(3f * g, g, 0f, 2_600))
    }

    @Test
    fun `la position du téléphone sur le support ne compte pas`() {
        val detector = ShockDetector(thresholdG = 1.5f)
        val tilted = (0 until 200).count { detector.onSample(g * 0.6f, g * 0.8f, 0f, it * 20L) }
        assertEquals(0, tilted)
    }
}
