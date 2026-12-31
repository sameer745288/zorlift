package io.github.sameer745288.zorlift.progress

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.domain.training.Milestone
import io.github.sameer745288.zorlift.domain.training.MilestoneKind
import io.github.sameer745288.zorlift.domain.training.Milestones
import io.github.sameer745288.zorlift.spokenWeight
import io.github.sameer745288.zorlift.weightNumber
import io.github.sameer745288.zorlift.weightText

private const val IN_A_ROW = 3

/** The last three that were reached, and below them the three that are closest. */
@Composable
internal fun MilestoneBadges(
    milestones: Milestones,
    modifier: Modifier = Modifier,
) = Column(modifier) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.l),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.milestones_title),
            style = ZorliftType.section,
            modifier = Modifier.semantics { heading() },
        )
        if (milestones.reached.isNotEmpty()) {
            Text(
                text = stringResource(R.string.milestones_count, milestones.reached.size),
                color = ZorliftTheme.colors.mut,
            )
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxl)) {
        Badges(milestones.reached.takeLast(IN_A_ROW), isReached = true)
        Badges(milestones.next.take(IN_A_ROW), isReached = false)
    }
}

@Composable
private fun Badges(
    milestones: List<Milestone>,
    isReached: Boolean,
) {
    if (milestones.isEmpty()) return
    if (isTight()) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
            milestones.forEach { milestone ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Badge(milestone, isReached)
                    Name(milestone, isReached)
                }
            }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
            milestones.forEach { milestone ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    Badge(milestone, isReached)
                    Name(milestone, isReached, TextAlign.Center)
                }
            }
            repeat(IN_A_ROW - milestones.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** Repeats the number of the name, so it can stay small with large text and is not read aloud. */
@Composable
private fun Badge(
    milestone: Milestone,
    isReached: Boolean,
) {
    val colors = ZorliftTheme.colors
    val density = LocalDensity.current
    Surface(
        shape = CircleShape,
        color = if (isReached) colors.acc else colors.surf,
        contentColor = if (isReached) colors.on else colors.mut,
        border = BorderStroke(8.dp, if (isReached) colors.hi else colors.line),
        modifier = Modifier.size(84.dp).clearAndSetSemantics {},
    ) {
        Box(contentAlignment = Alignment.Center) {
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.3f)),
            ) {
                Text(
                    text =
                        when (milestone.kind) {
                            MilestoneKind.WORKOUTS, MilestoneKind.WEEKS_IN_A_ROW -> milestone.goal.toString()
                            else -> weightNumber(milestone.goal)
                        },
                    style = ZorliftType.heading,
                )
            }
        }
    }
}

@Composable
private fun Name(
    milestone: Milestone,
    isReached: Boolean,
    textAlign: TextAlign? = null,
) {
    val spoken = milestone.inWords(isReached) { spokenWeight(it) }
    val reached = stringResource(R.string.milestones_reached)
    Text(
        text = milestone.inWords(isReached) { weightText(it) },
        // Breaks after the comma, and not in the middle of "12 to go".
        style = ZorliftType.body.copy(lineBreak = LineBreak.Heading),
        color = if (isReached) ZorliftTheme.colors.ink else ZorliftTheme.colors.mut,
        textAlign = textAlign,
        modifier =
            Modifier.semantics {
                contentDescription = spoken
                if (isReached) stateDescription = reached
            },
    )
}

/** For example "100 kg deadlift" and "50 workouts, 12 to go". */
@Composable
private fun Milestone.inWords(
    isReached: Boolean,
    weight: @Composable (grams: Int) -> String,
): String {
    val name =
        when (kind) {
            MilestoneKind.WORKOUTS -> {
                val text = if (isReached) R.plurals.milestone_workouts_reached else R.plurals.milestone_workouts
                pluralStringResource(text, goal, goal)
            }

            MilestoneKind.WEEKS_IN_A_ROW -> {
                pluralStringResource(R.plurals.milestone_weeks, goal, goal)
            }

            MilestoneKind.BENCH_PRESS -> {
                stringResource(R.string.milestone_bench, weight(goal))
            }

            MilestoneKind.BACK_SQUAT -> {
                stringResource(R.string.milestone_squat, weight(goal))
            }

            MilestoneKind.DEADLIFT -> {
                stringResource(R.string.milestone_deadlift, weight(goal))
            }
        }
    if (isReached) return name
    val left =
        when (kind) {
            MilestoneKind.WORKOUTS, MilestoneKind.WEEKS_IN_A_ROW -> left.toString()
            else -> weight(left)
        }
    return stringResource(R.string.milestone_left, name, left)
}
