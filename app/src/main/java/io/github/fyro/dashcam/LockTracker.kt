package io.github.fyro.dashcam

/**
 * Décide quels segments protéger après un choc ou un appui sur « Protéger ».
 *
 * Le cahier des charges demande de garder le segment précédent, le segment en cours
 * et le suivant. Le précédent est déjà fermé : le service le déplace tout de suite.
 * Les deux autres sont protégés au moment où ils se ferment.
 */
class LockTracker {
    private var segmentsToLock = 0

    /** À appeler au moment du choc ou de l'appui, pendant un enregistrement. */
    fun onLockRequested() {
        segmentsToLock = 2
    }

    /** À appeler quand un segment se ferme : vrai s'il faut le protéger. */
    fun shouldLockFinalizedSegment(): Boolean {
        if (segmentsToLock <= 0) return false
        segmentsToLock--
        return true
    }

    fun reset() {
        segmentsToLock = 0
    }

    val isLocking: Boolean get() = segmentsToLock > 0
}
