package io.github.sameer745288.zorlift.routine

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.LocalUnits
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.PageHeading
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.SmallCardButton
import io.github.sameer745288.zorlift.designsystem.SmallStepper
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.Progression
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.Targets
import io.github.sameer745288.zorlift.domain.training.hasRestAfter
import io.github.sameer745288.zorlift.domain.training.otherStep
import io.github.sameer745288.zorlift.symbol
import io.github.sameer745288.zorlift.weightNumber
import io.github.sameer745288.zorlift.weightText
import io.github.sameer745288.zorlift.workout.TIME_STEP_SECONDS
import io.github.sameer745288.zorlift.workout.clock
import io.github.sameer745288.zorlift.workout.spokenDuration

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
                SmallCardButton(
                    text = stringResource(R.string.targets_watch_demo),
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
        PageHeading(exercise.name)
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
                    TimeLine(stringResource(R.string.targets_time), targets.seconds) {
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
                    TimeLine(stringResource(R.string.targets_rest), targets.restSeconds) {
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
        if (exercise.progressions.size > 1) WhenEasy(exercise.copy(targets = targets)) { targets = it }
    }
}

/** What to suggest once every set reaches the most reps. */
@Composable
private fun WhenEasy(
    exercise: RoutineExercise,
    onChange: (Targets) -> Unit,
) = Column(Modifier.padding(bottom = Spacing.xl), Arrangement.spacedBy(Spacing.m)) {
    val targets = exercise.targets
    Text(
        text = stringResource(R.string.targets_easy),
        style = ZorliftType.section,
        modifier = Modifier.semantics { heading() },
    )
    FlowRow(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        exercise.progressions.forEach {
            ZorliftChip(
                text = stringResource(it.label),
                selected = it == targets.progression,
                onClick = { onChange(targets.copy(progression = it)) },
            )
        }
    }
    val unit = LocalUnits.current.weights
    val step = targets.weightStepGrams ?: unit.grams(unit.step)
    if (targets.progression == Progression.ADD_WEIGHT) {
        Surface(shape = RoundedCornerShape(Radius.card), color = ZorliftTheme.colors.card) {
            Column(Modifier.padding(horizontal = Spacing.xl, vertical = 6.dp)) {
                Line(stringResource(R.string.targets_step, unit.symbol()), weightNumber(step)) {
                    onChange(targets.copy(weightStepGrams = unit.otherStep(targets.weightStepGrams, isLarger = it > 0)))
                }
            }
        }
    }
    ZorliftCard(Modifier.fillMaxWidth(), color = ZorliftTheme.colors.water) {
        SetsAndGoal(exercise, style = ZorliftType.card)
        Text(whenEasyText(targets, weightText(step)), Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun whenEasyText(
    targets: Targets,
    step: String,
): String {
    val reps = targets.repsMax
    return when {
        targets.progression == Progression.ADD_WEIGHT -> {
            pluralStringResource(R.plurals.targets_easy_weight, reps, reps, step)
        }

        targets.progression == Progression.ADD_SET && targets.withSets(targets.sets + 1) != targets -> {
            pluralStringResource(R.plurals.targets_easy_set, reps, reps)
        }

        else -> {
            stringResource(R.string.targets_easy_manual)
        }
    }
}

@get:StringRes
private val Progression.label: Int
    get() =
        when (this) {
            Progression.ADD_WEIGHT -> R.string.targets_add_weight
            Progression.ADD_SET -> R.string.targets_add_set
            Progression.MANUAL -> R.string.targets_manual
        }

@Composable
private fun TimeLine(
    name: String,
    seconds: Int,
    onStep: (Int) -> Unit,
) = Line(name, clock(seconds), spokenDuration(seconds), onStep)

/** [onStep] gets −1 or 1. */
@Composable
private fun Line(
    name: String,
    value: String,
    spokenValue: String = value,
    onStep: (Int) -> Unit,
) {
    val spoken = name.lowercase()
    SmallStepper(
        name = name,
        value = value,
        spokenValue = spokenValue,
        decreaseLabel = stringResource(R.string.targets_less, spoken),
        increaseLabel = stringResource(R.string.targets_more, spoken),
        onDecrease = { onStep(-1) },
        onIncrease = { onStep(1) },
    )
}
