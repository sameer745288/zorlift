package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val DOUBLE_TAP_MS = 600L

/**
 * Says what was just deleted and offers to put it back.
 * It comes a moment late, because it often covers the delete button and a double tap must not take that back.
 * Then it stays for ten seconds, or longer if the user asked Android for more time to read.
 */
@Composable
fun UndoBar(
    text: String,
    undo: String,
    onUndo: () -> Unit,
    onGone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val host = remember { SnackbarHostState() }
    val currentOnUndo by rememberUpdatedState(onUndo)
    val currentOnGone by rememberUpdatedState(onGone)
    LaunchedEffect(text) {
        delay(DOUBLE_TAP_MS)
        when (host.showSnackbar(text, actionLabel = undo, duration = SnackbarDuration.Long)) {
            SnackbarResult.ActionPerformed -> currentOnUndo()
            SnackbarResult.Dismissed -> currentOnGone()
        }
    }
    val colors = ZorliftTheme.colors
    SnackbarHost(host, modifier) { data ->
        Snackbar(
            snackbarData = data,
            // Round at the ends, and still wide enough for a long text on three lines.
            shape = RoundedCornerShape(Radius.card),
            containerColor = colors.ink,
            contentColor = colors.bg,
            // Lime cannot be read on the pale bar of the dark theme.
            actionColor = if (colors.ink.luminance() > 0.5f) colors.on else colors.acc,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}
