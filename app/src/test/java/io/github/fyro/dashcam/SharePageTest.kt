package io.github.fyro.dashcam

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SharePageTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `seuls les noms de l'appli sont servis`() {
        assertTrue(SharePage.isSafeName("DC_20261221_120742.mp4"))
        assertTrue(SharePage.isSafeName("DC_20261221_120742_1.gpx"))
        assertFalse(SharePage.isSafeName("../trajets.txt"))
        assertFalse(SharePage.isSafeName("DC_1.mp4/../../x"))
        assertFalse(SharePage.isSafeName("autre.mp4"))
    }

    @Test
    fun `la page liste les clips avec la clé`() {
        val video = File(tmp.root, "DC_20261221_120742.mp4").apply { writeBytes(ByteArray(10)) }
        File(tmp.root, "DC_20261221_120742.gpx").writeText("<gpx/>")
        val html = SharePage.html(listOf(video), emptyList(), "abc123")
        assertTrue(html.contains("href=\"/f/proteges/DC_20261221_120742.mp4?k=abc123\""))
        assertTrue(html.contains("href=\"/f/proteges/DC_20261221_120742.gpx?k=abc123\""))
        assertTrue(html.contains("21/12/2026 à 12:07"))
        assertTrue(html.contains("Boucle (effacés au fur et à mesure) (0)"))
    }

    @Test
    fun `adresse IP lisible`() {
        // 192.168.1.23 tel que l'API Wi-Fi d'Android le donne (octets à l'envers)
        val ip = 23 shl 24 or (1 shl 16) or (168 shl 8) or 192
        assertEquals("192.168.1.23", SharePage.ipToString(ip))
    }
}
