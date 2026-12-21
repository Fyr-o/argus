package io.github.fyro.argus

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Envoi des clips protégés vers le PC, seulement en Wi-Fi (réseau non facturé) :
 * en pratique, quand la voiture est garée à la maison.
 */
class PcUploadWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val settings = DashcamSettings(applicationContext)
        if (!settings.pcUpload) return Result.success()
        val report = PcUploader(applicationContext).run()
        val now = SimpleDateFormat("dd/MM à HH:mm", Locale.FRANCE).format(Date())
        val status = if (report.error == null) {
            applicationContext.resources.getQuantityString(R.plurals.pc_status_ok, report.sent, now, report.sent)
        } else {
            applicationContext.getString(R.string.pc_status_error, now, report.error)
        }
        settings.pcLastStatus = status
        if (report.sent > 0) notifySent(report.sent)
        // Une erreur réseau se retente plus tard ; une erreur de réglage attend l'utilisateur.
        return if (report.error != null && runAttemptCount < 3) Result.retry() else Result.success()
    }

    private fun notifySent(count: Int) {
        val ctx = applicationContext
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, ctx.getString(R.string.pc_channel), NotificationManager.IMPORTANCE_LOW),
            )
        }
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(ctx.getString(R.string.app_name))
            .setContentText(ctx.resources.getQuantityString(R.plurals.pc_notif_sent, count, count))
            .setAutoCancel(true)
            .build()
        try {
            nm.notify(NOTIFICATION_ID, n)
        } catch (_: SecurityException) {
        }
    }

    companion object {
        private const val CHANNEL_ID = "pc_upload"
        private const val NOTIFICATION_ID = 3
        private const val NOW = "pc_upload_now"
        private const val PERIODIC = "pc_upload_periodic"

        private val wifi = Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build()

        /** Envoi dès que le Wi-Fi est là (après une protection, à l'arrêt, ou à la demande). */
        fun enqueue(context: Context) {
            if (!DashcamSettings(context).pcUpload) return
            val request = OneTimeWorkRequestBuilder<PcUploadWorker>()
                .setConstraints(wifi)
                .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }

        /** Filet de sécurité : un passage par heure quand le Wi-Fi est là. */
        fun schedule(context: Context) {
            val wm = WorkManager.getInstance(context)
            if (!DashcamSettings(context).pcUpload) {
                wm.cancelUniqueWork(PERIODIC)
                return
            }
            val request = PeriodicWorkRequestBuilder<PcUploadWorker>(1, TimeUnit.HOURS)
                .setConstraints(wifi)
                .build()
            wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
