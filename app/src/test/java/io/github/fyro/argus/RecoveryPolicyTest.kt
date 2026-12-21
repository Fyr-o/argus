package io.github.fyro.argus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecoveryPolicyTest {

    @Test
    fun delaysGrowThenStayAtMaximum() {
        val p = RecoveryPolicy(longArrayOf(1, 2, 3), maxAttempts = 5)
        assertEquals(listOf(1L, 2L, 3L, 3L, 3L), List(5) { p.nextDelayMs() })
        assertNull(p.nextDelayMs())
    }

    @Test
    fun healthySegmentResetsAttempts() {
        val p = RecoveryPolicy(longArrayOf(1, 2, 3), maxAttempts = 2)
        p.nextDelayMs()
        p.nextDelayMs()
        assertNull(p.nextDelayMs())
        p.onHealthy()
        assertEquals(0, p.attempts)
        assertEquals(1L, p.nextDelayMs())
    }
}
