package io.github.sameer745288.zorlift.designsystem

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FigureTest {
    private fun figure(layer: String) =
        """
        { "loopSeconds": 3.7, "thumbnail": "10 20 30 40", "stills": [],
          "animated": { "viewBox": "0 8 372 252", "label": "A figure", "layers": [$layer] } }
        """

    @Test
    fun `reads a moving line`() {
        val figure =
            Figure.parse(
                figure(
                    """
                    { "type": "polyline", "points": "0,0 10,-5.5", "stroke": "${'$'}ink", "stroke-width": "4",
                      "animate": [{ "attribute": "points", "keyTimes": [0, 0.5, 1],
                                    "values": ["0,0 10,-5.5", "4,8 10,-5.5", "0,0 10,-5.5"] }] }
                    """,
                ),
            )
        val points = (figure.moving.layers.single() as FigureLayer.Lines).points
        assertArrayEquals(floatArrayOf(0f, 0f, 10f, -5.5f), points.at(0f), 0.001f)
        assertArrayEquals(floatArrayOf(2f, 4f, 10f, -5.5f), points.at(0.25f), 0.001f)
        assertArrayEquals(floatArrayOf(4f, 8f, 10f, -5.5f), points.at(0.5f), 0.001f)
        assertArrayEquals(floatArrayOf(0f, 0f, 10f, -5.5f), points.at(1f), 0.001f)
        assertEquals(260f, figure.moving.box.bottom)
        assertEquals(40f, figure.thumbnailBox.right)
    }

    @Test
    fun `refuses what it can not draw`() {
        val broken =
            listOf(
                """{ "type": "text" }""",
                """{ "type": "circle", "r": "4", "fill": "#FF0000" }""",
                """{ "type": "g", "transform": "skewX(4)", "children": [] }""",
                """
                { "type": "polyline", "points": "0,0 1,1",
                  "animate": [{ "attribute": "points", "keyTimes": [0, 1], "values": ["0,0 1,1"] }] }
                """,
            )
        broken.forEach { assertThrows(it, IllegalArgumentException::class.java) { Figure.parse(figure(it)) } }
    }
}
