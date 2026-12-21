package io.github.fyro.argus

import android.content.Context
import android.os.Environment
import androidx.camera.video.Quality
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import java.io.File

/** Lecture des réglages choisis dans l'écran Réglages. */
class DashcamSettings(private val context: Context) {

    private val prefs = PreferenceManager.getDefaultSharedPreferences(context)

    val segmentMillis: Long
        get() = (prefs.getString(KEY_SEGMENT_MINUTES, "2")?.toLongOrNull() ?: 2L) * 60_000L

    val maxLoopBytes: Long
        get() = (prefs.getString(KEY_MAX_LOOP_GB, "6")?.toLongOrNull() ?: 6L) * GB

    val quality: Quality
        get() = when (prefs.getString(KEY_QUALITY, "FHD")) {
            "HD" -> Quality.HD
            "SD" -> Quality.SD
            else -> Quality.FHD
        }

    val audioEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUDIO, true)

    val shockThresholdG: Float
        get() = prefs.getString(KEY_SHOCK_G, "2.0")?.toFloatOrNull() ?: 2.0f

    val overlayEnabled: Boolean
        get() = prefs.getBoolean(KEY_OVERLAY, true)

    val autoStart: Boolean
        get() = prefs.getBoolean(KEY_AUTO_START, true)

    /** Délai avant l'arrêt après débranchement, en ms ; 0 = ne jamais arrêter seul. */
    val autoStopDelayMillis: Long
        get() = (prefs.getString(KEY_AUTO_STOP_MINUTES, "3")?.toLongOrNull() ?: 3L) * 60_000L

    /**
     * Vrai tant que l'utilisateur veut filmer : si Android tue l'appli en route,
     * le service relancé reprend l'enregistrement.
     */
    var recordingWanted: Boolean
        get() = prefs.getBoolean(KEY_RECORDING_WANTED, false)
        set(value) = prefs.edit().putBoolean(KEY_RECORDING_WANTED, value).apply()

    // ---- Envoi vers le PC ----
    val pcUpload: Boolean get() = prefs.getBoolean(KEY_PC_UPLOAD, false)
    val pcAddress: String get() = prefs.getString(KEY_PC_ADDRESS, "") ?: ""
    val pcUser: String get() = prefs.getString(KEY_PC_USER, "") ?: ""
    val pcPassword: String get() = prefs.getString(KEY_PC_PASSWORD, "") ?: ""
    var pcLastStatus: String
        get() = prefs.getString(KEY_PC_STATUS, "") ?: ""
        set(value) = prefs.edit().putString(KEY_PC_STATUS, value).apply()

    val useSdCard: Boolean
        get() = prefs.getBoolean(KEY_USE_SD, true)

    /**
     * Dossier racine des vidéos : la carte microSD si elle est présente et choisie,
     * sinon la mémoire interne. Dans les deux cas c'est le dossier propre à l'appli,
     * qui ne demande aucune permission de stockage.
     */
    fun storageRoot(): File {
        val dirs = ContextCompat.getExternalFilesDirs(context, Environment.DIRECTORY_MOVIES)
        val sd = dirs.getOrNull(1)
        if (useSdCard && sd != null &&
            Environment.getExternalStorageState(sd) == Environment.MEDIA_MOUNTED
        ) return sd
        return dirs.firstOrNull() ?: File(context.filesDir, "videos")
    }

    companion object {
        const val KEY_SEGMENT_MINUTES = "segment_minutes"
        const val KEY_MAX_LOOP_GB = "max_loop_gb"
        const val KEY_QUALITY = "quality"
        const val KEY_AUDIO = "audio"
        const val KEY_SHOCK_G = "shock_threshold_g"
        const val KEY_USE_SD = "use_sd_card"
        const val KEY_OVERLAY = "overlay"
        const val KEY_AUTO_START = "auto_start"
        const val KEY_AUTO_STOP_MINUTES = "auto_stop_minutes"
        const val KEY_RECORDING_WANTED = "recording_wanted"
        const val KEY_JOURNAL = "journal"
        const val KEY_PC_UPLOAD = "pc_upload"
        const val KEY_PC_ADDRESS = "pc_address"
        const val KEY_PC_USER = "pc_user"
        const val KEY_PC_PASSWORD = "pc_password"
        const val KEY_PC_STATUS = "pc_status"
        const val KEY_PC_TEST = "pc_test"

        /** Espace libre minimal à laisser sur le support, en plus du plafond de boucle. */
        const val MIN_FREE_BYTES = 500L * 1024 * 1024
        private const val GB = 1024L * 1024 * 1024
    }
}
