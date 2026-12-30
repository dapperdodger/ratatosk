package app.ratatosk.navigate

import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PadScrollTest {
    private val pad = PadScroll()
    private val guide = object : PadScroll.Target {
        override fun step(direction: Int) {}
        override fun chapter(forward: Boolean) {}
    }

    private fun stick(value: Float, action: Int = MotionEvent.ACTION_MOVE) {
        val finger = MotionEvent.PointerProperties().apply { id = 0 }
        val at = MotionEvent.PointerCoords().apply { setAxisValue(MotionEvent.AXIS_Y, value) }
        pad.onMotion(MotionEvent.obtain(0, 0, action, 1, arrayOf(finger), arrayOf(at), 0, 0, 1f, 1f, 1, 0, InputDevice.SOURCE_JOYSTICK, 0))
    }

    @Test fun stickDeadZone() {
        for (value in listOf(0f, 0.19f, -0.19f)) assertEquals(0f, stickSpeed(value))
        assertTrue(stickSpeed(0.3f) > 0f && stickSpeed(-0.3f) < 0f)
        assertEquals(1f, stickSpeed(1f), 0.001f)
        assertEquals(-1f, stickSpeed(-1f), 0.001f)
    }

    /** Whoever has the focus next gets the stick's release, so this app never hears of it. */
    @Test fun aHeldStickStopsWhenTheInputGoesElsewhere() {
        pad.target = guide
        stick(1f)
        assertEquals(1f, pad.speed, 0.001f)
        pad.target = null
        assertEquals(0f, pad.speed)

        pad.target = guide
        stick(1f)
        pad.stop()
        assertEquals(0f, pad.speed)

        stick(1f)
        stick(1f, MotionEvent.ACTION_CANCEL)
        assertEquals(0f, pad.speed)
    }
}
