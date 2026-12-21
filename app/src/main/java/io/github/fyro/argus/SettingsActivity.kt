package io.github.fyro.argus

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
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
