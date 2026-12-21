package io.github.fyro.dashcam

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper

/** Suit la position GPS pendant l'enregistrement. */
class LocationTracker(
    context: Context,
    private val onFix: (GpsFix) -> Unit,
) : LocationListener {

    private val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private var running = false

    @Volatile
    var lastFix: GpsFix? = null
        private set

    /** Nécessite la permission de localisation précise, vérifiée par l'appelant. */
    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running) return true
        if (!manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) return false
        manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000L, 0f, this, Looper.getMainLooper())
        running = true
        return true
    }

    fun stop() {
        if (!running) return
        manager.removeUpdates(this)
        running = false
    }

    override fun onLocationChanged(location: Location) {
        val fix = GpsFix(
            timeMillis = System.currentTimeMillis(),
            latitude = location.latitude,
            longitude = location.longitude,
            speedMps = if (location.hasSpeed()) location.speed else null,
            altitudeM = if (location.hasAltitude()) location.altitude else null,
        )
        lastFix = fix
        onFix(fix)
    }

    @Deprecated("Requis avant Android 10")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    override fun onProviderEnabled(provider: String) = Unit
    override fun onProviderDisabled(provider: String) = Unit
}
