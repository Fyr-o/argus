package io.github.fyro.argus

/**
 * Décide quand relancer la caméra après un plantage : vite la première fois,
 * puis de plus en plus espacé, et abandon après trop d'échecs d'affilée.
 * Un segment enregistré normalement remet le compteur à zéro.
 */
class RecoveryPolicy(
    private val delaysMs: LongArray = longArrayOf(2_000, 5_000, 10_000, 30_000, 60_000),
    val maxAttempts: Int = 10,
) {
    var attempts = 0
        private set

    /** Délai avant la prochaine tentative, ou null s'il faut abandonner. */
    fun nextDelayMs(): Long? {
        if (attempts >= maxAttempts) return null
        val delay = delaysMs[minOf(attempts, delaysMs.size - 1)]
        attempts++
        return delay
    }

    /** Un segment s'est terminé sans erreur : la caméra est de nouveau saine. */
    fun onHealthy() {
        attempts = 0
    }
}
