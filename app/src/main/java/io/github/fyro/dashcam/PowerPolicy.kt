package io.github.fyro.dashcam

/**
 * Règles de sécurité sur la chaleur et la batterie, tirées du cahier des charges :
 * alerte vers 45 °C, arrêt vers 55 °C, arrêt propre si la batterie se vide
 * alors que le téléphone n'est pas branché.
 */
object PowerPolicy {
    const val WARM_C = 45f
    const val CRITICAL_C = 55f
    const val MIN_BATTERY_PERCENT = 10

    enum class Verdict { OK, WARM, STOP_OVERHEAT, STOP_LOW_BATTERY }

    fun evaluate(temperatureC: Float?, batteryPercent: Int?, pluggedIn: Boolean): Verdict = when {
        temperatureC != null && temperatureC >= CRITICAL_C -> Verdict.STOP_OVERHEAT
        !pluggedIn && batteryPercent != null && batteryPercent <= MIN_BATTERY_PERCENT ->
            Verdict.STOP_LOW_BATTERY
        temperatureC != null && temperatureC >= WARM_C -> Verdict.WARM
        else -> Verdict.OK
    }
}
