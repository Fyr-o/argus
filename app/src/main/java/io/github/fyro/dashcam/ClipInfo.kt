package io.github.fyro.dashcam

import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

/** Un clip vidéo de la boucle ou des clips protégés. */
data class ClipInfo(
    val file: File,
    val locked: Boolean,
) {
    val track: File get() = File(file.path.removeSuffix(".mp4") + ".gpx")

    /** « 21/12/2026 à 12:07 », tiré du nom du fichier. */
    val label: String get() = labelFor(file.name)

    companion object {
        private val NAME = Regex("""DC_(\d{8}_\d{6}).*\.mp4""")

        fun labelFor(name: String): String {
            val stamp = NAME.matchEntire(name)?.groupValues?.get(1) ?: return name
            val parse = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
            val show = SimpleDateFormat("dd/MM/yyyy 'à' HH:mm", Locale.FRANCE)
            return try {
                show.format(parse.parse(stamp)!!)
            } catch (e: Exception) {
                name
            }
        }

        fun sizeLabel(bytes: Long): String = when {
            bytes >= 1024L * 1024 * 1024 -> String.format(Locale.FRANCE, "%.1f Go", bytes / (1024.0 * 1024 * 1024))
            bytes >= 1024L * 1024 -> String.format(Locale.FRANCE, "%.0f Mo", bytes / (1024.0 * 1024))
            else -> String.format(Locale.FRANCE, "%.0f ko", bytes / 1024.0)
        }

        fun durationLabel(millis: Long): String {
            val s = millis / 1000
            return String.format(Locale.FRANCE, "%d:%02d", s / 60, s % 60)
        }

        private val TRKPT = Regex("""<trkpt lat="(-?[\d.]+)" lon="(-?[\d.]+)"""")

        /** Première position de la trace GPX, pour ouvrir la carte au bon endroit. */
        fun firstPoint(gpx: String): Pair<Double, Double>? =
            TRKPT.find(gpx)?.let { it.groupValues[1].toDouble() to it.groupValues[2].toDouble() }
    }
}
