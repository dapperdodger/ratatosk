package app.ratatosk.navigate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PadScrollTest {
    @Test fun stickDeadZone() {
        for (value in listOf(0f, 0.19f, -0.19f)) assertEquals(0f, stickSpeed(value))
        assertTrue(stickSpeed(0.3f) > 0f && stickSpeed(-0.3f) < 0f)
        assertEquals(1f, stickSpeed(1f), 0.001f)
        assertEquals(-1f, stickSpeed(-1f), 0.001f)
    }
}
