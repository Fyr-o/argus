package io.github.fyro.dashcam

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Rangement des segments vidéo sur le disque.
 *
 * - [loopDir] contient la boucle : les segments les plus anciens y sont effacés.
 * - [lockedDir] contient les clips protégés, jamais effacés par la boucle.
 *
 * Les noms de fichier commencent par la date et l'heure, donc l'ordre alphabétique
 * est aussi l'ordre chronologique.
 */
class LoopStorage(root: File) {

    val loopDir = File(root, "boucle")
    val lockedDir = File(root, "proteges")

    init {
        loopDir.mkdirs()
        lockedDir.mkdirs()
    }

    fun newSegmentFile(timeMillis: Long): File {
        val name = "DC_" + FORMAT.get()!!.format(Date(timeMillis))
        var file = File(loopDir, "$name.mp4")
        var n = 1
        while (file.exists()) file = File(loopDir, "${name}_${n++}.mp4")
        return file
    }

    fun loopSegments(): List<File> = listVideos(loopDir)

    fun lockedSegments(): List<File> = listVideos(lockedDir)

    fun loopBytes(): Long = loopSegments().sumOf { it.length() }

    /**
     * Efface les segments non protégés les plus anciens tant que la boucle dépasse
     * [maxLoopBytes] ou que l'espace libre ([freeBytes]) est sous [minFreeBytes].
     * Le segment en cours d'écriture ([keep]) n'est jamais effacé.
     *
     * @return les fichiers effacés.
     */
    fun prune(
        maxLoopBytes: Long,
        minFreeBytes: Long,
        freeBytes: () -> Long,
        keep: File? = null,
    ): List<File> {
        val candidates = loopSegments().filter { it != keep }.toMutableList()
        var total = loopSegments().sumOf { it.length() }
        val deleted = mutableListOf<File>()
        while (candidates.isNotEmpty() && (total > maxLoopBytes || freeBytes() < minFreeBytes)) {
            val oldest = candidates.removeAt(0)
            val size = oldest.length()
            if (oldest.delete()) {
                total -= size
                deleted += oldest
                File(oldest.path.removeSuffix(".mp4") + ".gpx").delete()
            }
        }
        return deleted
    }

    /**
     * Déplace un segment de la boucle vers le dossier des clips protégés.
     * Renvoie le nouveau fichier, ou null si le segment n'est plus dans la boucle.
     */
    fun lock(file: File): File? {
        if (!file.exists() || file.parentFile != loopDir) return null
        val target = File(lockedDir, file.name)
        if (!file.renameTo(target)) return null
        val track = File(file.path.removeSuffix(".mp4") + ".gpx")
        if (track.exists()) track.renameTo(File(lockedDir, track.name))
        return target
    }

    /** Remet un clip protégé dans la boucle, où il finira effacé. */
    fun unlock(file: File): File? {
        if (!file.exists() || file.parentFile != lockedDir) return null
        val target = File(loopDir, file.name)
        if (!file.renameTo(target)) return null
        val track = File(file.path.removeSuffix(".mp4") + ".gpx")
        if (track.exists()) track.renameTo(File(loopDir, track.name))
        return target
    }

    /** Efface un clip et sa trace GPS. */
    fun delete(file: File): Boolean {
        File(file.path.removeSuffix(".mp4") + ".gpx").delete()
        return file.delete()
    }

    private fun listVideos(dir: File): List<File> =
        (dir.listFiles { f -> f.isFile && f.name.endsWith(".mp4") } ?: emptyArray())
            .sortedBy { it.name }

    companion object {
        private val FORMAT = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue() = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        }
    }
}
