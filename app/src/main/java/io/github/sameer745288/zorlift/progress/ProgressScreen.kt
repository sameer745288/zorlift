package io.github.sameer745288.zorlift.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.training.ExerciseHistory
import io.github.sameer745288.zorlift.domain.training.ExerciseWorkout
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.RecordedSet
import io.github.sameer745288.zorlift.domain.training.measure
import io.github.sameer745288.zorlift.domain.training.usesWeight
import io.github.sameer745288.zorlift.history.currentLocale
import io.github.sameer745288.zorlift.history.format
import io.github.sameer745288.zorlift.profile.shortDate
import io.github.sameer745288.zorlift.weightText
import io.github.sameer745288.zorlift.workout.clock
import java.time.LocalDate

@Composable
fun ProgressScreen(
    exerciseId: String,
    withOpenWorkout: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProgressViewModel =
        hiltViewModel<ProgressViewModel, ProgressViewModel.Factory>(
            creationCallback = { it.create(exerciseId, withOpenWorkout) },
        ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        LazyColumn(
            modifier =
                Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                ),
            contentPadding =
                PaddingValues(
                    start = Spacing.screenEdge,
                    end = Spacing.screenEdge,
                    bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding() + Spacing.xxl,
                ),
        ) {
            item(key = "back") { BackButton(onBack) }
            state?.let { state ->
                item(key = "chart") { Overview(state) }
                state.step?.let { step ->
                    item(key = "step") { NextStepCard(step, state.saveFailed, viewModel::answer) }
                }
                item(key = "header") { TableHeader(state.history) }
                items(state.history.workouts.asReversed(), key = { it.workoutId }) {
                    WorkoutRows(it, state.history, state.today)
                }
            }
        }
    }
}

@Composable
private fun Overview(state: ProgressState) =
    Column(Modifier.padding(bottom = Spacing.xl)) {
        Text(state.history.name, style = ZorliftType.title, modifier = Modifier.semantics { heading() })
        val measure = state.measure
        val latest = state.best.lastOrNull()
        if (measure == null || latest == null) {
            Note(stringResource(R.string.progress_no_estimate))
            return@Column
        }
        FlowRow(
            modifier = Modifier.padding(top = Spacing.s).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            itemVerticalAlignment = Alignment.Bottom,
        ) {
            Text(measure.number(latest.value), style = ZorliftType.soloNumber)
            Column(Modifier.padding(bottom = Spacing.s)) {
                Text(measure.meaning(state.history.loadType), style = ZorliftType.sub)
                state.gain?.let {
                    Text(
                        text =
                            stringResource(
                                R.string.progress_gain,
                                measure.amount(it),
                                shortDate(state.best.first().date, state.today),
                            ),
                        style = ZorliftType.sub,
                        color = ZorliftTheme.colors.mut,
                    )
                }
            }
        }
        if (state.best.size > 1) {
            ProgressChart(measure, state.best, state.today, Modifier.padding(top = Spacing.xl))
        } else {
            Note(stringResource(R.string.progress_one_workout))
        }
    }

@Composable
private fun Note(text: String) =
    ZorliftCard(Modifier.fillMaxWidth().padding(top = Spacing.l)) { Text(text, color = ZorliftTheme.colors.mut) }

@Composable
private fun TableHeader(history: ExerciseHistory) =
    // A screen reader hears the unit in every row.
    Row(Modifier.padding(vertical = Spacing.s).clearAndSetSemantics {}) {
        Cell(stringResource(R.string.progress_date), FontWeight.Medium)
        if (history.hasWeights) Cell(stringResource(R.string.progress_weight), FontWeight.Medium)
        val isTimed = history.logType == LogType.TIME
        Cell(
            text = stringResource(if (isTimed) R.string.progress_time else R.string.progress_reps),
            weight = FontWeight.Medium,
            align = TextAlign.End,
        )
    }

/** One line for each weight, so that the reps always belong to the weight next to them. */
@Composable
private fun WorkoutRows(
    workout: ExerciseWorkout,
    history: ExerciseHistory,
    today: LocalDate,
) {
    HorizontalDivider(color = ZorliftTheme.colors.line)
    Column(Modifier.padding(vertical = Spacing.m).semantics(mergeDescendants = true) {}) {
        val parts = if (workout.date.year == today.year) "dMMM" else "dMMMyyyy"
        workout.sets.byWeight(history.hasWeights).forEachIndexed { index, (grams, sets) ->
            Row {
                Cell(if (index == 0) workout.date.format(parts, currentLocale()) else "")
                if (history.hasWeights) Cell(weightText(grams))
                Cell(sets.joinToString { it.result() }, align = TextAlign.End)
            }
        }
    }
}

/** Pull-ups without any added weight need no column of zeros. */
private val ExerciseHistory.hasWeights: Boolean
    get() =
        usesWeight(logType, loadType) &&
            (
                loadType == LoadType.EXTERNAL ||
                    workouts.any { workout ->
                        workout.sets.any { (it.weightGrams ?: 0) > 0 }
                    }
            )

private fun RecordedSet.result() = seconds?.let(::clock) ?: (reps ?: 0).toString()

/** Sets with the same weight after each other go together. */
private fun List<RecordedSet>.byWeight(hasWeights: Boolean): List<Pair<Int, List<RecordedSet>>> {
    if (!hasWeights) return listOf(0 to this)
    return fold(emptyList()) { groups, set ->
        val grams = set.weightGrams ?: 0
        val last = groups.lastOrNull()
        if (last?.first == grams) groups.dropLast(1) + (grams to last.second + set) else groups + (grams to listOf(set))
    }
}

@Composable
private fun RowScope.Cell(
    text: String,
    weight: FontWeight = FontWeight.SemiBold,
    align: TextAlign = TextAlign.Start,
) = Text(text, fontWeight = weight, textAlign = align, modifier = Modifier.weight(1f))
