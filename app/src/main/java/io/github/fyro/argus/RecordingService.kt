package io.github.fyro.argus

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.view.Surface
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import java.io.File
import java.io.FileWriter

/**
 * Service au premier plan qui filme en boucle, même écran éteint.
 *
 * Il possède la caméra : l'écran principal ne fait que lui prêter une surface
 * d'aperçu quand il est visible.
 */
class RecordingService : LifecycleService(), SensorEventListener {

    inner class LocalBinder : Binder() {
        val service: RecordingService get() = this@RecordingService
    }

    private val binder = LocalBinder()
    private lateinit var settings: DashcamSettings
    private var storage: LoopStorage? = null

    // L'appli est verrouillée en paysage : la vidéo est donc tournée d'un quart de tour.
    private val preview = Preview.Builder().setTargetRotation(Surface.ROTATION_90).build()
    private var cameraProvider: ProcessCameraProvider? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null

    private var active = false
    private var stopping = false
    private var lastFinalized: File? = null
    private val lockTracker = LockTracker()
    private val thermal = ThermalGovernor()
    private var rebindPending = false
    private val shockDetector = ShockDetector(thresholdG = 2.0f)

    private var locationTracker: LocationTracker? = null
    private var gpx: GpxWriter? = null
    private var overlay: VideoOverlay? = null
    private var overlayFailed = false
    private var trip: TripTracker? = null

    private var sensorManager: SensorManager? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var batteryReceiverRegistered = false
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val autoStop = Runnable {
        Log.i(TAG, "Arrêt automatique après débranchement")
        ArgusApp.journal(this).write("Arrêt automatique après débranchement")
        stopRecording()
    }

    override fun onCreate() {
        super.onCreate()
        settings = DashcamSettings(this)
        createNotificationChannel()
    }

    override fun onBind(intent: Intent): IBinder {
        super.onBind(intent)
        return binder
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START -> startRecording()
            ACTION_STOP -> stopRecording()
            ACTION_LOCK -> requestLock(getString(R.string.lock_reason_manual))
            null -> {
                // Android relance le service après la mort de l'appli en route.
                if (settings.recordingWanted) {
                    journal.write("Appli relancée par Android après un arrêt inattendu")
                    startRecording()
                } else {
                    stopSelf()
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        releaseResources()
        super.onDestroy()
    }

    // ---- Aperçu -----------------------------------------------------------------

    /** L'écran prête (ou reprend, avec null) sa surface d'aperçu. */
    fun attachPreview(provider: Preview.SurfaceProvider?) {
        previewChangedAt = SystemClock.elapsedRealtime()
        preview.setSurfaceProvider(provider)
    }

    // ---- Enregistrement -------------------------------------------------------------

    private fun startRecording() {
        if (active) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) {
            DashcamState.update { it.copy(message = getString(R.string.msg_no_camera_permission)) }
            stopSelf()
            return
        }
        active = true
        stopping = false
        recovering = false
        recovery.onHealthy()
        try {
            goForeground()
        } catch (e: Exception) {
            // Android 14+ refuse la caméra si l'appli n'est pas au premier plan.
            journal.write("Démarrage refusé par Android", e)
            active = false
            settings.recordingWanted = false
            stopSelf()
            return
        }
        settings.recordingWanted = true
        journal.write("Enregistrement démarré")

        val root = settings.storageRoot()
        storage = LoopStorage(root)
        shockDetector.thresholdG = settings.shockThresholdG
        shockDetector.reset()
        lockTracker.reset()
        thermal.reset()
        rebindPending = false
        trip = TripTracker(System.currentTimeMillis())
        startMonitoring()
        DashcamState.update {
            it.copy(
                storagePath = root.absolutePath,
                tripDistanceM = 0.0,
                lockedCount = storage?.lockedSegments()?.size ?: 0,
                message = null,
            )
        }

        overlayFailed = false
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            if (!active) return@addListener
            try {
                cameraProvider = future.get()
                bindCamera(withOverlay = settings.overlayEnabled)
                startSegment()
            } catch (e: Exception) {
                Log.e(TAG, "Caméra indisponible", e)
                journal.write("Caméra indisponible au démarrage", e)
                DashcamState.update { it.copy(message = getString(R.string.msg_camera_error, e.message)) }
                recover("caméra indisponible au démarrage")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    /**
     * Branche la caméra. L'incrustation passe par un effet OpenGL de CameraX ;
     * si le téléphone le refuse, on filme quand même, sans incrustation.
     */
    private fun bindCamera(withOverlay: Boolean) {
        val provider = cameraProvider ?: return
        val recorder = Recorder.Builder()
            .setQualitySelector(
                QualitySelector.from(
                    effectiveQuality(),
                    FallbackStrategy.lowerQualityOrHigherThan(androidx.camera.video.Quality.SD),
                ),
            )
            .build()
        val capture = VideoCapture.Builder(recorder)
            .setTargetRotation(Surface.ROTATION_90)
            .build()
        forgetCamera()
        provider.unbindAll()
        overlay?.close()
        overlay = null

        if (withOverlay && !overlayFailed) {
            try {
                val o = VideoOverlay({ locationTracker?.lastFix }) { onOverlayError() }
                val group = UseCaseGroup.Builder()
                    .addUseCase(preview)
                    .addUseCase(capture)
                    .addEffect(o.effect)
                    .build()
                watchCamera(provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, group))
                overlay = o
                videoCapture = capture
                return
            } catch (e: Exception) {
                Log.w(TAG, "Incrustation non supportée, on filme sans", e)
                journal.write("Incrustation non supportée, on filme sans", e)
                overlayFailed = true
                provider.unbindAll()
            }
        }
        watchCamera(provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture))
        videoCapture = capture
    }

    /** Qualité choisie, ou 720p au plus si le téléphone chauffe. */
    private fun effectiveQuality(): androidx.camera.video.Quality {
        val chosen = settings.quality
        return if (thermal.reduced && chosen == androidx.camera.video.Quality.FHD) {
            androidx.camera.video.Quality.HD
        } else {
            chosen
        }
    }

    /** L'effet a planté en cours de route : on relance la caméra sans incrustation. */
    private fun onOverlayError() {
        if (overlayFailed || !active) return
        overlayFailed = true
        journal.write("Incrustation en panne : on continue sans le texte")
        DashcamState.update { it.copy(message = getString(R.string.msg_overlay_failed)) }
        restartWithoutOverlay = true
        recording?.stop() ?: run {
            bindCamera(withOverlay = false)
            startSegment()
        }
    }

    private var restartWithoutOverlay = false

    // ---- Relance après un plantage de la caméra -----------------------------------

    private val recovery = RecoveryPolicy()
    private var recovering = false
    private var observedCamera: Camera? = null
    private val journal by lazy { ArgusApp.journal(this) }

    /** Un segment qui ne se termine jamais : la caméra est figée. */
    private val watchdog = Runnable { recover("segment bloqué, la caméra ne répond plus") }

    private val recoverNow = Runnable {
        recovering = false
        if (!active || stopping) return@Runnable
        withCameraProvider { ok ->
            if (!ok || !active || stopping) {
                recover("caméra toujours indisponible")
                return@withCameraProvider
            }
            try {
                bindCamera(withOverlay = settings.overlayEnabled)
                startSegment()
                journal.write("Caméra relancée (tentative ${recovery.attempts})")
                DashcamState.update { it.copy(message = getString(R.string.msg_camera_recovered)) }
                updateNotification(getString(R.string.notif_recording))
            } catch (e: Exception) {
                journal.write("Relance impossible", e)
                recover("relance impossible : ${e.message}")
            }
        }
    }

    /**
     * La caméra a planté : on libère tout et on retente un peu plus tard,
     * de plus en plus espacé, puis on abandonne proprement.
     */
    private fun recover(reason: String) {
        if (!active || stopping || recovering) return
        handler.removeCallbacks(watchdog)
        journal.write("Problème caméra : $reason")
        Log.w(TAG, "Problème caméra : $reason")
        val delay = recovery.nextDelayMs()
        // L'ancien enregistrement se fermera de son côté ; on ne l'attend plus.
        val stale = recording
        recording = null
        currentFile = null
        closeTrack()
        try {
            stale?.close()
        } catch (e: Exception) {
            Log.w(TAG, "Fermeture de l'enregistrement planté", e)
        }
        forgetCamera()
        try {
            cameraProvider?.unbindAll()
        } catch (e: Exception) {
            Log.w(TAG, "Libération de la caméra", e)
        }
        videoCapture = null
        if (delay == null) {
            journal.write("Abandon après ${recovery.maxAttempts} tentatives de relance")
            DashcamState.update { it.copy(message = getString(R.string.msg_camera_gave_up)) }
            finishStop()
            return
        }
        recovering = true
        val seconds = (delay / 1000).toInt().coerceAtLeast(1)
        val text = resources.getQuantityString(R.plurals.msg_camera_retry, seconds, seconds)
        // L'enregistrement reste « en marche » pour l'utilisateur : c'est une pause technique.
        DashcamState.update { it.copy(message = text) }
        updateNotification(text)
        handler.postDelayed(recoverNow, delay)
    }

    private fun errorLabel(error: Int) = when (error) {
        VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE -> "caméra coupée"
        VideoRecordEvent.Finalize.ERROR_ENCODING_FAILED -> "encodeur vidéo en panne"
        VideoRecordEvent.Finalize.ERROR_RECORDER_ERROR -> "enregistreur en panne"
        VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA -> "aucune image reçue"
        VideoRecordEvent.Finalize.ERROR_INVALID_OUTPUT_OPTIONS -> "fichier impossible à créer"
        else -> "erreur $error"
    }

    private fun withCameraProvider(block: (Boolean) -> Unit) {
        cameraProvider?.let { block(true); return }
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val ok = try {
                cameraProvider = future.get()
                true
            } catch (e: Exception) {
                journal.write("Caméra indisponible", e)
                false
            }
            block(ok)
        }, ContextCompat.getMainExecutor(this))
    }

    /** Surveille la caméra : fermée par une erreur grave, on la relance. */
    private fun watchCamera(camera: Camera) {
        forgetCamera()
        observedCamera = camera
        camera.cameraInfo.cameraState.observe(this) { state ->
            val error = state.error ?: return@observe
            journal.write("État de la caméra : ${state.type}, erreur ${error.code} (${error.type})")
            if (state.type == CameraState.Type.CLOSED && error.type == CameraState.ErrorType.CRITICAL) {
                recover("caméra fermée par le système (code ${error.code})")
            }
        }
    }

    private fun forgetCamera() {
        observedCamera?.cameraInfo?.cameraState?.removeObservers(this)
        observedCamera = null
    }

    private var currentFile: File? = null

    /**
     * Ouvrir ou quitter l'écran principal reconfigure la caméra sur certains téléphones,
     * ce qui coupe le segment en cours (source inactive). Ce n'est pas une panne.
     */
    private var previewChangedAt = 0L

    @SuppressLint("MissingPermission")
    private fun startSegment() {
        val capture = videoCapture ?: return
        val store = storage ?: return
        val file = store.newSegmentFile(System.currentTimeMillis())
        val deleted = store.prune(
            maxLoopBytes = settings.maxLoopBytes,
            minFreeBytes = DashcamSettings.MIN_FREE_BYTES,
            freeBytes = { store.loopDir.usableSpace },
        )
        if (deleted.isNotEmpty()) Log.i(TAG, "Boucle : ${deleted.size} segment(s) effacé(s)")
        if (store.loopDir.usableSpace < DashcamSettings.MIN_FREE_BYTES) {
            DashcamState.update { it.copy(message = getString(R.string.msg_storage_full)) }
            journal.write("Arrêt : mémoire pleine")
            stopRecording()
            return
        }

        val options = FileOutputOptions.Builder(file)
            .setDurationLimitMillis(settings.segmentMillis)
            .build()
        var pending = capture.output.prepareRecording(this, options)
        if (settings.audioEnabled && hasPermission(Manifest.permission.RECORD_AUDIO)) {
            pending = pending.withAudioEnabled()
        }
        currentFile = file
        recording = pending.start(ContextCompat.getMainExecutor(this)) { event ->
            if (event is VideoRecordEvent.Finalize) onSegmentFinalized(file, event)
        }
        handler.removeCallbacks(watchdog)
        handler.postDelayed(watchdog, settings.segmentMillis + WATCHDOG_MARGIN_MS)
        openTrack(file)
        DashcamState.update { it.copy(recording = true, segmentStartedAt = System.currentTimeMillis()) }
    }

    private fun onSegmentFinalized(file: File, event: VideoRecordEvent.Finalize) {
        // Un segment abandonné pendant une relance peut se fermer après coup.
        val isCurrent = file == currentFile
        if (isCurrent) {
            handler.removeCallbacks(watchdog)
            recording = null
            currentFile = null
            closeTrack()
        }
        val error = event.error
        val usable = error == VideoRecordEvent.Finalize.ERROR_NONE ||
            error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED ||
            (file.exists() && error != VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA)
        if (event.hasError() && error != VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED) {
            Log.w(TAG, "Segment fermé avec l'erreur $error", event.cause)
        }

        if (usable && file.exists()) {
            if (lockTracker.shouldLockFinalizedSegment()) {
                storage?.lock(file)
                PcUploadWorker.enqueue(this)
                lastFinalized = null
                refreshLockedCount()
            } else {
                lastFinalized = file
            }
        } else {
            file.delete()
            File(file.path.removeSuffix(".mp4") + ".gpx").delete()
        }

        // Fermeture tardive après l'arrêt complet du service, ou segment d'avant une relance.
        if (!active || !isCurrent) return

        val healthy = error == VideoRecordEvent.Finalize.ERROR_NONE ||
            error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED ||
            error == VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED
        val previewSwitch = error == VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE &&
            SystemClock.elapsedRealtime() - previewChangedAt < PREVIEW_SWITCH_MS
        if (!stopping && !restartWithoutOverlay && !healthy && !previewSwitch &&
            error != VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE
        ) {
            recover("segment ${file.name} interrompu (${errorLabel(error)})")
            return
        }
        if (healthy) recovery.onHealthy()

        if (!stopping && error != VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE) {
            if (restartWithoutOverlay) {
                restartWithoutOverlay = false
                rebindPending = false
                bindCamera(withOverlay = false)
            } else if (rebindPending) {
                rebindPending = false
                bindCamera(withOverlay = settings.overlayEnabled)
            }
            startSegment()
        } else {
            if (error == VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE) {
                journal.write("Arrêt : mémoire pleine")
                DashcamState.update { it.copy(message = getString(R.string.msg_storage_full)) }
            }
            finishStop()
        }
    }

    fun stopRecording() {
        if (!active) {
            stopSelf()
            return
        }
        stopping = true
        handler.removeCallbacks(recoverNow)
        recovering = false
        val current = recording
        if (current != null) current.stop() else finishStop()
    }

    private fun finishStop() {
        saveTrip()
        PcUploadWorker.enqueue(this)
        if (active) journal.write("Enregistrement arrêté")
        settings.recordingWanted = false
        handler.removeCallbacks(recoverNow)
        handler.removeCallbacks(watchdog)
        recovering = false
        active = false
        stopping = false
        lockTracker.reset()
        releaseResources()
        DashcamState.update { it.copy(recording = false, locking = false) }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releaseResources() {
        recording?.close()
        recording = null
        currentFile = null
        closeTrack()
        forgetCamera()
        cameraProvider?.unbindAll()
        videoCapture = null
        overlay?.close()
        overlay = null
        stopMonitoring()
    }

    // ---- Protection des clips -------------------------------------------------------

    fun requestLock(reason: String) {
        if (!active) return
        lastFinalized?.let { storage?.lock(it) }
        lastFinalized = null
        lockTracker.onLockRequested()
        journal.write("Clip protégé : $reason")
        refreshLockedCount()
        DashcamState.update { it.copy(locking = true, lastLockReason = reason) }
        vibrate()
        updateNotification(getString(R.string.notif_locking, reason))
    }

    private fun refreshLockedCount() {
        val count = storage?.lockedSegments()?.size ?: 0
        DashcamState.update { it.copy(lockedCount = count, locking = lockTracker.isLocking) }
    }

    private fun vibrate() {
        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            vibrator.vibrate(VibrationEffect.createOneShot(150, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(150)
        }
    }

    // ---- GPS ---------------------------------------------------------------------------

    private fun saveTrip() {
        val t = trip?.finish(System.currentTimeMillis()) ?: return
        trip = null
        if (t.distanceM < TripTracker.MIN_TRIP_M) return
        try {
            TripsActivity.log(this).append(t)
        } catch (e: Exception) {
            Log.w(TAG, "Carnet de trajets", e)
        }
    }

    private fun openTrack(video: File) {
        closeTrack()
        if (locationTracker == null) return
        gpx = try {
            GpxWriter(FileWriter(File(video.path.removeSuffix(".mp4") + ".gpx")), video.nameWithoutExtension)
        } catch (e: Exception) {
            Log.w(TAG, "Trace GPS impossible", e)
            null
        }
    }

    private fun closeTrack() {
        try {
            gpx?.close()
        } catch (e: Exception) {
            Log.w(TAG, "Fermeture de la trace GPS", e)
        }
        gpx = null
    }

    private fun onFix(fix: GpsFix) {
        try {
            gpx?.add(fix)
        } catch (e: Exception) {
            Log.w(TAG, "Écriture de la trace GPS", e)
            gpx = null
        }
        trip?.add(fix)
        DashcamState.update { it.copy(gps = fix, tripDistanceM = trip?.distanceM ?: 0.0) }
    }

    // ---- Capteur de choc, chaleur, batterie -----------------------------------------

    @SuppressLint("WakelockTimeout")
    private fun startMonitoring() {
        val sm = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        sensorManager = sm

        if (hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
            val tracker = LocationTracker(this, ::onFix)
            locationTracker = tracker
            if (!tracker.start()) {
                DashcamState.update { it.copy(message = getString(R.string.msg_gps_off)) }
            }
        }

        ContextCompat.registerReceiver(
            this, batteryReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        if (!AutoStartReceiver.isPluggedIn(this)) scheduleAutoStop()
        batteryReceiverRegistered = true

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "dashcam:recording").apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun stopMonitoring() {
        sensorManager?.unregisterListener(this)
        sensorManager = null
        locationTracker?.stop()
        locationTracker = null
        DashcamState.update { it.copy(gps = null) }
        if (batteryReceiverRegistered) {
            unregisterReceiver(batteryReceiver)
            batteryReceiverRegistered = false
        }
        handler.removeCallbacks(autoStop)
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        val v = event.values
        if (shockDetector.onSample(v[0], v[1], v[2], SystemClock.elapsedRealtime())) {
            Log.i(TAG, "Choc détecté : %.2f g".format(shockDetector.lastLinearG))
            requestLock(getString(R.string.lock_reason_shock, shockDetector.lastLinearG))
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_POWER_DISCONNECTED -> { scheduleAutoStop(); return }
                Intent.ACTION_POWER_CONNECTED -> { cancelAutoStop(); return }
            }
            val tenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            val tempC = if (tenths == Int.MIN_VALUE) null else tenths / 10f
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val percent = if (level >= 0 && scale > 0) level * 100 / scale else null
            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            DashcamState.update { it.copy(batteryTempC = tempC) }
            if (thermal.onTemperature(tempC) && settings.quality == androidx.camera.video.Quality.FHD) {
                // Changement de qualité au prochain segment, pour ne pas couper le clip en cours.
                rebindPending = true
                val text = getString(
                    if (thermal.reduced) R.string.notif_quality_reduced else R.string.notif_quality_restored,
                )
                DashcamState.update { it.copy(message = text) }
                updateNotification(text)
                journal.write(text)
            }

            when (PowerPolicy.evaluate(tempC, percent, plugged)) {
                PowerPolicy.Verdict.STOP_OVERHEAT -> {
                    journal.write("Arrêt : téléphone trop chaud (${tempC} °C)")
                    DashcamState.update { it.copy(message = getString(R.string.msg_overheat, tempC)) }
                    updateNotification(getString(R.string.msg_overheat, tempC))
                    stopRecording()
                }
                PowerPolicy.Verdict.STOP_LOW_BATTERY -> {
                    journal.write("Arrêt : batterie presque vide")
                    DashcamState.update { it.copy(message = getString(R.string.msg_low_battery)) }
                    stopRecording()
                }
                PowerPolicy.Verdict.WARM ->
                    updateNotification(getString(R.string.notif_warm, tempC))
                PowerPolicy.Verdict.OK -> Unit
            }
        }
    }

    // ---- Arrêt automatique au débranchement ---------------------------------------

    private fun scheduleAutoStop() {
        val delay = settings.autoStopDelayMillis
        if (delay <= 0 || !active) return
        handler.removeCallbacks(autoStop)
        handler.postDelayed(autoStop, delay)
        val minutes = (delay / 60_000).toInt()
        val text = resources.getQuantityString(R.plurals.notif_auto_stop, minutes, minutes)
        DashcamState.update { it.copy(message = text) }
        updateNotification(text)
    }

    private fun cancelAutoStop() {
        handler.removeCallbacks(autoStop)
        DashcamState.update { it.copy(message = null) }
        updateNotification(getString(R.string.notif_recording))
    }

    // ---- Notification ---------------------------------------------------------------

    private fun goForeground() {
        var types = 0
        if (Build.VERSION.SDK_INT >= 30) {
            types = ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            if (settings.audioEnabled && hasPermission(Manifest.permission.RECORD_AUDIO)) {
                types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            if (hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
                types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            }
        }
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, buildNotification(getString(R.string.notif_recording)), types,
        )
    }

    private fun updateNotification(text: String) {
        if (!active) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), flags,
        )
        val lock = PendingIntent.getService(
            this, 1, Intent(this, RecordingService::class.java).setAction(ACTION_LOCK), flags,
        )
        val stop = PendingIntent.getService(
            this, 2, Intent(this, RecordingService::class.java).setAction(ACTION_STOP), flags,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, getString(R.string.action_lock), lock)
            .addAction(0, getString(R.string.action_stop), stop)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val channel = NotificationChannel(
            CHANNEL_ID, getString(R.string.channel_recording), NotificationManager.IMPORTANCE_LOW,
        )
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
    }

    private fun hasPermission(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    companion object {
        private const val TAG = "DashcamService"
        private const val CHANNEL_ID = "recording"
        private const val NOTIFICATION_ID = 1

        /** Temps laissé à un segment pour se fermer avant de déclarer la caméra figée. */
        private const val WATCHDOG_MARGIN_MS = 45_000L
        private const val PREVIEW_SWITCH_MS = 5_000L

        const val ACTION_START = "io.github.fyro.argus.START"
        const val ACTION_STOP = "io.github.fyro.argus.STOP"
        const val ACTION_LOCK = "io.github.fyro.argus.LOCK"

        fun intent(context: Context, action: String) =
            Intent(context, RecordingService::class.java).setAction(action)
    }
}
