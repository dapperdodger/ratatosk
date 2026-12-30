package app.ratatosk.ui

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class FirstScreenTest {
    private fun first(lastOpened: String?, vararg guides: Long, crashed: Boolean = false) = runBlocking { firstScreen(lastOpened, crashed) { it in guides } }

    @Test fun opensTheLastGuide() = assertEquals(Screen.Guide(3), first("guide:3", 2, 3))
    @Test fun goesHomeAfterACrash() = assertEquals(Screen.Home, first("guide:3", 2, 3, crashed = true))
    @Test fun goesHomeWithoutALastGuide() = assertEquals(Screen.Home, first(null, 2, 3))
    @Test fun goesHomeIfTheLastGuideWasDeleted() = assertEquals(Screen.Home, first("guide:3", 2))
    @Test fun goesHomeIfTheSettingMakesNoSense() = assertEquals(Screen.Home, first("guide:x", 2))
    @Test fun screensSurviveBeingSaved() =
        listOf(Screen.Home, Screen.About, Screen.Guide(7)).forEach { assertEquals(it, Screen.fromKey(it.key)) }
}
