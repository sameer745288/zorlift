package io.github.sameer745288.zorlift.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NumberStepperTest {
    @get:Rule
    val compose = createComposeRule()

    private var reps by mutableIntStateOf(8)

    @Before
    fun show() {
        compose.setContent {
            ZorliftTheme {
                NumberStepper(
                    value = reps.toString(),
                    unit = "reps",
                    labels = StepperLabels(decrease = "Less reps", increase = "More reps", type = "Type reps"),
                    onDecrease = { reps-- },
                    onIncrease = { reps++ },
                    onTyped = { text -> text.toIntOrNull()?.let { reps = it } },
                )
            }
        }
    }

    @Test
    fun `one tap is one step`() {
        compose.onNodeWithContentDescription("More reps").performClick()
        compose.onNodeWithText("9", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Less reps").performClick()
        compose.onNodeWithContentDescription("Less reps").performClick()
        assertEquals(7, reps)
    }

    @Test
    fun `the number is read out once it changes`() {
        val speaks = SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)
        compose.onNode(speaks, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("More reps").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNode(speaks, useUnmergedTree = true).assertTextEquals("9")
        compose.onNodeWithContentDescription("Less reps").performClick()
        compose.onNode(speaks, useUnmergedTree = true).assertTextEquals("8")
    }

    @Test
    fun `holding repeats, and letting go adds nothing`() {
        val more = compose.onNodeWithContentDescription("More reps")
        compose.mainClock.autoAdvance = false
        more.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(1_500)
        val whileHeld = reps
        assertTrue("Only reached $whileHeld", whileHeld > 12)
        more.performTouchInput { up() }
        compose.mainClock.advanceTimeBy(500)
        assertEquals(whileHeld, reps)

        compose.mainClock.autoAdvance = true
        more.performClick()
        assertEquals(whileHeld + 1, reps)
    }

    @Test
    fun `a typed number counts before the keyboard closes`() {
        compose.onNodeWithText("8", substring = true).performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("12")
        compose.runOnIdle { assertEquals(12, reps) }
    }

    @Test
    fun `text that is not a number changes nothing`() {
        compose.onNodeWithText("8", substring = true).performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("")
        compose.runOnIdle { assertEquals(8, reps) }
    }
}
