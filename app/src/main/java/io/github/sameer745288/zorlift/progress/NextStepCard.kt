package io.github.sameer745288.zorlift.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.CardButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.designsystem.spokenOnChange
import io.github.sameer745288.zorlift.designsystem.spokenOnChangeOf
import io.github.sameer745288.zorlift.domain.training.NextStep
import io.github.sameer745288.zorlift.domain.training.NextStep.Change
import io.github.sameer745288.zorlift.domain.training.StepAnswer
import io.github.sameer745288.zorlift.weightNumber
import io.github.sameer745288.zorlift.weightText

/** Asks before anything changes. Afterwards it says what was chosen, and the user can still change their mind. */
@Composable
internal fun NextStepCard(
    step: NextStep,
    saveFailed: Boolean,
    onAnswer: (StepAnswer) -> Unit,
) = ZorliftCard(
    modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.l),
    color = ZorliftTheme.colors.food,
) {
    Text(step.title(), style = ZorliftType.card, modifier = Modifier.semantics { heading() }.spokenOnChangeOf(step))
    Text(step.why(), Modifier.padding(top = 6.dp, bottom = 14.dp))
    if (saveFailed) {
        Text(stringResource(R.string.past_not_saved), Modifier.padding(bottom = 14.dp).spokenOnChange())
    }
    val use = @Composable { modifier: Modifier ->
        StrongButton(step.useText(), onClick = { onAnswer(StepAnswer.USED) }, modifier = modifier)
    }
    val stay = @Composable { modifier: Modifier ->
        CardButton(step.stayText(), onClick = { onAnswer(StepAnswer.STAYED) }, modifier = modifier)
    }
    when {
        step.answer == StepAnswer.USED -> {
            stay(Modifier.fillMaxWidth())
        }

        step.answer == StepAnswer.STAYED -> {
            use(Modifier.fillMaxWidth())
        }

        // Side by side, large text would not fit.
        isTight() -> {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                use(Modifier.fillMaxWidth())
                stay(Modifier.fillMaxWidth())
            }
        }

        else -> {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                use(Modifier.weight(1f))
                stay(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NextStep.title(): String =
    when (val change = change) {
        is Change.Weight -> {
            when (answer) {
                null -> stringResource(R.string.step_weight, weightText(change.toGrams))
                StepAnswer.USED -> stringResource(R.string.step_weight_used, weightText(change.toGrams))
                StepAnswer.STAYED -> stringResource(R.string.step_weight_stayed, weightText(weightGrams ?: 0))
            }
        }

        is Change.Sets -> {
            when (answer) {
                null -> pluralStringResource(R.plurals.step_sets, change.to, change.to)
                StepAnswer.USED -> pluralStringResource(R.plurals.step_sets_used, change.to, change.to)
                StepAnswer.STAYED -> pluralStringResource(R.plurals.step_sets_stayed, sets, sets)
            }
        }
    }

@Composable
private fun NextStep.why(): String =
    when (answer) {
        null -> "${reached()} ${next()}"
        StepAnswer.USED -> stringResource(R.string.step_used_text)
        StepAnswer.STAYED -> pluralStringResource(R.plurals.step_stayed_text, repsMax, repsMax)
    }

@Composable
private fun NextStep.reached(): String =
    if (repsMin == repsMax) {
        pluralStringResource(R.plurals.step_reached_goal, repsMax, repsMax)
    } else {
        stringResource(R.string.step_reached_range, repsMin, repsMax)
    }

@Composable
private fun NextStep.next(): String =
    when (val change = change) {
        is Change.Weight -> {
            val step = weightText(change.toGrams - (weightGrams ?: 0))
            if (repsMin == repsMax) {
                stringResource(R.string.step_next_weight, step)
            } else {
                pluralStringResource(R.plurals.step_next_weight_range, repsMin, step, repsMin)
            }
        }

        is Change.Sets -> {
            stringResource(R.string.step_next_set)
        }
    }

@Composable
private fun NextStep.useText(): String =
    when (val change = change) {
        is Change.Weight -> stringResource(R.string.step_use_weight, weightText(change.toGrams))
        is Change.Sets -> pluralStringResource(R.plurals.step_use_sets, change.to, change.to)
    }

@Composable
private fun NextStep.stayText(): String =
    stringResource(
        R.string.step_stay,
        if (change is Change.Weight) weightNumber(weightGrams ?: 0) else sets.toString(),
    )
