package io.github.fyro.dashcam

import java.io.File

/**
 * Page web servie à l'ordinateur pendant la copie par Wi-Fi.
 * Séparée du serveur pour pouvoir être testée.
 */
object SharePage {

    /** Seuls les noms produits par l'appli sont servis : pas de chemin, pas de « .. ». */
    private val SAFE_NAME = Regex("""DC_[0-9_]+\.(mp4|gpx)""")

    fun isSafeName(name: String) = SAFE_NAME.matches(name)

    fun html(locked: List<File>, loop: List<File>, key: String): String {
        val sb = StringBuilder()
        sb.append(
            """<!doctype html><html lang="fr"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Dash cam : clips</title>
<style>
body{font-family:system-ui,sans-serif;margin:0;padding:24px;background:#f5f5f5;color:#212121}
h1{margin:0 0 4px;font-size:24px}h2{margin:28px 0 8px;font-size:18px;color:#c62828}
p{margin:0 0 8px;color:#555}table{border-collapse:collapse;width:100%;max-width:900px;background:#fff}
td{padding:10px 12px;border-bottom:1px solid #e0e0e0}a{color:#c62828;font-weight:600}
</style></head><body>
<h1>Clips de la dash cam</h1>
<p>Clique sur un clip pour le télécharger. Garde l'écran « Copier par Wi-Fi » ouvert sur le téléphone pendant la copie.</p>
""",
        )
        section(sb, "Protégés", locked, "proteges", key)
        section(sb, "Boucle (effacés au fur et à mesure)", loop, "boucle", key)
        sb.append("</body></html>")
        return sb.toString()
    }

    private fun section(sb: StringBuilder, title: String, files: List<File>, dir: String, key: String) {
        sb.append("<h2>").append(title).append(" (").append(files.size).append(")</h2>")
        if (files.isEmpty()) {
            sb.append("<p>Aucun clip.</p>")
            return
        }
        sb.append("<table>")
        for (f in files) {
            val track = File(f.path.removeSuffix(".mp4") + ".gpx")
            sb.append("<tr><td>").append(ClipInfo.labelFor(f.name)).append("</td><td>")
                .append(ClipInfo.sizeLabel(f.length())).append("</td><td>")
                .append("<a href=\"/f/").append(dir).append('/').append(f.name).append("?k=").append(key)
                .append("\">Vidéo</a>")
            if (track.exists()) {
                sb.append(" · <a href=\"/f/").append(dir).append('/').append(track.name).append("?k=").append(key)
                    .append("\">Trace GPS</a>")
            }
            sb.append("</td></tr>")
        }
        sb.append("</table>")
    }

    fun ipToString(ip: Int): String =
        "${ip and 0xff}.${ip shr 8 and 0xff}.${ip shr 16 and 0xff}.${ip shr 24 and 0xff}"
}
