package io.github.sameer745288.zorlift.nutrition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.budget.BudgetNow
import io.github.sameer745288.zorlift.budget.PAISE
import io.github.sameer745288.zorlift.budget.rupeesText
import io.github.sameer745288.zorlift.budget.toRupees
import io.github.sameer745288.zorlift.budget.wholeRupees
import io.github.sameer745288.zorlift.designsystem.CardButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealDay
import io.github.sameer745288.zorlift.domain.food.MealSlot
import io.github.sameer745288.zorlift.domain.food.SetMeal
import io.github.sameer745288.zorlift.domain.food.fillWeek
import io.github.sameer745288.zorlift.domain.food.nutrition
import io.github.sameer745288.zorlift.domain.food.total
import io.github.sameer745288.zorlift.meals.mealNumbers
import io.github.sameer745288.zorlift.wholeNumber

/** What Zorlift would plan for tonight. */
data class DinnerIdea(
    val meal: SetMeal,
    val paise: Int,
    /** Of today's budget, before this dinner. */
    val paiseLeft: Int,
    /** Of the whole day, with this dinner. Null when a food of the day has no value. */
    val proteinMilligrams: Int?,
    val proteinGoal: Int?,
)

/** Null when dinner is on the plan or eaten, when nothing fits, and when nobody knows how much money is left. */
internal fun BudgetNow.dinnerIdea(day: MealDay): DinnerIdea? {
    val limit = budget.rupeesADay ?: return null
    val spent = day.cost(prices).takeIf { it.withoutPrice == 0 } ?: return null
    val wishes = wishesOn(today)
    if (wishes.hasNoAim || day.slots.any { it.meal == Meal.DINNER && it !is MealSlot.Empty }) return null
    val meal =
        searchFor(budget.diet)
            .fillWeek(listOf(day), Meal.DINNER, prices) { wishes }
            .firstOrNull()
            ?.dish ?: return null
    val total = listOf(day.total.nutrition, meal.nutrition).total()
    val most = wishes.kcal?.let { it * 10 * MOST_PERCENT / 100 }
    if (most != null && (day.total.withoutKcal > 0 || (total.nutrition.kcalTenths ?: 0) > most)) return null
    return DinnerIdea(
        meal = meal,
        paise = prices.costOf(meal) ?: return null,
        paiseLeft = limit * PAISE - spent.paise,
        proteinMilligrams = total.nutrition.proteinMilligrams.takeIf { day.total.withoutProtein == 0 },
        proteinGoal = wishes.proteinGrams,
    )
}

/** Whole meals never fit exactly. */
private const val MOST_PERCENT = 105

@Composable
internal fun DinnerIdeaCard(
    idea: DinnerIdea,
    onFullDay: () -> Unit,
) = ZorliftCard(color = ZorliftTheme.colors.food, modifier = Modifier.fillMaxWidth()) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.dinner_idea, rupeesText(idea.paise)),
            style = ZorliftType.card,
            modifier = Modifier.padding(end = Spacing.m).semantics { heading() },
        )
        Text(stringResource(R.string.dinner_idea_left, wholeRupees(idea.paiseLeft.toRupees())))
    }
    val protein = idea.proteinMilligrams
    Text(
        text =
            if (protein == null || idea.proteinGoal == null) {
                stringResource(R.string.dinner_idea_numbers, idea.meal.name, mealNumbers(idea.meal.nutrition))
            } else {
                stringResource(
                    R.string.dinner_idea_protein,
                    idea.meal.name,
                    wholeNumber(grams(protein)),
                    wholeNumber(idea.proteinGoal),
                )
            },
        modifier = Modifier.padding(top = 6.dp, bottom = Spacing.l),
    )
    CardButton(stringResource(R.string.dinner_idea_day), onFullDay)
}
