package io.github.sameer745288.zorlift.nutrition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.SmallCardButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.nutrition
import io.github.sameer745288.zorlift.meals.mealNumbers

/** The meals of the plan that are not eaten yet. One tap logs all of a meal. */
@Composable
internal fun PlannedForToday(
    planned: List<PlannedDish>,
    onEat: (PlannedMeal) -> Unit,
) = ZorliftCard(color = ZorliftTheme.colors.food, modifier = Modifier.fillMaxWidth()) {
    Text(
        text = stringResource(R.string.planned_today),
        style = ZorliftType.card,
        modifier = Modifier.padding(bottom = Spacing.xs).semantics { heading() },
    )
    planned.forEachIndexed { index, (meal, paise) ->
        if (index > 0) Line()
        PlannedRow(meal, paise, onEat = { onEat(meal) })
    }
}

@Composable
private fun PlannedRow(
    planned: PlannedMeal,
    paise: Int?,
    onEat: () -> Unit,
) {
    val words: @Composable (Modifier) -> Unit = {
        Column(it.semantics(mergeDescendants = true) {}) {
            Text(stringResource(planned.meal.label))
            Text(planned.dish.name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
            Text(mealNumbers(planned.dish.nutrition, paise))
        }
    }
    val button: @Composable (Modifier) -> Unit = {
        SmallCardButton(
            text = stringResource(R.string.planned_ate),
            onClick = onEat,
            modifier = it,
            spoken = stringResource(R.string.planned_ate_spoken, planned.dish.name),
        )
    }
    if (isTight()) {
        Column(Modifier.padding(vertical = Spacing.s), Arrangement.spacedBy(Spacing.s)) {
            words(Modifier)
            button(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = Modifier.padding(vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            words(Modifier.weight(1f))
            button(Modifier)
        }
    }
}
