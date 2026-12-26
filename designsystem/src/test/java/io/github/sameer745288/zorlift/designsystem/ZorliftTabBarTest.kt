package io.github.sameer745288.zorlift.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ZorliftTabBarTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `tapping a tab selects it and says so`() {
        var selected by mutableIntStateOf(0)
        compose.setContent {
            ZorliftTheme {
                ZorliftTabBar(
                    tabs =
                        listOf(
                            ZorliftTab("Home", R.drawable.ic_tab_home),
                            ZorliftTab("Workout", R.drawable.ic_tab_workout),
                        ),
                    selected = selected,
                    onSelect = { selected = it },
                )
            }
        }
        compose.onNodeWithText("Home").assertIsSelected()
        compose.onNodeWithText("Workout").performClick()
        compose.onNodeWithText("Workout").assertIsSelected()
        compose.onNodeWithText("Home").assertIsNotSelected()
    }
}
