package io.github.sameer745288.zorlift

import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/** Changes an order without dragging. Leave an action out where it is not possible. */
@Composable
fun MoveMenuItems(
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onDone: () -> Unit,
) {
    listOf(R.string.move_up to onMoveUp, R.string.move_down to onMoveDown).forEach { (label, action) ->
        if (action != null) {
            DropdownMenuItem(
                text = { Text(stringResource(label)) },
                onClick = {
                    onDone()
                    action()
                },
            )
        }
    }
}
