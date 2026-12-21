package io.github.fyro.dashcam

/**
 * Décide quand baisser la qualité vidéo parce que le téléphone chauffe,
 * et quand la remonter.
 *
 * Au-delà de [PowerPolicy.WARM_C], on passe en 720p ; on ne revient à la qualité
 * choisie qu'une fois redescendu sous [COOL_C], pour éviter de changer à chaque
 * dixième de degré.
 */
class ThermalGovernor {
    var reduced = false
        private set

    /** @return vrai si l'état vient de changer (il faut alors rebrancher la caméra). */
    fun onTemperature(tempC: Float?): Boolean {
        if (tempC == null) return false
        if (!reduced && tempC >= PowerPolicy.WARM_C) {
            reduced = true
            return true
        }
        if (reduced && tempC < COOL_C) {
            reduced = false
            return true
        }
        return false
    }

    fun reset() {
        reduced = false
    }

    companion object {
        const val COOL_C = 40f
    }
}
