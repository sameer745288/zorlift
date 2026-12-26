package io.github.sameer745288.zorlift.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ZorliftColorsTest {
    @Test
    fun textIsReadableInLight() = assertTextIsReadable(LightColors)

    @Test
    fun textIsReadableInDark() = assertTextIsReadable(DarkColors)

    private fun assertTextIsReadable(colors: ZorliftColors) =
        with(colors) {
            val pairs =
                listOf(bg, card, surf, food, water).flatMap { listOf(ink to it, mut to it) } +
                    listOf(hi to card, on to acc, bg to ink)
            pairs.forEach { (text, background) ->
                val ratio = contrast(text, background)
                assertTrue("$text on $background is only $ratio to 1", ratio >= 4.5f)
            }
        }

    private fun contrast(
        a: Color,
        b: Color,
    ): Float {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
