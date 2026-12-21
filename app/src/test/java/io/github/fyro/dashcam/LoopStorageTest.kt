package io.github.fyro.dashcam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LoopStorageTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun segment(storage: LoopStorage, name: String, bytes: Int): File =
        File(storage.loopDir, "$name.mp4").apply { writeBytes(ByteArray(bytes)) }

    @Test
    fun `efface les plus anciens jusqu'à repasser sous le plafond`() {
        val storage = LoopStorage(tmp.root)
        val a = segment(storage, "DC_20261221_100000", 100)
        val b = segment(storage, "DC_20261221_100200", 100)
        val c = segment(storage, "DC_20261221_100400", 100)

        val deleted = storage.prune(maxLoopBytes = 200, minFreeBytes = 0, freeBytes = { Long.MAX_VALUE })

        assertEquals(listOf(a), deleted)
        assertFalse(a.exists())
        assertTrue(b.exists() && c.exists())
    }

    @Test
    fun `efface aussi quand l'espace libre manque`() {
        val storage = LoopStorage(tmp.root)
        segment(storage, "DC_1", 10)
        segment(storage, "DC_2", 10)
        val c = segment(storage, "DC_3", 10)
        var free = 0L

        val deleted = storage.prune(
            maxLoopBytes = Long.MAX_VALUE,
            minFreeBytes = 20,
            freeBytes = { free.also { free += 10 } },
        )

        assertEquals(2, deleted.size)
        assertTrue(c.exists())
    }

    @Test
    fun `ne touche jamais au segment en cours ni aux clips protégés`() {
        val storage = LoopStorage(tmp.root)
        val old = segment(storage, "DC_1", 100)
        val current = segment(storage, "DC_2", 100)
        val locked = storage.lock(old)!!

        storage.prune(maxLoopBytes = 0, minFreeBytes = 0, freeBytes = { 0 }, keep = current)

        assertTrue(current.exists())
        assertTrue(locked.exists())
        assertEquals(listOf(locked), storage.lockedSegments())
    }

    @Test
    fun `protéger déplace le segment et sa trace GPS`() {
        val storage = LoopStorage(tmp.root)
        val video = segment(storage, "DC_1", 10)
        val track = File(storage.loopDir, "DC_1.gpx").apply { writeText("<gpx/>") }

        val moved = storage.lock(video)

        assertEquals(File(storage.lockedDir, "DC_1.mp4"), moved)
        assertFalse(video.exists() || track.exists())
        assertTrue(File(storage.lockedDir, "DC_1.gpx").exists())
        assertNull(storage.lock(video))
    }

    @Test
    fun `deux segments dans la même seconde ont des noms différents`() {
        val storage = LoopStorage(tmp.root)
        val first = storage.newSegmentFile(0L).apply { writeBytes(ByteArray(1)) }
        val second = storage.newSegmentFile(0L)
        assertTrue(first != second)
    }
}
