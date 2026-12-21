package io.github.fyro.argus

import android.app.Application
import android.content.Context
import java.io.File

/** Point d'entrée de l'appli : ouvre le journal et y note les plantages. */
class ArgusApp : Application() {

    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            journal(this).write("Plantage de l'appli", error)
            previous?.uncaughtException(thread, error)
        }
        try {
            PcUploadWorker.schedule(this)
        } catch (e: Exception) {
            journal(this).write("Planification de l'envoi vers le PC", e)
        }
    }

    companion object {
        @Volatile private var log: EventLog? = null

        fun journal(context: Context): EventLog =
            log ?: synchronized(this) {
                log ?: EventLog(File(context.applicationContext.filesDir, "journal.txt")).also { log = it }
            }
    }
}
