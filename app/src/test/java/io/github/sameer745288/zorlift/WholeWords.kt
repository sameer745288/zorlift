package io.github.sameer745288.zorlift

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertEquals

/** No text on the screen is cut off, and no word goes on in the next line. */
internal fun ComposeTestRule.assertWordsAreWhole() {
    val problems =
        onAllNodes(isRoot(), useUnmergedTree = true)
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
            .flatMap { it.layouts() }
            .mapNotNull { layout -> layout.problem()?.let { "${layout.layoutInput.text}: $it" } }
    assertEquals("Text that does not fit", emptyList<String>(), problems.distinct())
}

private fun TextLayoutResult.problem(): String? {
    val text = layoutInput.text
    val isOneLine = !layoutInput.softWrap || layoutInput.maxLines == 1
    // Less than a whole pixel or two is lost to rounding.
    val isTooWide = isOneLine && multiParagraph.maxIntrinsicWidth > size.width + 3
    val isTooHigh = multiParagraph.didExceedMaxLines || multiParagraph.height > size.height + 3
    val ends = (0 until lineCount - 1).map { getLineEnd(it) }.filter { it in 1 until text.length }
    return when {
        isTooWide || isTooHigh -> "cut off"
        ends.any { text[it - 1].isLetter() && text[it].isLetter() } -> "broken in the middle of a word"
        else -> null
    }
}

private fun SemanticsNode.layouts(): List<TextLayoutResult> {
    val own = mutableListOf<TextLayoutResult>()
    config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(own)
    return own + children.flatMap { it.layouts() }
}
