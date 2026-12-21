package io.github.fyro.argus

/**
 * Dossier partagé Windows où envoyer les clips, saisi comme dans l'explorateur :
 * `\\NOM-DU-PC\Argus`, `\\192.168.1.20\Argus\Voiture`, ou `smb://NOM-DU-PC/Argus`.
 */
data class SmbTarget(val host: String, val share: String, val folder: String) {

    /** Adresse au format attendu par la bibliothèque SMB, toujours terminée par « / ». */
    val url: String
        get() = buildString {
            append("smb://").append(host).append('/').append(share).append('/')
            if (folder.isNotEmpty()) append(folder).append('/')
        }

    /** Forme lisible, comme dans l'explorateur Windows. */
    val display: String
        get() = "\\\\" + listOf(host, share, folder).filter { it.isNotEmpty() }.joinToString("\\").replace('/', '\\')

    companion object {
        fun parse(input: String?): SmbTarget? {
            if (input.isNullOrBlank()) return null
            var s = input.trim().replace('\\', '/')
            if (s.startsWith("smb:", ignoreCase = true)) s = s.substring(4)
            val parts = s.split('/').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size < 2) return null
            if (parts.any { it == "." || it == ".." }) return null
            val host = parts[0]
            if (host.any { it.isWhitespace() || it == '@' || it == ':' }) return null
            return SmbTarget(host, parts[1], parts.drop(2).joinToString("/"))
        }
    }
}
