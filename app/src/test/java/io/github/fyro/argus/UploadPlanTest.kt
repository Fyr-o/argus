package io.github.fyro.argus

import org.junit.Assert.assertEquals
import org.junit.Test

class UploadPlanTest {

    private fun f(name: String, size: Long = 10) = UploadPlan.Local(name, size)

    @Test
    fun picksUnsentClipsOldestFirstVideoBeforeTrack() {
        val files = listOf(
            f("DC_20261221_120742.gpx"),
            f("DC_20261221_120742.mp4"),
            f("DC_20261220_080000.mp4"),
            f("DC_20261219_070000.mp4"),
        )
        val sent = setOf("DC_20261219_070000.mp4")
        assertEquals(
            listOf("DC_20261220_080000.mp4", "DC_20261221_120742.mp4", "DC_20261221_120742.gpx"),
            UploadPlan.select(files, sent).map { it.name },
        )
    }

    @Test
    fun ignoresOtherFilesEmptyFilesAndLeftovers() {
        val files = listOf(
            f("notes.txt"),
            f("DC_20261221_120742.mp4", size = 0),
            f("DC_20261221_120742.mp4.part"),
            f("../DC_20261221_120742.mp4"),
        )
        assertEquals(emptyList<UploadPlan.Local>(), UploadPlan.select(files, emptySet()))
    }
}
