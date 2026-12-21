package io.github.fyro.dashcam

import java.io.Closeable
import java.io.Writer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Écrit la trace GPS d'un segment au format GPX, lisible par Google Earth,
 * GPXSee, OpenStreetMap, etc.
 *
 * Chaque point est écrit et vidé tout de suite : si le téléphone s'éteint
 * brutalement, la trace reste lisible jusqu'au dernier point (il manque juste
 * la fermeture, que la plupart des lecteurs tolèrent).
 */
class GpxWriter(private val out: Writer, name: String) : Closeable {

    private val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    private var closed = false

    init {
        out.write(
            """<?xml version="1.0" encoding="UTF-8"?>
<gpx version="1.1" creator="Dash cam" xmlns="http://www.topografix.com/GPX/1/1">
<trk><name>${escape(name)}</name><trkseg>
""",
        )
        out.flush()
    }

    fun add(fix: GpsFix) {
        if (closed) return
        val sb = StringBuilder()
        sb.append(String.format(Locale.US, "<trkpt lat=\"%.6f\" lon=\"%.6f\">", fix.latitude, fix.longitude))
        fix.altitudeM?.let { sb.append(String.format(Locale.US, "<ele>%.1f</ele>", it)) }
        sb.append("<time>").append(iso.format(Date(fix.timeMillis))).append("</time>")
        fix.speedMps?.let {
            sb.append(String.format(Locale.US, "<extensions><speed>%.2f</speed></extensions>", it))
        }
        sb.append("</trkpt>\n")
        out.write(sb.toString())
        out.flush()
    }

    override fun close() {
        if (closed) return
        closed = true
        out.write("</trkseg></trk>\n</gpx>\n")
        out.close()
    }

    private fun escape(s: String) =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
