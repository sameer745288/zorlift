package io.github.sameer745288.zorlift

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.unit.toSize
import org.junit.Assert.assertEquals

/** Drawn 48 dp, less what is lost to whole pixels. */
private const val LEAST_TOUCH_DP = 47.5f

/** Material draws these on a sheet itself, and names them without a role. */
private val OfMaterial = setOf("Close sheet", "Drag handle")

/**
 * Everything that can be tapped has a name, says what it is and is large enough, so that the page also works for
 * somebody who hears it. Looks at what is on the screen now.
 */
internal fun ComposeTestRule.assertPageCanBeHeard() {
    val problems =
        onAllNodes(isRoot())
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
            .flatMap { it.withChildren() }
            .filter { SemanticsActions.OnClick in it.config || SemanticsActions.SetText in it.config }
            .mapNotNull { node ->
                node.problem()?.let { "${node.spokenName().ifEmpty { "At ${node.boundsInRoot}" }}: $it" }
            }
    val saidTwice =
        onAllNodes(isRoot(), useUnmergedTree = true)
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
            .flatMap { it.withChildren() }
            .mapNotNull { it.saidTwice() }
    assertEquals(
        "Hard to use for somebody who hears the page",
        emptyList<String>(),
        problems.distinct() + saidTwice + labelsReadTwice() + noPageName(),
    )
}

/** Without a name, TalkBack says only "Zorlift" when the page opens. A timer has a heading that is read by itself. */
private fun ComposeTestRule.noPageName(): List<String> {
    val nodes = onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().flatMap { it.withChildren() }
    val hasName =
        nodes.map { it.config }.any {
            SemanticsProperties.PaneTitle in it ||
                (SemanticsProperties.Heading in it && SemanticsProperties.LiveRegion in it)
        }
    return if (hasName) emptyList() else listOf("The page has no name: ${nodes.map { it.spokenName() }.take(12)}")
}

/** What a field is for belongs to the field. The same words above it are for the eye, unless they are the heading. */
private fun ComposeTestRule.labelsReadTwice(): List<String> {
    val (fields, others) =
        onAllNodes(isRoot())
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
            .flatMap { it.withChildren() }
            .partition { SemanticsActions.SetText in it.config }
    val labels = fields.mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() }
    return others
        .filter { SemanticsProperties.Heading !in it.config }
        .map { it.spokenName() }
        .filter { it in labels }
        .map { "$it: also reads the label of its field" }
}

private fun SemanticsNode.problem(): String? {
    val name = spokenName()
    val isField = SemanticsActions.SetText in config
    val hasLabel = config.getOrNull(SemanticsActions.OnClick)?.label != null
    return when {
        isField -> "a field without a label".takeIf { SemanticsProperties.ContentDescription !in config }
        name.isEmpty() -> "no name"
        name.none(Char::isLetter) && !hasLabel -> "only a number or a sign"
        SemanticsProperties.Role !in config && name !in OfMaterial -> "no role"
        isTooSmall() -> "too small to tap"
        else -> null
    }
}

/** TalkBack reads a description, and then the texts that are still inside. */
private fun SemanticsNode.saidTwice(): String? {
    val description = config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
    // What is written in an empty field is an example of what to type.
    val isField = SemanticsActions.SetText in config
    if (description == null || config.isClearingSemantics || isField) return null
    val inside = children.flatMap { it.withChildren() }.map { it.spokenName() }.filter(String::isNotEmpty)
    return if (inside.isEmpty()) null else "$description: also reads $inside"
}

private fun SemanticsNode.isTooSmall(): Boolean {
    // What is half scrolled away is not small.
    val isWhole = boundsInRoot.width >= size.toSize().width - 1 && boundsInRoot.height >= size.toSize().height - 1
    val least = LEAST_TOUCH_DP * layoutInfo.density.density
    return isWhole && (touchBoundsInRoot.width < least || touchBoundsInRoot.height < least)
}

private fun SemanticsNode.spokenName(): String =
    listOfNotNull(
        config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(),
        config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text },
    ).filter(String::isNotBlank).joinToString()

/** Without what is silenced. */
private fun SemanticsNode.withChildren(): List<SemanticsNode> =
    listOf(this) + if (config.isClearingSemantics) emptyList() else children.flatMap { it.withChildren() }
