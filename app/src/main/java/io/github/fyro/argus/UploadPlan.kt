package io.github.fyro.argus

/**
 * Choisit les fichiers à envoyer au PC : les clips protégés (et leur trace GPS)
 * pas encore envoyés, du plus ancien au plus récent.
 */
object UploadPlan {

    private val CLIP = Regex("""DC_[0-9_]+\.(mp4|gpx)""")

    data class Local(val name: String, val size: Long)

    fun select(files: List<Local>, alreadySent: Set<String>): List<Local> =
        files
            .filter { CLIP.matches(it.name) && it.size > 0 && it.name !in alreadySent }
            .sortedWith(compareBy({ it.name.substringBeforeLast('.') }, { if (it.name.endsWith(".mp4")) 0 else 1 }))

    /** Nom temporaire pendant l'envoi : un fichier coupé en route ne passe jamais pour complet. */
    fun partName(name: String) = "$name.part"
}
