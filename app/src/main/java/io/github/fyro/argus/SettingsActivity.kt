package io.github.fyro.argus

import android.content.Intent
import android.text.InputType
import android.graphics.Typeface
import android.os.Bundle
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.EditTextPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.settings_title)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(android.R.id.content, SettingsFragment())
                .commit()
        }
    }

    class SettingsFragment : PreferenceFragmentCompat() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.preferences, rootKey)
            setUpPcUpload()
            findPreference<Preference>(DashcamSettings.KEY_JOURNAL)?.setOnPreferenceClickListener {
                showJournal()
                true
            }
            findPreference<Preference>(DashcamSettings.KEY_AUTO_START)?.setOnPreferenceChangeListener { _, value ->
                if (value == true) {
                    // La valeur est enregistrée juste après ce rappel.
                    view?.post { AutoLaunch.schedule(requireContext()) }
                } else {
                    AutoLaunch.cancel(requireContext())
                }
                true
            }
            findPreference<Preference>(KEY_AUTO_LAUNCH_PERMISSION)?.apply {
                isVisible = AutoLaunch.needed
                setOnPreferenceClickListener {
                    startActivity(AutoLaunch.permissionIntent(requireContext()))
                    true
                }
            }
        }

        override fun onResume() {
            super.onResume()
            findPreference<Preference>(KEY_AUTO_LAUNCH_PERMISSION)?.takeIf { AutoLaunch.needed }?.setSummary(
                if (AutoLaunch.canOpenFromBackground(requireContext())) R.string.pref_auto_launch_ok
                else R.string.pref_auto_launch_missing,
            )
        }

        private fun setUpPcUpload() {
            findPreference<Preference>(DashcamSettings.KEY_PC_UPLOAD)?.setOnPreferenceChangeListener { _, _ ->
                view?.post {
                    PcUploadWorker.schedule(requireContext())
                    PcUploadWorker.enqueue(requireContext())
                }
                true
            }
            findPreference<EditTextPreference>(DashcamSettings.KEY_PC_ADDRESS)?.apply {
                setOnBindEditTextListener { it.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI }
                setSummaryProvider { pref ->
                    val value = (pref as EditTextPreference).text
                    SmbTarget.parse(value)?.display ?: getString(R.string.pref_pc_not_set)
                }
            }
            findPreference<EditTextPreference>(DashcamSettings.KEY_PC_USER)?.setSummaryProvider { pref ->
                (pref as EditTextPreference).text?.takeIf { it.isNotBlank() } ?: getString(R.string.pref_pc_not_set)
            }
            findPreference<EditTextPreference>(DashcamSettings.KEY_PC_PASSWORD)?.apply {
                setOnBindEditTextListener {
                    it.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                }
                setSummaryProvider { pref ->
                    getString(
                        if ((pref as EditTextPreference).text.isNullOrEmpty()) R.string.pref_pc_not_set
                        else R.string.pref_pc_password_set,
                    )
                }
            }
            findPreference<Preference>(DashcamSettings.KEY_PC_TEST)?.setOnPreferenceClickListener {
                testPc()
                true
            }
            refreshPcStatus()
        }

        private fun refreshPcStatus() {
            val status = DashcamSettings(requireContext()).pcLastStatus
            findPreference<Preference>(DashcamSettings.KEY_PC_TEST)?.summary =
                status.ifEmpty { getString(R.string.pref_pc_test_summary) }
        }

        /** Test en direct, hors du fil de l'écran : le réseau peut prendre plusieurs secondes. */
        private fun testPc() {
            val ctx = requireContext().applicationContext
            val dialog = AlertDialog.Builder(requireContext())
                .setTitle(R.string.pref_pc_test)
                .setMessage(R.string.pc_testing)
                .setPositiveButton(R.string.journal_close, null)
                .show()
            Thread {
                val error = PcUploader(ctx).test()
                if (error == null) PcUploadWorker.enqueue(ctx)
                activity?.runOnUiThread {
                    if (dialog.isShowing) dialog.setMessage(error ?: getString(R.string.pc_test_ok))
                    if (isAdded) refreshPcStatus()
                }
            }.start()
        }

        /** Les dernières lignes du journal, la plus récente en haut. */
        private fun showJournal() {
            val ctx = requireContext()
            val log = ArgusApp.journal(ctx)
            val lines = log.tail(JOURNAL_LINES)
            val text = if (lines.isEmpty()) getString(R.string.journal_empty) else lines.reversed().joinToString("\n")
            val pad = (16 * resources.displayMetrics.density).toInt()
            val view = TextView(ctx).apply {
                setText(text)
                typeface = Typeface.MONOSPACE
                textSize = 12f
                setTextIsSelectable(true)
                setPadding(pad, pad, pad, pad)
            }
            AlertDialog.Builder(ctx)
                .setTitle(R.string.pref_journal)
                .setView(ScrollView(ctx).apply { addView(view) })
                .setPositiveButton(R.string.journal_share) { _, _ ->
                    val send = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, "Journal Argus")
                        .putExtra(Intent.EXTRA_TEXT, lines.joinToString("\n"))
                    startActivity(Intent.createChooser(send, getString(R.string.journal_share)))
                }
                .setNeutralButton(R.string.journal_clear) { _, _ -> log.clear() }
                .setNegativeButton(R.string.journal_close, null)
                .show()
        }
    }

    companion object {
        private const val JOURNAL_LINES = 300
        private const val KEY_AUTO_LAUNCH_PERMISSION = "auto_launch_permission"
    }
}
