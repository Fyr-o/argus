package io.github.fyro.dashcam

import kotlin.math.sqrt

/**
 * Repère un choc à partir de l'accéléromètre.
 *
 * La gravité est estimée par un filtre passe-bas, puis retirée de chaque mesure.
 * Il reste l'accélération due aux mouvements de la voiture : si elle dépasse
 * [thresholdG], c'est un choc. Après un choc, on attend [cooldownMs] avant d'en
 * signaler un autre, pour ne pas compter plusieurs fois le même.
 */
class ShockDetector(
    var thresholdG: Float,
    private val cooldownMs: Long = 5_000,
    private val alpha: Float = 0.9f,
) {
    private var gx = 0f
    private var gy = 0f
    private var gz = 0f
    private var initialized = false
    private var lastShockAt: Long? = null

    /** Dernière accélération mesurée hors gravité, en g. */
    var lastLinearG = 0f
        private set

    /**
     * @param x,y,z mesure de l'accéléromètre en m/s²
     * @param timeMs horloge monotone en millisecondes
     * @return vrai si cette mesure déclenche un choc
     */
    fun onSample(x: Float, y: Float, z: Float, timeMs: Long): Boolean {
        if (!initialized) {
            gx = x; gy = y; gz = z
            initialized = true
            return false
        }
        val lx = x - gx
        val ly = y - gy
        val lz = z - gz
        gx = alpha * gx + (1 - alpha) * x
        gy = alpha * gy + (1 - alpha) * y
        gz = alpha * gz + (1 - alpha) * z

        lastLinearG = sqrt(lx * lx + ly * ly + lz * lz) / STANDARD_GRAVITY
        if (lastLinearG < thresholdG) return false
        val last = lastShockAt
        if (last != null && timeMs - last < cooldownMs) return false
        lastShockAt = timeMs
        return true
    }

    fun reset() {
        initialized = false
        lastShockAt = null
    }

    companion object {
        const val STANDARD_GRAVITY = 9.80665f
    }
}
