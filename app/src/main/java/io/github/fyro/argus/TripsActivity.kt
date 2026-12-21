package io.github.fyro.argus

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import io.github.fyro.argus.databinding.ActivityTripsBinding
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Carnet des trajets : date, durée, distance, vitesses, et les totaux. */
class TripsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTripsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTripsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        title = getString(R.string.trips_title)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.btnClear.setOnClickListener { confirmClear() }
        render()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun render() {
        val trips = log(this).all().reversed()
        val totalM = trips.sumOf { it.distanceM }
        val totalMs = trips.sumOf { it.durationMillis }
        binding.summary.text = resources.getQuantityString(
            R.plurals.trips_summary, trips.size, trips.size, Trip.distanceLabel(totalM), Trip.durationLabel(totalMs),
        )
        binding.empty.visibility = if (trips.isEmpty()) View.VISIBLE else View.GONE
        binding.btnClear.isEnabled = trips.isNotEmpty()

        val day = SimpleDateFormat("EEEE d MMMM yyyy 'à' HH:mm", Locale.FRANCE)
        binding.list.adapter = object : ArrayAdapter<Trip>(this, android.R.layout.simple_list_item_2, android.R.id.text1, trips) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent)
                val t = getItem(position)!!
                v.findViewById<TextView>(android.R.id.text1).text =
                    day.format(Date(t.startMillis)).replaceFirstChar { it.uppercase() }
                v.findViewById<TextView>(android.R.id.text2).text = getString(
                    R.string.trips_line,
                    Trip.distanceLabel(t.distanceM),
                    Trip.durationLabel(t.durationMillis),
                    t.averageKmh,
                    t.maxKmh,
                )
                return v
            }
        }
    }

    private fun confirmClear() {
        AlertDialog.Builder(this)
            .setTitle(R.string.trips_clear_title)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.trips_clear) { _, _ ->
                log(this).clear()
                render()
            }
            .show()
    }

    companion object {
        fun log(context: android.content.Context) = TripLog(File(context.filesDir, "trajets.txt"))
    }
}
