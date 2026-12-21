package io.github.fyro.argus

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager

/**
 * Démarrage automatique au branchement pour Android 8 et plus.
 *
 * Une tâche planifiée « pendant la charge » repère chaque nouveau branchement
 * (voir [ChargeSession]) et ouvre l'écran principal, qui lance l'enregistrement.
 * Ouvrir un écran depuis l'arrière-plan demande la permission « Afficher par-dessus
 * les autres applis » ; sans elle, une notification propose de toucher pour filmer.
 */
object AutoLaunch {

    private const val TAG = "DashcamAutoLaunch"
    private const val JOB_A = 4201
    private const val JOB_B = 4202
    private const val KEY_LAST_CHARGING = "auto_launch_last_charging"
    private const val CHANNEL_ID = "auto_start"
    private const val NOTIFICATION_ID = 2
    private const val PASS_DELAY_MS = 30_000L

    /** Android 6 et 7 utilisent encore le simple signal « branché ». */
    val needed: Boolean get() = Build.VERSION.SDK_INT >= 26

    fun canOpenFromBackground(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun permissionIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))

    /**
     * Prépare la tâche. À la première planification on note « vu en charge maintenant »,
     * pour ne pas ouvrir l'appli juste parce qu'on vient de l'installer sur le chargeur.
     */
    fun schedule(context: Context) {
        if (!needed) return
        if (!DashcamSettings(context).autoStart) {
            cancel(context)
            return
        }
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        if (scheduler.allPendingJobs.any { it.id == JOB_A || it.id == JOB_B }) return
        if (AutoStartReceiver.isPluggedIn(context)) markCharging(context, System.currentTimeMillis())
        scheduleNext(context, JOB_A, delayMs = 0)
    }

    fun cancel(context: Context) {
        if (!needed) return
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        scheduler.cancel(JOB_A)
        scheduler.cancel(JOB_B)
    }

    /** Une tâche ne peut pas se replanifier sous son propre numéro : on alterne. */
    @RequiresApi(26)
    fun scheduleNext(context: Context, currentJobId: Int, delayMs: Long = PASS_DELAY_MS) {
        val id = if (currentJobId == JOB_A && delayMs > 0) JOB_B else JOB_A
        val job = JobInfo.Builder(id, ComponentName(context, ChargingJobService::class.java))
            .setRequiresCharging(true)
            .setMinimumLatency(delayMs)
            .setPersisted(true)
            .build()
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        if (scheduler.schedule(job) != JobScheduler.RESULT_SUCCESS) Log.w(TAG, "Planification refusée")
    }

    /** Appelé à chaque passage de la tâche, donc seulement pendant la charge. */
    fun onChargingPass(context: Context) {
        val now = System.currentTimeMillis()
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val lastSeen = prefs.getLong(KEY_LAST_CHARGING, 0L)
        markCharging(context, now)
        if (!ChargeSession.isNewSession(now, lastSeen)) return
        if (!DashcamSettings(context).autoStart) return
        if (DashcamState.status.value.recording) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) return
        Log.i(TAG, "Nouveau branchement : ouverture d'Argus")
        ArgusApp.journal(context).write(
            if (canOpenFromBackground(context)) "Branchement détecté : ouverture d'Argus"
            else "Branchement détecté : notification « touche pour filmer » (autorisation manquante)",
        )
        launch(context)
    }

    private fun markCharging(context: Context, now: Long) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putLong(KEY_LAST_CHARGING, now)
            .apply()
    }

    private fun launch(context: Context) {
        val open = Intent(context, MainActivity::class.java)
            .setAction(MainActivity.ACTION_AUTO_START)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (canOpenFromBackground(context)) {
            try {
                context.startActivity(open)
                return
            } catch (e: Exception) {
                Log.w(TAG, "Ouverture refusée, notification à la place", e)
            }
        }
        notifyTapToRecord(context, open)
    }

    private fun notifyTapToRecord(context: Context, open: Intent) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID, context.getString(R.string.channel_auto_start), NotificationManager.IMPORTANCE_HIGH,
                ),
            )
        }
        val pending = PendingIntent.getActivity(
            context, 3, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.auto_start_notif_title))
            .setContentText(context.getString(R.string.auto_start_notif_text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        try {
            nm.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Notifications refusées", e)
        }
    }

    fun clearNotification(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }
}
