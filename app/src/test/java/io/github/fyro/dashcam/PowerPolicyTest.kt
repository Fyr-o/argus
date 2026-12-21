package io.github.fyro.dashcam

import io.github.fyro.dashcam.PowerPolicy.Verdict
import org.junit.Assert.assertEquals
import org.junit.Test

class PowerPolicyTest {

    @Test
    fun seuils() {
        assertEquals(Verdict.OK, PowerPolicy.evaluate(35f, 80, true))
        assertEquals(Verdict.WARM, PowerPolicy.evaluate(46f, 80, true))
        assertEquals(Verdict.STOP_OVERHEAT, PowerPolicy.evaluate(55f, 80, true))
        assertEquals(Verdict.STOP_LOW_BATTERY, PowerPolicy.evaluate(30f, 8, false))
        assertEquals(Verdict.OK, PowerPolicy.evaluate(30f, 8, true))
        assertEquals(Verdict.OK, PowerPolicy.evaluate(null, null, false))
    }
}
