package io.github.sameer745288.zorlift.workout

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.exercise.ExerciseList

/** One tap on an exercise is enough. */
@Composable
fun PickExerciseScreen(
    /** Otherwise the exercise is added to the open workout. */
    startsWorkout: Boolean,
    onBack: () -> Unit,
    onPicked: () -> Unit,
    onAskAboutOpen: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PickExerciseViewModel = hiltViewModel(),
) {
    val saveFailed by viewModel.saveFailed.collectAsStateWithLifecycle()
    val name = stringResource(R.string.quick_workout)
    LaunchedEffect(viewModel) {
        viewModel.results.collect { if (it == StartResult.ALREADY_OPEN) onAskAboutOpen() else onPicked() }
    }
    Surface(modifier.fillMaxSize()) {
        Column {
            ExerciseList(
                viewModel = hiltViewModel(),
                onExercise = { id -> if (startsWorkout) viewModel.start(id, name) else viewModel.add(id) },
                modifier = Modifier.weight(1f),
            ) {
                Column(Modifier.padding(horizontal = Spacing.screenEdge)) {
                    BackButton(onBack)
                    Text(
                        text =
                            stringResource(
                                if (startsWorkout) R.string.pick_first else R.string.routine_add_exercise,
                            ),
                        style = ZorliftType.title,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (startsWorkout) {
                        Text(
                            text = stringResource(R.string.pick_first_text),
                            style = ZorliftType.sub,
                            color = ZorliftTheme.colors.mut,
                            modifier = Modifier.padding(top = Spacing.xs),
                        )
                    }
                }
            }
            // At the bottom, where it is seen however far the list has been scrolled.
            if (saveFailed) {
                Column(Modifier.navigationBarsPadding().padding(Spacing.screenEdge)) {
                    Problem(stringResource(if (startsWorkout) R.string.workout_not_started else R.string.change_failed))
                }
            }
        }
    }
}
