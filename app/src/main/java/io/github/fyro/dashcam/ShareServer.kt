package io.github.fyro.dashcam

import fi.iki.elonen.NanoHTTPD
import java.io.File
import java.io.FileInputStream

/**
 * Petit serveur web local pour copier les clips sur un ordinateur du même Wi-Fi.
 * Il ne tourne que tant que l'écran « Copier par Wi-Fi » est ouvert, et chaque
 * adresse contient une clé tirée au hasard.
 */
class ShareServer(port: Int, private val storage: LoopStorage, private val key: String) : NanoHTTPD(port) {

    override fun serve(session: IHTTPSession): Response {
        if (session.parameters["k"]?.firstOrNull() != key) {
            return newFixedLengthResponse(Response.Status.FORBIDDEN, MIME_PLAINTEXT, "Clé absente ou fausse.")
        }
        val uri = session.uri
        if (uri == "/" || uri.isEmpty()) {
            val page = SharePage.html(
                storage.lockedSegments().reversed(), storage.loopSegments().reversed(), key,
            )
            return newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", page)
        }
        val parts = uri.trim('/').split('/')
        if (parts.size == 3 && parts[0] == "f" && SharePage.isSafeName(parts[2])) {
            val dir = when (parts[1]) {
                "proteges" -> storage.lockedDir
                "boucle" -> storage.loopDir
                else -> null
            }
            val file = dir?.let { File(it, parts[2]) }
            if (file != null && file.isFile) {
                val mime = if (file.name.endsWith(".mp4")) "video/mp4" else "application/gpx+xml"
                val res = newFixedLengthResponse(Response.Status.OK, mime, FileInputStream(file), file.length())
                res.addHeader("Content-Disposition", "attachment; filename=\"${file.name}\"")
                return res
            }
        }
        return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Introuvable.")
    }
}
