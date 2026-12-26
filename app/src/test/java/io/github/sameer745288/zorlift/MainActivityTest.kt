package io.github.sameer745288.zorlift

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Starts the real application, so this also proves that Hilt, Room and Compose work together. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `filters the library, opens an exercise and comes back`() {
        compose.waitUntilAtLeastOneExists(hasText("Push-up"), WAIT_MS)
        compose.onNodeWithText("Barbell").performClick()
        compose.waitUntilAtLeastOneExists(hasText("Bench press"), WAIT_MS)
        compose.onNodeWithText("Push-up").assertDoesNotExist()

        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Bench press").performClick()
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitUntil(WAIT_MS) {
            compose.mainClock.advanceTimeByFrame()
            compose.onAllNodes(hasText("Works chest, triceps")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Animated figure doing the bench press").assertIsDisplayed()
        compose.onNodeWithText("Top").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithContentDescription("Bench press, top position").assertIsDisplayed()
        compose.mainClock.autoAdvance = true

        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitUntilAtLeastOneExists(hasText("7 exercises"), WAIT_MS)
    }

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
