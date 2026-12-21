package io.github.fyro.dashcam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.StringWriter

class GpsTest {

    private val fix = GpsFix(
        timeMillis = 1_000_000L,
        latitude = 48.856614,
        longitude = -2.352222,
        speedMps = 24.2f,
        altitudeM = 35.0,
    )

    @Test
    fun `vitesse convertie en km par heure`() {
        assertEquals(87, fix.speedKmh)
        assertEquals(null, fix.copy(speedMps = null).speedKmh)
    }

    @Test
    fun `incrustation avec position récente`() {
        val lines = OverlayText.lines(fix.timeMillis + 2_000, fix)
        assertEquals(3, lines.size)
        assertEquals("87 km/h", lines[1])
        assertEquals("48.85661 N · 2.35222 O", lines[2])
    }

    @Test
    fun `incrustation sans GPS ou avec une position trop vieille`() {
        assertEquals("GPS : recherche…", OverlayText.lines(0, null)[1])
        val stale = OverlayText.lines(fix.timeMillis + OverlayText.STALE_AFTER_MS + 1, fix)
        assertEquals("GPS : recherche…", stale[1])
    }

    @Test
    fun `vitesse inconnue`() {
        val lines = OverlayText.lines(fix.timeMillis, fix.copy(speedMps = null))
        assertEquals("-- km/h", lines[1])
    }

    @Test
    fun `trace GPX valide`() {
        val out = StringWriter()
        GpxWriter(out, "DC_<test>").use { it.add(fix) }
        val gpx = out.toString()
        assertTrue(gpx.startsWith("<?xml"))
        assertTrue(gpx.contains("<name>DC_&lt;test&gt;</name>"))
        assertTrue(gpx.contains("<trkpt lat=\"48.856614\" lon=\"-2.352222\">"))
        assertTrue(gpx.contains("<time>1970-01-01T00:16:40Z</time>"))
        assertTrue(gpx.contains("<speed>24.20</speed>"))
        assertTrue(gpx.trimEnd().endsWith("</gpx>"))
    }
}
