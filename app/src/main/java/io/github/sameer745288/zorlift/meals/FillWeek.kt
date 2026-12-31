package io.github.sameer745288.zorlift.meals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import io.github.sameer745288.zorlift.budget.DietChips
import io.github.sameer745288.zorlift.budget.FilledWeek
import io.github.sameer745288.zorlift.budget.WayCard
import io.github.sameer745288.zorlift.budget.wholeRupees
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.QuestionSheet
import io.github.sameer745288.zorlift.designsystem.SmallQuietButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.domain.food.DietFilter

/** What Zorlift went by when it filled the week, and what it could not do. */
@Composable
internal fun FilledNote(
    filled: FilledWeek,
    onUndo: () -> Unit,
) {
    val undo: @Composable () -> Unit = {
        if (filled.ids.isNotEmpty()) SmallQuietButton(stringResource(R.string.undo), onUndo)
    }
    val text: @Composable (Modifier) -> Unit = {
        Text(
            text = filledText(filled),
            color = ZorliftTheme.colors.mut,
            modifier = it.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    if (isTight()) {
        Column(Modifier.padding(top = Spacing.m), Arrangement.spacedBy(Spacing.xs)) {
            text(Modifier)
            undo()
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            text(Modifier.weight(1f))
            undo()
        }
    }
}

/** For example "Vegetarian and within ₹120 a day. Soya shows up often because it is your cheapest protein." */
@Composable
private fun filledText(filled: FilledWeek): String {
    if (filled.ids.isEmpty() && filled.leftEmpty == 0) return stringResource(R.string.filled_nothing_empty)
    val diet =
        when (filled.diet) {
            DietFilter.VEGETARIAN -> R.string.diet_vegetarian
            DietFilter.WITH_EGGS -> R.string.filled_with_eggs
            DietFilter.EVERYTHING -> R.string.filled_everything
        }
    val rule =
        filled.rupeesADay?.let { stringResource(R.string.filled_within, stringResource(diet), wholeRupees(it)) }
            ?: stringResource(R.string.filled_by_targets, stringResource(diet))
    return listOfNotNull(
        rule.takeIf { filled.ids.isNotEmpty() },
        filled.leftEmpty.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.filled_left_empty, it, it) },
        filled.daysShortOfProtein.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.filled_short, it, it) },
        stringResource(R.string.filled_soya).takeIf { filled.isSoyaOften },
    ).joinToString(" ")
}

/** Asks for what is missing before Zorlift can fill the week. */
@Composable
internal fun FillSheet(
    question: FillQuestion,
    gaps: Int,
    onFill: (DietFilter) -> Unit,
    onTargets: () -> Unit,
    onBudget: () -> Unit,
    onDismiss: () -> Unit,
) {
    val button = Modifier.fillMaxWidth()
    val notNow = stringResource(R.string.ask_reminders_no)
    when (question) {
        FillQuestion.Targets -> {
            QuestionSheet(
                title = stringResource(R.string.day_no_targets),
                text = stringResource(R.string.day_no_targets_text),
                onDismiss = onDismiss,
                hasHandle = true,
            ) {
                StrongButton(stringResource(R.string.nutrition_set_targets), onTargets, button, large = true)
                PlainButton(notNow, onDismiss, button)
            }
        }

        is FillQuestion.Prices -> {
            QuestionSheet(
                title = stringResource(R.string.fill_needs_prices),
                text = pluralStringResource(R.plurals.fill_needs_prices_text, question.missing, question.missing),
                onDismiss = onDismiss,
                hasHandle = true,
            ) {
                StrongButton(stringResource(R.string.budget_title), onBudget, button, large = true)
                PlainButton(notNow, onDismiss, button)
            }
        }

        FillQuestion.Diet -> {
            QuestionSheet(
                title = pluralStringResource(R.plurals.fill_title, gaps, gaps),
                text = stringResource(R.string.fill_text),
                onDismiss = onDismiss,
                hasHandle = true,
            ) {
                var diet by rememberSaveable { mutableStateOf(DietFilter.VEGETARIAN) }
                Text(
                    text = stringResource(R.string.budget_diet),
                    style = ZorliftType.section,
                    modifier = Modifier.semantics { heading() },
                )
                DietChips(diet, onChoose = { diet = it })
                WayCard(
                    title = stringResource(R.string.budget_title),
                    text = stringResource(R.string.fill_budget),
                    onClick = onBudget,
                    value = stringResource(R.string.budget_not_set),
                )
                StrongButton(
                    text = pluralStringResource(R.plurals.fill_meals, gaps, gaps),
                    onClick = { onFill(diet) },
                    large = true,
                    modifier = button.padding(top = Spacing.s),
                )
                PlainButton(notNow, onDismiss, button)
            }
        }
    }
}
