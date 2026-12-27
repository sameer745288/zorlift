package io.github.sameer745288.zorlift.routine

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.exercise.ExerciseList
import io.github.sameer745288.zorlift.exercise.LibraryViewModel

@Composable
fun PickerScreen(
    routine: Routine,
    onBack: () -> Unit,
    onAdd: (exerciseIds: List<String>) -> Unit,
    /** Picks exactly two. */
    forSuperset: Boolean = false,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    // In the order of the taps, because that is the order they are added in.
    var chosen by rememberSaveable { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(viewModel, routine) {
        val present = routine.exercises.map { it.exerciseId }.toSet()
        viewModel.offerOnly { it.id !in present }
    }
    Column {
        ExerciseList(
            viewModel = viewModel,
            chosen = chosen.toSet(),
            onExercise = { id ->
                val more = if (id in chosen) chosen - id else chosen + id
                // A third tap takes the place of the first one.
                chosen = if (forSuperset) more.takeLast(2) else more
            },
            modifier = Modifier.weight(1f),
        ) {
            Column(Modifier.padding(horizontal = Spacing.screenEdge)) {
                BackButton(onBack)
                Text(
                    text =
                        if (routine.name.isBlank()) {
                            stringResource(R.string.picker_title_no_name)
                        } else {
                            stringResource(R.string.picker_title, routine.name.trim())
                        },
                    style = ZorliftType.title,
                    modifier = Modifier.semantics { heading() },
                )
                if (routine.sets > 0) {
                    Text(
                        text = pluralStringResource(R.plurals.sets_so_far, routine.sets, routine.sets),
                        style = ZorliftType.sub,
                        color = ZorliftTheme.colors.mut,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = ZorliftTheme.colors.card,
            shadowElevation = 12.dp,
        ) {
            Box(Modifier.navigationBarsPadding().padding(horizontal = Spacing.screenEdge, vertical = Spacing.l)) {
                MainButton(
                    text =
                        when {
                            forSuperset && chosen.size < 2 -> stringResource(R.string.picker_choose_two)
                            forSuperset -> stringResource(R.string.routine_add_superset)
                            chosen.isEmpty() -> stringResource(R.string.picker_choose)
                            else -> pluralStringResource(R.plurals.picker_add, chosen.size, chosen.size)
                        },
                    onClick = { onAdd(chosen) },
                    enabled = if (forSuperset) chosen.size == 2 else chosen.isNotEmpty(),
                    large = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
