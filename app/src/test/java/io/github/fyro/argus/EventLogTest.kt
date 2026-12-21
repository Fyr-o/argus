package io.github.fyro.argus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.TimeZone

class EventLogTest {

    private fun tempFile() = File.createTempFile("journal", ".txt").apply { delete(); deleteOnExit() }

    private val fixedClock: () -> Long = {
        Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 21, 14, 3, 5) }.timeInMillis
    }

    @Test
    fun writesDatedLines() {
        val log = EventLog(tempFile(), clock = fixedClock)
        log.write("Enregistrement démarré")
        log.write("Choc détecté")
        assertEquals(
            listOf("21/12/2026 14:03:05  Enregistrement démarré", "21/12/2026 14:03:05  Choc détecté"),
            log.tail(10),
        )
    }

    @Test
    fun includesErrorAndShortStack() {
        val log = EventLog(tempFile(), clock = fixedClock)
        log.write("Caméra plantée", IllegalStateException("plus de caméra"))
        val lines = log.tail(20)
        assertTrue(lines[1].contains("IllegalStateException : plus de caméra"))
        assertTrue(lines.size in 3..8)
    }

    @Test
    fun trimsWhenTooBig() {
        val f = tempFile()
        val log = EventLog(f, maxBytes = 1_000, clock = fixedClock)
        repeat(200) { log.write("événement $it") }
        assertTrue(f.length() < 1_200)
        assertTrue(log.tail(1).single().endsWith("événement 199"))
    }

    @Test
    fun tailOfMissingFileIsEmpty() {
        assertEquals(emptyList<String>(), EventLog(tempFile()).tail(5))
    }
}
