package io.github.fyro.dashcam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TripTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun fix(t: Long, lat: Double, lon: Double, kmh: Int? = null) =
        GpsFix(t, lat, lon, kmh?.let { it / 3.6f }, null)

    @Test
    fun `distance Paris - Versailles à vol d'oiseau`() {
        val d = TripTracker.haversineM(48.8566, 2.3522, 48.8049, 2.1204)
        assertEquals(17_800.0, d, 300.0)
    }

    @Test
    fun `cumule la distance et la vitesse max`() {
        val t = TripTracker(0)
        // 0,001° de latitude ≈ 111 m, toutes les 5 s ≈ 80 km/h
        for (i in 0..10) t.add(fix(i * 5_000L, 48.0 + i * 0.001, 2.0, 70 + i))
        val trip = t.finish(50_000)
        assertEquals(1112.0, trip.distanceM, 10.0)
        assertEquals(80, trip.maxKmh)
        assertEquals(80.0, trip.averageKmh.toDouble(), 2.0)
    }

    @Test
    fun `ignore un saut du GPS et la dérive à l'arrêt`() {
        val t = TripTracker(0)
        t.add(fix(0, 48.0, 2.0))
        t.add(fix(1_000, 48.1, 2.0)) // 11 km en 1 s : impossible
        t.add(fix(2_000, 48.00002, 2.0)) // 2 m : dérive
        t.add(fix(3_000, 48.00001, 2.00001))
        assertEquals(0.0, t.distanceM, 0.01)
    }

    @Test
    fun `carnet de trajets relu à l'identique`() {
        val log = TripLog(File(tmp.root, "trips.txt"))
        val trip = Trip(1_000, 61_000, 1234.5, 92)
        log.append(trip)
        log.append(trip.copy(startMillis = 2_000))
        assertEquals(listOf(trip, trip.copy(startMillis = 2_000)), log.all())
        assertNull(Trip.fromLine("abc"))
    }

    @Test
    fun libellés() {
        assertEquals("850 m", Trip.distanceLabel(850.0))
        assertEquals("12,4 km", Trip.distanceLabel(12_400.0))
        assertEquals("18 min", Trip.durationLabel(18 * 60_000L))
        assertEquals("1 h 05", Trip.durationLabel(65 * 60_000L))
    }
}
