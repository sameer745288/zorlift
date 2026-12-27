package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import kotlin.math.abs

/**
 * A short list that the user can put in another order.
 *
 * [row] receives the list in its current order, so that it can look at its neighbours. Give the modifier to its handle. Also offer a menu, because dragging does not work with a
 * screen reader. [onMove] is called once, when the finger lifts.
 */
@Composable
fun <T> ReorderableColumn(
    items: List<T>,
    key: (T) -> String,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    row: @Composable (items: List<T>, index: Int, handle: Modifier) -> Unit,
) {
    var order by remember(items) { mutableStateOf(items) }
    var dragged by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<String, Int>() }
    val latestItems by rememberUpdatedState(items)
    val latestOnMove by rememberUpdatedState(onMove)

    fun drag(by: Float) {
        offset += by
        val index = order.indexOfFirst { key(it) == dragged }
        if (index == -1) return
        val neighbour = if (offset > 0) index + 1 else index - 1
        val height = order.getOrNull(neighbour)?.let { heights[key(it)] } ?: return
        if (abs(offset) < height / 2) return
        order = order.toMutableList().apply { add(neighbour, removeAt(index)) }
        offset += if (neighbour > index) -height else height
    }

    fun drop() {
        val from = latestItems.indexOfFirst { key(it) == dragged }
        val to = order.indexOfFirst { key(it) == dragged }
        dragged = null
        offset = 0f
        if (from != -1 && to != -1 && from != to) latestOnMove(from, to)
    }

    Column(modifier) {
        order.forEachIndexed { index, item ->
            val id = key(item)
            key(id) {
                val isDragged = dragged == id
                val handle =
                    Modifier.pointerInput(id) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                dragged = id
                                offset = 0f
                            },
                            onDragEnd = { drop() },
                            onDragCancel = { drop() },
                        ) { change, amount ->
                            change.consume()
                            drag(amount)
                        }
                    }
                Box(
                    Modifier
                        .onSizeChanged { heights[id] = it.height }
                        .zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer { translationY = if (isDragged) offset else 0f },
                ) { row(order, index, handle) }
            }
        }
    }
}
