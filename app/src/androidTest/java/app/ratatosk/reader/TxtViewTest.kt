package app.ratatosk.reader

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import app.ratatosk.data.Place
import app.ratatosk.data.Prefs
import app.ratatosk.reader.txt.TxtDocument
import app.ratatosk.reader.txt.TxtState
import app.ratatosk.reader.txt.TxtView
import app.ratatosk.ui.RatatoskTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TxtViewTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private var font by mutableIntStateOf(14)
    private var wrap by mutableStateOf(false)

    /** Lines of very different lengths, so wrapping changes their heights a lot. */
    private val doc = TxtDocument(List(2_000) { "Line $it " + "word ".repeat(it % 60) })

    private fun show(place: Place) = TxtState(place).also { state ->
        compose.setContent { RatatoskTheme { TxtView(doc, state, font, wrap) } }
        compose.waitForIdle()
    }

    private fun assertAt(unit: Int, offset: Float, state: TxtState) {
        compose.waitForIdle()
        assertEquals(unit, state.place.unit)
        assertEquals(offset, state.place.offset, 0.05f)
    }

    @Test fun opensAtAPlace() = assertAt(1_234, 0.5f, show(Place(0, 1_234, 0.5f)))

    @Test fun aPlacePastTheEndOpensTheEnd() {
        val state = show(Place(0, 9_999))
        assertEquals(true, state.place.unit in 1_900..1_999)
    }

    @Test fun fontChangeKeepsTopLine() {
        val state = show(Place(0, 1_234, 0.5f))
        for (size in listOf(32, 8, 14)) { font = size; assertAt(1_234, 0.5f, state) }
    }

    @Test fun wrapChangeKeepsTopLine() {
        val state = show(Place(0, 1_259, 0.25f))
        for (on in listOf(true, false, true)) { wrap = on; assertAt(1_259, 0.25f, state) }
    }

    /** Most text guides are 79 or 80 columns wide. The Thor's bottom screen is 538 dp wide. */
    @Test fun eightyColumnsFitTheThorAtTheUsualSize() {
        compose.setContent {
            RatatoskTheme {
                Box(Modifier.requiredWidth(538.dp)) { TxtView(TxtDocument(listOf("x".repeat(80))), TxtState(Place()), Prefs().fontSp, false) }
            }
        }
        val sideways = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange))
            .fetchSemanticsNode().config[SemanticsProperties.HorizontalScrollAxisRange]
        assertEquals(0f, sideways.maxValue())
    }
}
