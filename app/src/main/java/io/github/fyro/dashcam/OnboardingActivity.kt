package io.github.fyro.dashcam

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import io.github.fyro.dashcam.databinding.ActivityOnboardingBinding

/** Premier lancement : autorisations, fixation du téléphone, branchement. */
class OnboardingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOnboardingBinding

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnPermissions.setOnClickListener {
            permissionLauncher.launch(neededPermissions().toTypedArray())
        }
        binding.btnDone.setOnClickListener {
            PreferenceManager.getDefaultSharedPreferences(this).edit()
                .putBoolean(KEY_DONE, true)
                .apply()
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun neededPermissions(): List<String> {
        val list = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        if (DashcamSettings(this).audioEnabled) list += Manifest.permission.RECORD_AUDIO
        if (Build.VERSION.SDK_INT >= 33) list += Manifest.permission.POST_NOTIFICATIONS
        return list
    }

    private fun granted(p: String) =
        ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    private fun refresh() {
        val camera = granted(Manifest.permission.CAMERA)
        val location = granted(Manifest.permission.ACCESS_FINE_LOCATION)
        binding.permissionState.text = getString(
            R.string.onboarding_permission_state,
            getString(if (camera) R.string.onboarding_ok else R.string.onboarding_missing),
            getString(if (location) R.string.onboarding_ok else R.string.onboarding_missing),
        )
        val all = neededPermissions().all(::granted)
        binding.btnPermissions.isEnabled = !all
        binding.btnPermissions.setText(
            if (all) R.string.onboarding_permissions_done else R.string.onboarding_permissions,
        )
        // La caméra suffit pour filmer ; le GPS est un plus.
        binding.btnDone.isEnabled = camera
    }

    companion object {
        const val KEY_DONE = "onboarding_done"
    }
}
