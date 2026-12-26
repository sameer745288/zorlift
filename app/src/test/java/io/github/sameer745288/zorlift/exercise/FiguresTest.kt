package io.github.sameer745288.zorlift.exercise

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FiguresTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `every figure in the catalogue can be drawn`() =
        runTest {
            val ids =
                context.assets
                    .list("demos")
                    .orEmpty()
                    .map { it.removeSuffix(".json") }
            assertTrue(ids.isNotEmpty())
            val figures = Figures(context)
            ids.forEach { id ->
                val figure = figures.load(id)
                assertEquals(id, if (id == "plank") 0 else 2, figure.stills.size)
                assertTrue(id, figure.loopSeconds > 0 && figure.moving.label.isNotBlank())
            }
        }
}
