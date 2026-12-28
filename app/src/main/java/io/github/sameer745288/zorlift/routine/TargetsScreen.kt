package io.github.sameer745288.zorlift.routine

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.LocalUnits
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.SmallStepper
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.Targets
import io.github.sameer745288.zorlift.domain.training.hasRestAfter
import io.github.sameer745288.zorlift.symbol
import io.github.sameer745288.zorlift.weightNumber
import io.github.sameer745288.zorlift.workout.TIME_STEP_SECONDS
import io.github.sameer745288.zorlift.workout.clock

private const val REST_STEP_SECONDS = 15

@Composable
fun TargetsScreen(
    routine: Routine,
    index: Int,
    onBack: () -> Unit,
    onDemo: (exerciseId: String) -> Unit,
    onSave: (Targets) -> Unit,
) {
    val exercise = routine.exercises[index]
    var targets by rememberSaveable(exercise.id) { mutableStateOf(exercise.targets) }
    EditorPage(
        onBack = onBack,
        action = {
            if (exercise.hasDemo) {
                ZorliftChip(
                    text = stringResource(R.string.targets_watch_demo),
                    selected = false,
                    onClick = { onDemo(exercise.exerciseId) },
                )
            }
        },
        button = {
            MainButton(
                text = stringResource(R.string.targets_save),
                onClick = { onSave(targets) },
                large = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        Text(exercise.name, style = ZorliftType.title, modifier = Modifier.semantics { heading() })
        Text(
            text =
                if (routine.name.isBlank()) {
                    stringResource(R.string.targets_place_no_name, index + 1, routine.exercises.size)
                } else {
                    stringResource(R.string.targets_place, routine.name.trim(), index + 1, routine.exercises.size)
                },
            style = ZorliftType.sub,
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = 6.dp),
        )
        Surface(
            shape = RoundedCornerShape(Radius.cardLarge),
            color = ZorliftTheme.colors.card,
            modifier = Modifier.padding(vertical = Spacing.xl),
        ) {
            Column(Modifier.padding(horizontal = Spacing.xl, vertical = 6.dp)) {
                Line(stringResource(R.string.targets_sets), targets.sets.toString()) {
                    targets =
                        targets.withSets(targets.sets + it)
                }
                HorizontalDivider(color = ZorliftTheme.colors.line)
                if (exercise.logType == LogType.TIME) {
                    Line(stringResource(R.string.targets_time), clock(targets.seconds)) {
                        targets = targets.withSeconds(targets.seconds + it * TIME_STEP_SECONDS)
                    }
                } else {
                    Line(stringResource(R.string.targets_reps_min), targets.repsMin.toString()) {
                        targets = targets.withRepsMin(targets.repsMin + it)
                    }
                    HorizontalDivider(color = ZorliftTheme.colors.line)
                    Line(stringResource(R.string.targets_reps_max), targets.repsMax.toString()) {
                        targets = targets.withRepsMax(targets.repsMax + it)
                    }
                }
                if (routine.hasRestAfter(exercise)) {
                    HorizontalDivider(color = ZorliftTheme.colors.line)
                    Line(stringResource(R.string.targets_rest), clock(targets.restSeconds)) {
                        targets = targets.withRest(targets.restSeconds + it * REST_STEP_SECONDS)
                    }
                }
                if (exercise.usesWeight) {
                    HorizontalDivider(color = ZorliftTheme.colors.line)
                    val weight = targets.startWeightGrams
                    val unit = LocalUnits.current.weights
                    val barGrams = LocalUnits.current.plates.barGrams
                    Line(
                        name = stringResource(R.string.targets_start_weight, unit.symbol()),
                        value = weight?.let { weightNumber(it) } ?: stringResource(R.string.table_nothing),
                    ) { step ->
                        targets =
                            if (weight == null && step > 0 && exercise.usesBarbell) {
                                targets.withStartWeight(barGrams)
                            } else {
                                targets.withStartWeight(unit.add(step * unit.step, weight ?: 0))
                            }
                    }
                }
            }
        }
    }
}

/** [onStep] gets −1 or 1. */
@Composable
private fun Line(
    name: String,
    value: String,
    onStep: (Int) -> Unit,
) {
    val spoken = name.lowercase()
    SmallStepper(
        name = name,
        value = value,
        decreaseLabel = stringResource(R.string.targets_less, spoken),
        increaseLabel = stringResource(R.string.targets_more, spoken),
        onDecrease = { onStep(-1) },
        onIncrease = { onStep(1) },
    )
}
