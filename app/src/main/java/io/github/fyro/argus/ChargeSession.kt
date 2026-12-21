package io.github.fyro.argus

/**
 * Reconnaît un nouveau branchement sur Android 8 et plus, où l'appli n'est plus
 * prévenue quand on branche le téléphone.
 *
 * Une tâche planifiée « pendant la charge » tourne toutes les 30 secondes environ
 * tant que le téléphone charge, et jamais quand il est débranché. Un long silence
 * entre deux passages veut donc dire que le téléphone a été débranché puis rebranché.
 */
object ChargeSession {

    /** Au-delà de ce silence, on considère que c'est un nouveau branchement. */
    const val GAP_MS = 3 * 60_000L

    /** [lastSeen] vaut 0 si la tâche n'a jamais vu le téléphone en charge. */
    fun isNewSession(now: Long, lastSeen: Long, gapMs: Long = GAP_MS): Boolean =
        lastSeen <= 0L || now - lastSeen > gapMs || now < lastSeen
}
