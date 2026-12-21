package io.github.fyro.dashcam

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import io.github.fyro.dashcam.databinding.ActivityWifiShareBinding
import java.security.SecureRandom

/** Affiche l'adresse à ouvrir sur l'ordinateur, et fait tourner le serveur tant qu'il est ouvert. */
class WifiShareActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWifiShareBinding
    private var server: ShareServer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWifiShareBinding.inflate(layoutInflater)
        setContentView(binding.root)
        title = getString(R.string.wifi_title)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onStart() {
        super.onStart()
        val wifi = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        @Suppress("DEPRECATION")
        val ip = wifi.connectionInfo?.ipAddress ?: 0
        if (!wifi.isWifiEnabled || ip == 0) {
            binding.address.text = getString(R.string.wifi_not_connected)
            binding.hint.text = getString(R.string.wifi_not_connected_hint)
            return
        }
        val key = randomKey()
        val storage = LoopStorage(DashcamSettings(this).storageRoot())
        try {
            server = ShareServer(PORT, storage, key).also { it.start() }
            binding.address.text = "http://${SharePage.ipToString(ip)}:$PORT/?k=$key"
            binding.hint.text = getString(R.string.wifi_hint)
        } catch (e: Exception) {
            Log.e("DashcamWifi", "Serveur impossible", e)
            binding.address.text = getString(R.string.wifi_error)
            binding.hint.text = e.message ?: ""
        }
    }

    override fun onStop() {
        server?.stop()
        server = null
        super.onStop()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun randomKey(): String {
        val alphabet = "abcdefghjkmnpqrstuvwxyz23456789"
        val rnd = SecureRandom()
        return (1..6).map { alphabet[rnd.nextInt(alphabet.length)] }.joinToString("")
    }

    companion object {
        const val PORT = 8080
    }
}
