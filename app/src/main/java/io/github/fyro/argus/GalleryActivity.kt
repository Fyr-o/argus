package io.github.fyro.argus

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.LruCache
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import io.github.fyro.argus.databinding.ActivityGalleryBinding
import io.github.fyro.argus.databinding.ItemClipBinding
import io.github.fyro.argus.databinding.ItemHeaderBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Liste des clips : protégés en premier, puis la boucle, du plus récent au plus ancien. */
class GalleryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityGalleryBinding
    private lateinit var storage: LoopStorage
    private val adapter = ClipAdapter()
    private val thumbs = LruCache<String, Bitmap>(40)
    private val durations = HashMap<String, Long>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGalleryBinding.inflate(layoutInflater)
        setContentView(binding.root)
        title = getString(R.string.gallery_title)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        storage = LoopStorage(DashcamSettings(this).storageRoot())
        binding.list.layoutManager = LinearLayoutManager(this)
        binding.list.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    override fun onCreateOptionsMenu(menu: android.view.Menu): Boolean {
        menuInflater.inflate(R.menu.gallery, menu)
        return true
    }

    override fun onOptionsItemSelected(item: android.view.MenuItem): Boolean {
        if (item.itemId == R.id.action_wifi) {
            startActivity(Intent(this, WifiShareActivity::class.java))
            return true
        }
        if (item.itemId == R.id.action_trips) {
            startActivity(Intent(this, TripsActivity::class.java))
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun reload() {
        val locked = storage.lockedSegments().reversed().map { ClipInfo(it, true) }
        // Le segment en cours d'écriture n'est pas encore lisible : on le cache.
        val loopAll = storage.loopSegments().reversed()
        val loop = (if (DashcamState.status.value.recording) loopAll.drop(1) else loopAll)
            .map { ClipInfo(it, false) }
        val rows = mutableListOf<Row>()
        rows += Row.Header(getString(R.string.gallery_locked, locked.size))
        if (locked.isEmpty()) rows += Row.Empty(getString(R.string.gallery_locked_empty))
        rows += locked.map { Row.Clip(it) }
        rows += Row.Header(getString(R.string.gallery_loop, loop.size, ClipInfo.sizeLabel(loop.sumOf { it.file.length() })))
        if (loop.isEmpty()) rows += Row.Empty(getString(R.string.gallery_loop_empty))
        rows += loop.map { Row.Clip(it) }
        adapter.rows = rows
        adapter.notifyDataSetChanged()
        binding.path.text = getString(R.string.gallery_path, storage.loopDir.parentFile?.absolutePath)
    }

    // ---- Actions -------------------------------------------------------------------

    private fun uriFor(file: File): Uri =
        FileProvider.getUriForFile(this, "$packageName.files", file)

    private fun play(clip: ClipInfo) {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uriFor(clip.file), "video/mp4")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startSafely(intent)
    }

    private fun share(clip: ClipInfo) {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("video/mp4")
            .putExtra(Intent.EXTRA_STREAM, uriFor(clip.file))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startSafely(Intent.createChooser(intent, getString(R.string.gallery_share)))
    }

    private fun showMap(clip: ClipInfo) {
        lifecycleScope.launch {
            val point = withContext(Dispatchers.IO) {
                runCatching { ClipInfo.firstPoint(clip.track.readText()) }.getOrNull()
            }
            if (point == null) {
                toast(R.string.gallery_no_gps)
                return@launch
            }
            val (lat, lon) = point
            startSafely(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon")))
        }
    }

    private fun toggleLock(clip: ClipInfo) {
        val ok = if (clip.locked) storage.unlock(clip.file) else storage.lock(clip.file)
        if (ok == null) toast(R.string.gallery_action_failed)
        DashcamState.update { it.copy(lockedCount = storage.lockedSegments().size) }
        reload()
    }

    private fun confirmDelete(clip: ClipInfo) {
        AlertDialog.Builder(this)
            .setTitle(R.string.gallery_delete_title)
            .setMessage(getString(R.string.gallery_delete_message, clip.label))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.gallery_delete) { _, _ ->
                if (!storage.delete(clip.file)) toast(R.string.gallery_action_failed)
                DashcamState.update { it.copy(lockedCount = storage.lockedSegments().size) }
                reload()
            }
            .show()
    }

    private fun startSafely(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            toast(R.string.gallery_no_app)
        }
    }

    private fun toast(res: Int) = Toast.makeText(this, res, Toast.LENGTH_SHORT).show()

    // ---- Liste ---------------------------------------------------------------------

    private sealed class Row {
        data class Header(val text: String) : Row()
        data class Empty(val text: String) : Row()
        data class Clip(val clip: ClipInfo) : Row()
    }

    private inner class ClipAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        var rows: List<Row> = emptyList()

        override fun getItemCount() = rows.size

        override fun getItemViewType(position: Int) = when (rows[position]) {
            is Row.Header -> 0
            is Row.Empty -> 1
            is Row.Clip -> 2
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            return if (viewType == 2) {
                ClipHolder(ItemClipBinding.inflate(inflater, parent, false))
            } else {
                HeaderHolder(ItemHeaderBinding.inflate(inflater, parent, false))
            }
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val row = rows[position]) {
                is Row.Header -> (holder as HeaderHolder).bind(row.text, header = true)
                is Row.Empty -> (holder as HeaderHolder).bind(row.text, header = false)
                is Row.Clip -> (holder as ClipHolder).bind(row.clip)
            }
        }
    }

    private class HeaderHolder(val b: ItemHeaderBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(text: String, header: Boolean) {
            b.text.text = text
            b.text.alpha = if (header) 1f else 0.6f
            b.text.textSize = if (header) 16f else 14f
        }
    }

    private inner class ClipHolder(val b: ItemClipBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(clip: ClipInfo) {
            val key = clip.file.path
            b.title.text = clip.label
            b.lockBadge.visibility = if (clip.locked) View.VISIBLE else View.GONE
            b.btnLock.setText(if (clip.locked) R.string.gallery_unlock else R.string.gallery_lock)
            b.btnMap.visibility = if (clip.track.exists()) View.VISIBLE else View.GONE
            b.details.text = details(clip, durations[key])
            b.thumb.setImageBitmap(thumbs.get(key))
            b.thumb.tag = key

            b.thumb.setOnClickListener { play(clip) }
            b.title.setOnClickListener { play(clip) }
            b.btnShare.setOnClickListener { share(clip) }
            b.btnLock.setOnClickListener { toggleLock(clip) }
            b.btnMap.setOnClickListener { showMap(clip) }
            b.btnDelete.setOnClickListener { confirmDelete(clip) }

            if (thumbs.get(key) == null || durations[key] == null) {
                lifecycleScope.launch {
                    val (bmp, duration) = withContext(Dispatchers.IO) { loadMeta(clip.file) }
                    bmp?.let { thumbs.put(key, it) }
                    durations[key] = duration ?: 0L
                    if (b.thumb.tag == key) {
                        b.thumb.setImageBitmap(bmp)
                        b.details.text = details(clip, duration)
                    }
                }
            }
        }

        private fun details(clip: ClipInfo, duration: Long?): String {
            val size = ClipInfo.sizeLabel(clip.file.length())
            return if (duration != null && duration > 0) "${ClipInfo.durationLabel(duration)} · $size" else size
        }
    }

    @Suppress("DEPRECATION")
    private fun loadMeta(file: File): Pair<Bitmap?, Long?> {
        val bmp = runCatching {
            ThumbnailUtils.createVideoThumbnail(file.path, MediaStore.Images.Thumbnails.MINI_KIND)
        }.getOrNull()
        val duration = runCatching {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(file.path)
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            } finally {
                r.release()
            }
        }.getOrNull()
        return bmp to duration
    }
}
