package io.github.fyro.argus

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * Lance l'enregistrement quand le téléphone est branché (allume-cigare = contact mis),
 * ou au redémarrage du téléphone s'il est déjà branché.
 *
 * Android 8 et plus ne livrent plus « branché » aux applis fermées : là, c'est
 * [AutoLaunch] qui prend le relais, et ce récepteur ne fait que replanifier sa
 * tâche au redémarrage. Sur le J5 (Android 6 ou 7), tout passe par ici.
 */
class AutoStartReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val settings = DashcamSettings(context)
        if (!settings.autoStart) return
        if (AutoLaunch.needed) {
            AutoLaunch.schedule(context)
            return
        }
        if (DashcamState.status.value.recording) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val start = when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> true
            Intent.ACTION_BOOT_COMPLETED, ACTION_QUICKBOOT -> isPluggedIn(context)
            else -> false
        }
        if (!start) return
        Log.i("DashcamAutoStart", "Démarrage automatique (${intent.action})")
        try {
            ContextCompat.startForegroundService(
                context, RecordingService.intent(context, RecordingService.ACTION_START),
            )
        } catch (e: Exception) {
            // Android 12+ peut refuser un démarrage depuis l'arrière-plan.
            Log.w("DashcamAutoStart", "Démarrage refusé par le système", e)
        }
    }

    companion object {
        /** Redémarrage rapide propre à certains Samsung et HTC. */
        const val ACTION_QUICKBOOT = "android.intent.action.QUICKBOOT_POWERON"

        fun isPluggedIn(context: Context): Boolean {
            val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            return (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        }
    }
}
