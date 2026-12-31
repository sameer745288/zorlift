package io.github.sameer745288.zorlift.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics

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

/** Like [spokenOnChange], but it cuts off what is being read. Only for what cannot wait. */
fun Modifier.spokenAtOnce(): Modifier = semantics { liveRegion = LiveRegionMode.Assertive }
