package io.github.sameer745288.zorlift.exercise

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.NameBox
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.QuestionSheet
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.routine.EditorPage

@Composable
fun ExerciseFormScreen(
    /** Null makes a new one. */
    exerciseId: String?,
    onClose: () -> Unit,
    onRemoved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExerciseFormViewModel =
        hiltViewModel<ExerciseFormViewModel, ExerciseFormViewModel.Factory>(
            creationCallback = { it.create(exerciseId) },
        ),
) {
    val form by viewModel.state.collectAsStateWithLifecycle()
    val isNew = exerciseId == null
    var asksToRemove by rememberSaveable { mutableStateOf(false) }
    Surface(modifier.fillMaxSize()) {
        val state = form ?: return@Surface
        LaunchedEffect(state.isDone) { if (state.isDone) onClose() }
        LaunchedEffect(state.isRemoved) { if (state.isRemoved) onRemoved() }
        EditorPage(
            onBack = onClose,
            action = {},
            button = {
                if (state.saveFailed) {
                    ZorliftCard(
                        color = ZorliftTheme.colors.food,
                        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
                    ) { Text(stringResource(if (isNew) R.string.new_exercise_not_saved else R.string.past_not_saved)) }
                }
                MainButton(
                    text =
                        stringResource(
                            state.missing ?: if (isNew) R.string.new_exercise_save else R.string.edit_exercise_save,
                        ),
                    onClick = viewModel::save,
                    enabled = state.exercise != null,
                    large = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!isNew) {
                    PlainButton(
                        text = stringResource(R.string.edit_exercise_remove),
                        onClick = { asksToRemove = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
        ) {
            Text(
                text = stringResource(if (isNew) R.string.new_exercise_title else R.string.edit_exercise_title),
                style = ZorliftType.title,
                modifier = Modifier.semantics { heading() },
            )
            if (isNew) {
                Text(
                    text = stringResource(R.string.new_exercise_text),
                    style = ZorliftType.sub,
                    color = ZorliftTheme.colors.mut,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
            NameBox(stringResource(R.string.new_exercise_name), state.name, viewModel::rename)
            if (state.isNameTaken) {
                Text(
                    text = stringResource(R.string.new_exercise_name_taken),
                    modifier = Modifier.padding(top = Spacing.xs).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            Choices(
                title = stringResource(R.string.new_exercise_muscle),
                choices = MuscleGroup.entries,
                label = { it.label },
                selected = state.muscle,
                onSelect = viewModel::choose,
            )
            Choices(
                title = stringResource(R.string.new_exercise_equipment),
                choices =
                    EquipmentGroup.entries.sortedBy { it == EquipmentGroup.NO_EQUIPMENT || it == EquipmentGroup.OTHER },
                label = { it.label },
                selected = state.equipment,
                onSelect = viewModel::choose,
            )
            Choices(
                title = stringResource(R.string.new_exercise_log),
                choices = LogType.entries,
                label = { it.label },
                selected = state.logType,
                onSelect = viewModel::choose,
                enabled = !state.hasSets,
            )
            state.logType?.let {
                Text(
                    text = stringResource(if (state.hasSets) R.string.edit_exercise_has_sets else it.hint),
                    color = ZorliftTheme.colors.mut,
                    modifier =
                        Modifier
                            .padding(top = 14.dp, bottom = Spacing.l)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        if (asksToRemove) {
            QuestionSheet(
                title = stringResource(R.string.edit_exercise_remove_question, state.name.trim()),
                text = stringResource(R.string.edit_exercise_remove_text),
                onDismiss = { asksToRemove = false },
            ) {
                StrongButton(
                    text = stringResource(R.string.edit_exercise_remove_yes),
                    onClick = {
                        asksToRemove = false
                        viewModel.remove()
                    },
                    large = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                PlainButton(
                    text = stringResource(R.string.edit_exercise_remove_no),
                    onClick = { asksToRemove = false },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun <T> Choices(
    title: String,
    choices: List<T>,
    label: (T) -> Int,
    selected: T?,
    onSelect: (T) -> Unit,
    enabled: Boolean = true,
) {
    val focus = LocalFocusManager.current
    Text(
        text = title,
        style = ZorliftType.section,
        modifier = Modifier.padding(top = 26.dp, bottom = 10.dp).semantics { heading() },
    )
    FlowRow(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        choices.forEach { choice ->
            ZorliftChip(
                text = stringResource(label(choice)),
                selected = choice == selected,
                onClick = {
                    // The keyboard would cover the choices below.
                    focus.clearFocus()
                    onSelect(choice)
                },
                enabled = enabled,
            )
        }
    }
}

/** What to do next, in the order of the screen. Null when nothing is missing. */
@get:StringRes
private val ExerciseFormState.missing: Int?
    get() =
        when {
            name.isBlank() -> R.string.routine_needs_name
            muscle == null -> R.string.new_exercise_needs_muscle
            equipment == null -> R.string.new_exercise_needs_equipment
            logType == null -> R.string.new_exercise_needs_log
            else -> null
        }

@get:StringRes
private val LogType.label: Int
    get() =
        when (this) {
            LogType.WEIGHT_REPS -> R.string.log_type_weight_reps
            LogType.REPS -> R.string.log_type_reps
            LogType.TIME -> R.string.log_type_time
        }

@get:StringRes
private val LogType.hint: Int
    get() =
        when (this) {
            LogType.WEIGHT_REPS -> R.string.log_type_weight_reps_hint
            LogType.REPS -> R.string.log_type_reps_hint
            LogType.TIME -> R.string.log_type_time_hint
        }
