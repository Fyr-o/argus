package io.github.fyro.argus

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.fyro.argus.databinding.ActivityMainBinding
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var settings: DashcamSettings
    private var service: RecordingService? = null
    private val ticker = Handler(Looper.getMainLooper())

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            service = (binder as RecordingService.LocalBinder).service.also {
                it.attachPreview(binding.preview.surfaceProvider)
            }
        }

        override fun onServiceDisconnected(name: ComponentName) {
            service = null
        }
    }

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result[Manifest.permission.CAMERA] == true || hasPermission(Manifest.permission.CAMERA)) {
                startRecordingService()
            } else {
                DashcamState.update { it.copy(message = getString(R.string.msg_no_camera_permission)) }
            }
        }

    private val tick = object : Runnable {
        override fun run() {
            render(DashcamState.status.value)
            ticker.postDelayed(this, 1_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!androidx.preference.PreferenceManager.getDefaultSharedPreferences(this)
                .getBoolean(OnboardingActivity.KEY_DONE, false)
        ) {
            startActivity(Intent(this, OnboardingActivity::class.java))
            finish()
            return
        }
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        settings = DashcamSettings(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        binding.btnRecord.setOnClickListener { toggleRecording() }
        binding.btnLock.setOnClickListener { lockNow() }
        binding.btnBlackout.setOnClickListener { setBlackout(true) }
        binding.blackout.setOnClickListener { setBlackout(false) }
        binding.btnClips.setOnClickListener {
            startActivity(Intent(this, GalleryActivity::class.java))
        }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                DashcamState.status.collect { render(it) }
            }
        }

        AutoLaunch.schedule(this)
        if (!handleAutoStart(intent)) offerAutoLaunchPermission()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAutoStart(intent)
    }

    /**
     * Ouvert tout seul au branchement (Android 8 et plus) : on s'affiche même
     * téléphone verrouillé et on lance l'enregistrement.
     */
    private fun handleAutoStart(intent: Intent?): Boolean {
        if (intent?.action != ACTION_AUTO_START) return false
        intent.action = null
        AutoLaunch.clearNotification(this)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        // La caméra ne peut démarrer qu'une fois l'écran réellement visible (Android 14).
        autoStartPending = true
        return true
    }

    private var autoStartPending = false

    override fun onResume() {
        super.onResume()
        if (autoStartPending) {
            autoStartPending = false
            binding.root.post {
                if (!DashcamState.status.value.recording) toggleRecording()
            }
        }
    }

    /**
     * Android 8 et plus : une seule fois, on explique pourquoi Argus a besoin
     * de « s'afficher par-dessus les autres applis » pour démarrer au branchement.
     */
    private fun offerAutoLaunchPermission() {
        if (!AutoLaunch.needed || !settings.autoStart || AutoLaunch.canOpenFromBackground(this)) return
        val prefs = androidx.preference.PreferenceManager.getDefaultSharedPreferences(this)
        if (prefs.getBoolean(KEY_AUTO_LAUNCH_ASKED, false)) return
        prefs.edit().putBoolean(KEY_AUTO_LAUNCH_ASKED, true).apply()
        AlertDialog.Builder(this)
            .setTitle(R.string.auto_launch_dialog_title)
            .setMessage(R.string.auto_launch_dialog_text)
            .setPositiveButton(R.string.auto_launch_dialog_allow) { _, _ ->
                startActivity(AutoLaunch.permissionIntent(this))
            }
            .setNegativeButton(R.string.auto_launch_dialog_later, null)
            .show()
    }

    override fun onStart() {
        super.onStart()
        bindService(Intent(this, RecordingService::class.java), connection, BIND_AUTO_CREATE)
        ticker.post(tick)
    }

    override fun onStop() {
        ticker.removeCallbacks(tick)
        service?.attachPreview(null)
        unbindService(connection)
        service = null
        super.onStop()
    }

    /** Les boutons de volume servent aussi à protéger le clip, sans regarder l'écran. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (DashcamState.status.value.recording) {
                lockNow()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun toggleRecording() {
        if (DashcamState.status.value.recording) {
            startService(RecordingService.intent(this, RecordingService.ACTION_STOP))
            return
        }
        val needed = mutableListOf(Manifest.permission.CAMERA)
        if (settings.audioEnabled) needed += Manifest.permission.RECORD_AUDIO
        needed += Manifest.permission.ACCESS_FINE_LOCATION
        needed += Manifest.permission.ACCESS_COARSE_LOCATION
        if (Build.VERSION.SDK_INT >= 33) needed += Manifest.permission.POST_NOTIFICATIONS
        val missing = needed.filterNot { hasPermission(it) }
        if (missing.isEmpty()) startRecordingService() else permissionLauncher.launch(missing.toTypedArray())
    }

    private fun startRecordingService() {
        DashcamState.update { it.copy(message = null) }
        ContextCompat.startForegroundService(
            this, RecordingService.intent(this, RecordingService.ACTION_START),
        )
    }

    private fun lockNow() {
        service?.requestLock(getString(R.string.lock_reason_manual))
            ?: startService(RecordingService.intent(this, RecordingService.ACTION_LOCK))
    }

    /** Écran noir : moins de chaleur, moins de batterie, pas de distraction. */
    private fun setBlackout(on: Boolean) {
        binding.blackout.visibility = if (on) View.VISIBLE else View.GONE
        window.attributes = window.attributes.apply {
            screenBrightness = if (on) 0.01f
            else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
    }

    private fun render(status: DashcamStatus) {
        val lines = mutableListOf<String>()
        if (status.recording) {
            val secs = ((System.currentTimeMillis() - status.segmentStartedAt) / 1000).coerceAtLeast(0)
            lines += getString(R.string.status_recording, secs / 60, secs % 60)
        } else {
            lines += getString(R.string.status_idle)
        }
        if (status.recording && status.tripDistanceM > 0) {
            lines += getString(R.string.status_trip, Trip.distanceLabel(status.tripDistanceM))
        }
        lines += getString(R.string.status_locked, status.lockedCount)
        status.batteryTempC?.let { lines += getString(R.string.status_temp, it) }
        status.message?.let { lines += it }
        binding.statusText.text = lines.joinToString("\n")

        binding.btnRecord.setText(if (status.recording) R.string.btn_stop else R.string.btn_start)
        binding.btnLock.isEnabled = status.recording
        binding.btnLock.setText(if (status.locking) R.string.btn_locking else R.string.btn_lock)
        if (status.recording && settings.overlayEnabled) {
            binding.gpsText.visibility = View.VISIBLE
            binding.gpsText.text = OverlayText.lines(System.currentTimeMillis(), status.gps).joinToString("\n")
        } else {
            binding.gpsText.visibility = View.GONE
        }
        binding.recDot.visibility = if (status.recording) View.VISIBLE else View.INVISIBLE
    }

    private fun hasPermission(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    companion object {
        const val ACTION_AUTO_START = "io.github.fyro.argus.AUTO_START"
        private const val KEY_AUTO_LAUNCH_ASKED = "auto_launch_asked"
    }
}
