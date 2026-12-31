package io.github.sameer745288.zorlift.workout

import android.Manifest
import android.app.Application
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class LockScreenQuestionTest {
    @get:Rule
    val compose = createComposeRule()

    private val android = SlowAndroid()
    private val answers = mutableListOf<Boolean>()

    @Test
    fun `a yes counts when the rest ends while Android still asks`() {
        var isResting by mutableStateOf(true)
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides android) {
                ZorliftTheme { LockScreenQuestion(isResting, onAnswer = answers::add) }
            }
        }
        compose.mainClock.advanceTimeBy(2 * DOUBLE_TAP_MS)
        compose.onNodeWithText("Yes, show it").performClick()
        compose.runOnIdle {
            assertEquals(
                listOf(Manifest.permission.POST_NOTIFICATIONS),
                android.asked.values.toList(),
            )
        }

        isResting = false
        compose.onNodeWithText("Yes, show it").assertDoesNotExist()
        compose.runOnIdle { android.asked.keys.forEach { android.activityResultRegistry.dispatchResult(it, true) } }
        assertEquals(listOf(true), answers)
    }

    /** Answers when the test wants it to. */
    private class SlowAndroid : ActivityResultRegistryOwner {
        val asked = mutableMapOf<Int, Any?>()

        override val activityResultRegistry =
            object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(
                    requestCode: Int,
                    contract: ActivityResultContract<I, O>,
                    input: I,
                    options: ActivityOptionsCompat?,
                ) {
                    asked[requestCode] = input
                }
            }
    }
}
