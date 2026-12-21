package io.github.fyro.dashcam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ClipInfoTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `libellé tiré du nom de fichier`() {
        assertEquals("21/12/2026 à 12:07", ClipInfo.labelFor("DC_20261221_120742.mp4"))
        assertEquals("21/12/2026 à 12:07", ClipInfo.labelFor("DC_20261221_120742_1.mp4"))
        assertEquals("autre.mp4", ClipInfo.labelFor("autre.mp4"))
    }

    @Test
    fun `tailles et durées lisibles`() {
        assertEquals("250 Mo", ClipInfo.sizeLabel(250L * 1024 * 1024))
        assertEquals("1,5 Go", ClipInfo.sizeLabel(1536L * 1024 * 1024))
        assertEquals("2:05", ClipInfo.durationLabel(125_000))
    }

    @Test
    fun `premier point de la trace`() {
        val gpx = """<trkseg><trkpt lat="48.856614" lon="-2.352222"><time/></trkpt><trkpt lat="1" lon="2"></trkpt>"""
        assertEquals(48.856614 to -2.352222, ClipInfo.firstPoint(gpx))
        assertNull(ClipInfo.firstPoint("<trkseg></trkseg>"))
    }

    @Test
    fun `ne plus protéger remet le clip et sa trace dans la boucle`() {
        val storage = LoopStorage(tmp.root)
        val video = File(storage.loopDir, "DC_1.mp4").apply { writeBytes(ByteArray(4)) }
        File(storage.loopDir, "DC_1.gpx").writeText("<gpx/>")
        val locked = storage.lock(video)!!

        val back = storage.unlock(locked)

        assertEquals(File(storage.loopDir, "DC_1.mp4"), back)
        assertTrue(File(storage.loopDir, "DC_1.gpx").exists())
        assertTrue(storage.lockedSegments().isEmpty())
        assertNull(storage.unlock(back!!))
    }

    @Test
    fun `supprimer efface aussi la trace`() {
        val storage = LoopStorage(tmp.root)
        val video = File(storage.loopDir, "DC_1.mp4").apply { writeBytes(ByteArray(4)) }
        val track = File(storage.loopDir, "DC_1.gpx").apply { writeText("<gpx/>") }
        assertTrue(storage.delete(video))
        assertFalse(video.exists() || track.exists())
    }
}
