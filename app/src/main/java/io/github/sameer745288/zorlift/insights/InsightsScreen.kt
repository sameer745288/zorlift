package io.github.sameer745288.zorlift.insights

import androidx.annotation.PluralsRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.planning.ENOUGH_WEEKLY_SETS
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.exercise.label
import io.github.sameer745288.zorlift.planner.names
import io.github.sameer745288.zorlift.planner.wordCount

@Composable
fun InsightsScreen(
    onBack: () -> Unit,
    onRoutine: (id: String) -> Unit,
    onPlan: (id: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InsightsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        Column(
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenEdge)
                .padding(bottom = Spacing.xxl),
        ) {
            BackButton(onBack)
            Text(
                text = stringResource(R.string.insights_title),
                style = ZorliftType.title,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.insights_text),
                style = ZorliftType.sub,
                color = ZorliftTheme.colors.mut,
                modifier = Modifier.padding(top = 6.dp, bottom = Spacing.xl),
            )
            state?.week?.let { WeeklySets(it, onRoutine, onPlan) }
        }
    }
}

@Composable
private fun WeeklySets(
    week: PlannedSets,
    onRoutine: (String) -> Unit,
    onPlan: (String) -> Unit,
) = ZorliftCard(Modifier.fillMaxWidth()) {
    Text(title(week), style = ZorliftType.card, modifier = Modifier.semantics { heading() })
    Text(
        text = stringResource(R.string.insights_weekly_sets, ENOUGH_WEEKLY_SETS),
        color = ZorliftTheme.colors.mut,
        modifier = Modifier.padding(top = 4.dp, bottom = Spacing.m),
    )
    val longest = maxOf(LEAST_SCALE, week.groups.maxOf { it.sets })
    week.groups.forEach { GroupRow(it, longest) }
    val least = week.least.firstOrNull() ?: return@ZorliftCard
    val routine = week.routineId
    StrongButton(
        text =
            if (routine == null) {
                stringResource(R.string.review_change)
            } else {
                pluralStringResource(least.moreSets, week.missing, week.missing)
            },
        onClick = { if (routine == null) onPlan(week.planId) else onRoutine(routine) },
        modifier = Modifier.padding(top = 14.dp),
    )
}

@Composable
private fun title(week: PlannedSets): String =
    when (week.least.size) {
        0 -> stringResource(R.string.review_balanced)

        // None gets less than the others.
        week.groups.size -> pluralStringResource(R.plurals.review_low, week.least.wordCount, week.least.names())

        else -> pluralStringResource(R.plurals.insights_least, week.least.wordCount, week.least.names())
    }

@Composable
private fun GroupRow(
    row: GroupSets,
    longest: Int,
) {
    val scale = LocalDensity.current.fontScale
    val sets = pluralStringResource(R.plurals.sets, row.sets, row.sets)
    val name: @Composable (Modifier) -> Unit = { Text(stringResource(row.group.label), it) }
    val number: @Composable (Modifier) -> Unit = {
        Text(
            text = "${row.sets}",
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = it.semantics { contentDescription = sets },
        )
    }
    val whole = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
    if (scale > 1.3f) {
        Column(whole.padding(vertical = 6.dp), Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth()) {
                name(Modifier.weight(1f))
                number(Modifier)
            }
            Bar(row, longest, Modifier.fillMaxWidth())
        }
    } else {
        Row(whole.heightIn(min = 30.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            name(Modifier.width(82.dp * scale))
            Bar(row, longest, Modifier.weight(1f))
            number(Modifier.widthIn(min = 24.dp * scale))
        }
    }
}

@Composable
private fun Bar(
    row: GroupSets,
    longest: Int,
    modifier: Modifier,
) = Box(modifier.height(BarHeight).background(ZorliftTheme.colors.surf, CircleShape)) {
    if (row.sets > 0) {
        Box(
            Modifier
                .fillMaxWidth(row.sets.toFloat() / longest)
                .widthIn(min = BarHeight)
                .height(BarHeight)
                .background(if (row.isLow) ZorliftTheme.colors.bar else ZorliftTheme.colors.acc, CircleShape),
        )
    }
}

private val BarHeight = 16.dp

/** A bar for this many sets is full, so that a light week does not look like a heavy one. */
private const val LEAST_SCALE = 18

/** For example "Add 2 leg sets a week". */
@get:PluralsRes
private val MuscleGroup.moreSets: Int
    get() =
        when (this) {
            MuscleGroup.CHEST -> R.plurals.insights_more_chest
            MuscleGroup.BACK -> R.plurals.insights_more_back
            MuscleGroup.LEGS -> R.plurals.insights_more_legs
            MuscleGroup.SHOULDERS -> R.plurals.insights_more_shoulders
            MuscleGroup.ARMS -> R.plurals.insights_more_arms
            MuscleGroup.CORE -> R.plurals.insights_more_core
        }
