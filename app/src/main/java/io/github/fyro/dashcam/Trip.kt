package io.github.fyro.dashcam

import java.io.File
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Un trajet terminé. */
data class Trip(
    val startMillis: Long,
    val endMillis: Long,
    val distanceM: Double,
    val maxKmh: Int,
) {
    val durationMillis: Long get() = (endMillis - startMillis).coerceAtLeast(0)

    /** Vitesse moyenne en km/h sur la durée totale (arrêts compris). */
    val averageKmh: Int
        get() = if (durationMillis <= 0) 0 else (distanceM / 1000.0 / (durationMillis / 3_600_000.0)).roundToInt()

    fun toLine() = String.format(Locale.US, "%d;%d;%.1f;%d", startMillis, endMillis, distanceM, maxKmh)

    companion object {
        fun fromLine(line: String): Trip? {
            val p = line.trim().split(';')
            if (p.size != 4) return null
            return try {
                Trip(p[0].toLong(), p[1].toLong(), p[2].toDouble(), p[3].toInt())
            } catch (e: NumberFormatException) {
                null
            }
        }

        fun distanceLabel(m: Double): String =
            if (m < 1000) "${m.roundToInt()} m" else String.format(Locale.FRANCE, "%.1f km", m / 1000)

        fun durationLabel(ms: Long): String {
            val min = ms / 60_000
            return if (min < 60) "$min min" else String.format(Locale.FRANCE, "%d h %02d", min / 60, min % 60)
        }
    }
}

/**
 * Calcule le trajet en cours à partir des positions GPS.
 *
 * Les sauts impossibles (plus de 250 km/h entre deux points) sont ignorés,
 * pour ne pas gonfler la distance quand le GPS dérive. À l'arrêt, les petits
 * déplacements (moins de 5 m) ne comptent pas non plus.
 */
class TripTracker(private val startMillis: Long) {
    private var last: GpsFix? = null
    var distanceM = 0.0
        private set
    var maxKmh = 0
        private set

    fun add(fix: GpsFix) {
        fix.speedKmh?.let { if (it in 0..MAX_KMH) maxKmh = maxOf(maxKmh, it) }
        val prev = last
        if (prev == null) {
            last = fix
            return
        }
        val d = haversineM(prev.latitude, prev.longitude, fix.latitude, fix.longitude)
        val dt = (fix.timeMillis - prev.timeMillis) / 1000.0
        if (dt <= 0) return
        if (d / dt * 3.6 > MAX_KMH) return // saut du GPS : on garde l'ancien point
        if (d < MIN_STEP_M) return // on attend d'avoir vraiment bougé
        distanceM += d
        last = fix
    }

    fun finish(endMillis: Long) = Trip(startMillis, endMillis, distanceM, maxKmh)

    companion object {
        const val MAX_KMH = 250
        const val MIN_STEP_M = 5.0

        /** En dessous, ce n'est pas un trajet (essai, téléphone branché à l'arrêt). */
        const val MIN_TRIP_M = 200.0

        fun haversineM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6_371_000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
            return 2 * r * asin(sqrt(a))
        }
    }
}

/** Carnet des trajets, une ligne par trajet, le plus récent en dernier. */
class TripLog(private val file: File) {

    fun all(): List<Trip> =
        if (!file.exists()) emptyList() else file.readLines().mapNotNull(Trip::fromLine)

    fun append(trip: Trip) {
        file.parentFile?.mkdirs()
        file.appendText(trip.toLine() + "\n")
    }

    fun clear() {
        file.delete()
    }
}
