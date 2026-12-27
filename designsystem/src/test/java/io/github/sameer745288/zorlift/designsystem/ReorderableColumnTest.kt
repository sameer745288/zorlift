package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReorderableColumnTest {
    @get:Rule
    val compose = createComposeRule()

    private var items by mutableStateOf(listOf("a", "b", "c"))
    private val moves = mutableListOf<Pair<Int, Int>>()

    @Test
    fun `dragging moves an item past the others`() {
        show()
        drag("a", rows = 2f)
        assertEquals(listOf("b", "c", "a"), items)
        drag("c", rows = -1f)
        assertEquals(listOf("c", "b", "a"), items)
        assertEquals("One move for each drag", listOf(0 to 2, 1 to 0), moves)
    }

    @Test
    fun `a small or an endless drag stays inside the list`() {
        show()
        drag("b", rows = 0.3f)
        assertEquals(listOf("a", "b", "c"), items)
        drag("b", rows = 9f)
        assertEquals(listOf("a", "c", "b"), items)
    }

    private fun show() =
        compose.setContent {
            ReorderableColumn(
                items = items,
                key = { it },
                onMove = { from, to ->
                    moves += from to to
                    items = items.toMutableList().apply { add(to, removeAt(from)) }
                },
            ) { order, index, handle -> Text(order[index], handle.size(50.dp)) }
        }

    private fun drag(
        item: String,
        rows: Float,
    ) {
        compose.onNodeWithText(item).performTouchInput {
            val row = height.toFloat()
            down(center)
            moveBy(Offset(0f, if (rows > 0) viewConfiguration.touchSlop else -viewConfiguration.touchSlop))
            repeat(20) { moveBy(Offset(0f, row * rows / 20)) }
            up()
        }
        compose.waitForIdle()
    }
}
