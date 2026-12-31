package io.github.sameer745288.zorlift.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Compose tells a screen reader about changes every 100 ms. */
private const val AFTER_TEXT_MS = 200L

/**
 * Reads out [words] in place of what is drawn here. It belongs on the text or sign inside a button: TalkBack reads a
 * description of the button itself together with the text in it. It clears what comes after it, so it goes last.
 */
fun Modifier.spoken(words: String?): Modifier =
    if (words == null) this else clearAndSetSemantics { contentDescription = words }

/**
 * Reads out a text each time it changes. It belongs on the text itself: a group around it is not read again when only a
 * part of it is different.
 */
fun Modifier.spokenOnChange(): Modifier = semantics { liveRegion = LiveRegionMode.Polite }

/**
 * Like [spokenOnChange], but quiet until [value] is another one than at first. For a number that is there when the page
 * opens, which would be read out before the name of the page.
 */
fun Modifier.spokenOnChangeOf(value: Any?): Modifier = this then OnChangeOf(value)

private data class OnChangeOf(
    val value: Any?,
) : ModifierNodeElement<OnChangeOfNode>() {
    override fun create() = OnChangeOfNode()

    /** Only called with another value. */
    override fun update(node: OnChangeOfNode) = node.onFirstChange()
}

private class OnChangeOfNode :
    Modifier.Node(),
    SemanticsModifierNode {
    private var hasChanged = false
    private var speaking: Job? = null

    fun onFirstChange() {
        if (speaking != null) return
        speaking =
            coroutineScope.launch {
                // Together with the new text, it would be read out twice.
                delay(AFTER_TEXT_MS)
                hasChanged = true
                invalidateSemantics()
            }
    }

    override fun SemanticsPropertyReceiver.applySemantics() {
        if (hasChanged) liveRegion = LiveRegionMode.Polite
    }
}

/** Like [spokenOnChange], but it cuts off what is being read. Only for what cannot wait. */
fun Modifier.spokenAtOnce(): Modifier = semantics { liveRegion = LiveRegionMode.Assertive }
