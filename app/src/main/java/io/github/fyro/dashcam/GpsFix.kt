package io.github.fyro.dashcam

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Une position GPS reçue du téléphone. */
data class GpsFix(
    val timeMillis: Long,
    val latitude: Double,
    val longitude: Double,
    /** Vitesse en m/s, ou null si le GPS ne la donne pas. */
    val speedMps: Float?,
    val altitudeM: Double?,
) {
    val speedKmh: Int? get() = speedMps?.let { (it * 3.6f).roundToInt() }
}

/** Textes de l'incrustation, calculés hors de tout dessin pour pouvoir les tester. */
object OverlayText {

    private val DATE = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.FRANCE)
    }

    /** Au-delà de ce délai sans nouvelle position, on considère le GPS perdu. */
    const val STALE_AFTER_MS = 10_000L

    fun lines(nowMillis: Long, fix: GpsFix?): List<String> {
        val date = DATE.get()!!.format(Date(nowMillis))
        if (fix == null || nowMillis - fix.timeMillis > STALE_AFTER_MS) {
            return listOf(date, "GPS : recherche…")
        }
        val speed = fix.speedKmh?.let { "$it km/h" } ?: "-- km/h"
        return listOf(date, speed, coordinates(fix.latitude, fix.longitude))
    }

    fun coordinates(lat: Double, lon: Double): String {
        val ns = if (lat >= 0) "N" else "S"
        val ew = if (lon >= 0) "E" else "O"
        return String.format(Locale.US, "%.5f %s · %.5f %s", abs(lat), ns, abs(lon), ew)
    }
}
