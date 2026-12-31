package io.github.sameer745288.zorlift.workout

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.LinkRow
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.PageHeading
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.RecordedSet
import io.github.sameer745288.zorlift.progress.inWords

/** Between two exercises of a workout without a routine. */
@Composable
internal fun WhatsNextScreen(
    state: LiveWorkoutState.WhatsNext,
    onBack: () -> Unit,
    onExercise: (id: String) -> Unit,
    onAddExercise: () -> Unit,
    onFinish: () -> Unit,
) = WorkoutPage(
    onBack = onBack,
    button = {
        if (state.changeFailed) Problem(stringResource(R.string.change_failed))
        MainButton(stringResource(R.string.routine_add_exercise), onAddExercise, Modifier.fillMaxWidth(), large = true)
        StrongButton(stringResource(R.string.finish_workout), onFinish, Modifier.fillMaxWidth(), large = true)
    },
) {
    val colors = ZorliftTheme.colors
    Column(Modifier.padding(horizontal = Spacing.screenEdge)) {
        PageHeading(
            text = stringResource(R.string.whats_next),
            modifier = Modifier.padding(vertical = 6.dp),
        )
        Text(
            text =
                stringResource(
                    R.string.whats_next_so_far,
                    pluralStringResource(R.plurals.sets, state.sets, state.sets),
                    pluralStringResource(R.plurals.minutes, state.minutes, state.minutes),
                ),
            style = ZorliftType.sub,
            color = colors.mut,
        )
        if (state.done.isEmpty()) return@Column
        Text(
            text = stringResource(R.string.whats_next_done),
            style = ZorliftType.section,
            modifier = Modifier.padding(top = Spacing.xxl, bottom = Spacing.s).semantics { heading() },
        )
        Surface(shape = RoundedCornerShape(Radius.cardLarge), color = colors.card) {
            Column(Modifier.padding(vertical = Spacing.xs)) {
                state.done.forEachIndexed { index, exercise ->
                    if (index > 0) HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = colors.line)
                    LinkRow(
                        icon = null,
                        title = exercise.name,
                        text = exercise.result { it.inWords() },
                        spoken = exercise.result { it.spoken() },
                        onClick = { onExercise(exercise.id) },
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.whats_next_again),
            color = colors.mut,
            modifier = Modifier.padding(top = Spacing.m),
        )
    }
}

/** For example "3 sets, best 60 kg × 8". */
@Composable
private fun DoneExercise.result(inWords: @Composable (LoggedSet) -> String): String {
    val count = pluralStringResource(R.plurals.sets, sets, sets)
    return best?.let { stringResource(R.string.whats_next_best, count, inWords(it)) } ?: count
}

@Composable
private fun LoggedSet.inWords(): String = RecordedSet(type, weightGrams, reps, null, seconds).inWords()
