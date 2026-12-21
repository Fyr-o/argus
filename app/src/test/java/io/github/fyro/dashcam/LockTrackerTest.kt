package io.github.fyro.dashcam

import org.junit.Assert.assertEquals
import org.junit.Test

class LockTrackerTest {

    @Test
    fun `protège le segment en cours et le suivant, pas au-delà`() {
        val tracker = LockTracker()
        tracker.onLockRequested()
        assertEquals(listOf(true, true, false), List(3) { tracker.shouldLockFinalizedSegment() })
    }

    @Test
    fun `sans demande, rien n'est protégé`() {
        val tracker = LockTracker()
        assertEquals(false, tracker.shouldLockFinalizedSegment())
    }

    @Test
    fun `un second choc prolonge la protection`() {
        val tracker = LockTracker()
        tracker.onLockRequested()
        tracker.shouldLockFinalizedSegment()
        tracker.onLockRequested()
        assertEquals(listOf(true, true, false), List(3) { tracker.shouldLockFinalizedSegment() })
    }
}
