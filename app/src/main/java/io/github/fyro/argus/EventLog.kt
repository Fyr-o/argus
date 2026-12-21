package io.github.fyro.argus

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Journal de bord : une ligne datée par événement (démarrage, arrêt, choc,
 * plantage, relance…), pour comprendre après coup ce qui s'est passé en route.
 * Le fichier est raccourci de moitié quand il dépasse [maxBytes].
 */
class EventLog(
    private val file: File,
    private val maxBytes: Long = 256L * 1024,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val format = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.FRANCE)

    @Synchronized
    fun write(event: String, error: Throwable? = null) {
        val sb = StringBuilder()
        sb.append(format.format(Date(clock()))).append("  ").append(event).append('\n')
        if (error != null) {
            sb.append("    ").append(error.javaClass.simpleName)
            error.message?.let { sb.append(" : ").append(it) }
            sb.append('\n')
            error.stackTrace.take(STACK_LINES).forEach { sb.append("      at ").append(it).append('\n') }
        }
        try {
            file.parentFile?.mkdirs()
            if (file.length() > maxBytes) trim()
            file.appendText(sb.toString())
        } catch (_: Exception) {
            // Le journal ne doit jamais faire planter l'enregistrement.
        }
    }

    /** Les [n] dernières lignes, la plus récente en dernier. */
    @Synchronized
    fun tail(n: Int): List<String> {
        if (!file.exists()) return emptyList()
        return try {
            file.readLines().takeLast(n)
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun clear() {
        file.delete()
    }

    private fun trim() {
        val text = file.readText()
        val cut = text.indexOf('\n', text.length / 2)
        file.writeText(if (cut < 0) "" else text.substring(cut + 1))
    }

    companion object {
        private const val STACK_LINES = 6
    }
}
