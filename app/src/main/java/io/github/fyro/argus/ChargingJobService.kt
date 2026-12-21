package io.github.fyro.argus

import android.app.job.JobParameters
import android.app.job.JobService
import android.util.Log
import androidx.annotation.RequiresApi

/** Tâche planifiée qui tourne pendant la charge (Android 8 et plus). */
@RequiresApi(26)
class ChargingJobService : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        try {
            AutoLaunch.onChargingPass(this)
        } catch (e: Exception) {
            Log.w("DashcamAutoLaunch", "Passage de la tâche de charge", e)
        }
        if (DashcamSettings(this).autoStart) AutoLaunch.scheduleNext(this, params.jobId)
        return false
    }

    override fun onStopJob(params: JobParameters): Boolean = true
}
