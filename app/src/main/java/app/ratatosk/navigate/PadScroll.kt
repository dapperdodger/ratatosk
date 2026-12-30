package app.ratatosk.navigate

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.sign

private const val DEAD_ZONE = 0.2f

/** From -1 to 1, and slow near the middle. Sticks never rest at exactly 0. */
fun stickSpeed(value: Float): Float =
    if (abs(value) < DEAD_ZONE) 0f else sign(value) * ((abs(value) - DEAD_ZONE) / (1 - DEAD_ZONE)).let { it * it }

/**
 * Scrolls the open guide with a controller, when Android gives its input to this app. While a game runs, it goes to the
 * game, so nothing may depend on this.
 */
class PadScroll {
    interface Target {
        /** Down is positive. */
        fun step(direction: Int)
        fun chapter(forward: Boolean)
    }

    /** The open guide, unless the person is typing. */
    var target: Target? = null
        set(value) { field = value; if (value == null) stop() }
    var speed by mutableFloatStateOf(0f)
        private set

    /** Whoever has the focus next gets the stick's release, so this would never hear of it. */
    fun stop() { speed = 0f }

    fun onKey(event: KeyEvent): Boolean {
        val target = target ?: return false
        val act: () -> Unit = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> { { target.step(-1) } }
            KeyEvent.KEYCODE_DPAD_DOWN -> { { target.step(1) } }
            KeyEvent.KEYCODE_BUTTON_L1 -> { { target.chapter(false) } }
            KeyEvent.KEYCODE_BUTTON_R1 -> { { target.chapter(true) } }
            else -> return false
        }
        if (event.action == KeyEvent.ACTION_DOWN) act()
        return true
    }

    fun onMotion(event: MotionEvent): Boolean {
        if (!event.isFromSource(InputDevice.SOURCE_JOYSTICK)) return false
        speed = if (target == null || event.action != MotionEvent.ACTION_MOVE) 0f else stickSpeed(event.getAxisValue(MotionEvent.AXIS_Y))
        return speed != 0f
    }
}
