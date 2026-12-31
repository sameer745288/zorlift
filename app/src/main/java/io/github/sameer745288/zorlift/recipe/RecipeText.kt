package io.github.sameer745288.zorlift.recipe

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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.budget.rupeesText
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.Nutrition
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.closestTo
import io.github.sameer745288.zorlift.nutrition.NO_NUMBER
import io.github.sameer745288.zorlift.nutrition.NumberText
import io.github.sameer745288.zorlift.nutrition.gramsText
import io.github.sameer745288.zorlift.nutrition.halvesText
import io.github.sameer745288.zorlift.nutrition.kcal
import io.github.sameer745288.zorlift.wholeNumber

/** For example "150 g, 1½ medium" or "200 g cooked". Nobody has to say that raw onions are raw. */
@Composable
internal fun ingredientText(
    grams: Int,
    variant: FoodVariant,
): String {
    val weight = stringResource(R.string.grams, wholeNumber(grams))
    if (variant.form == FoodForm.COOKED) {
        return stringResource(
            R.string.food_amount_and_form,
            weight,
            stringResource(R.string.food_cooked).lowercase(),
        )
    }
    val (portion, halves) = variant.portions.closestTo(grams) ?: return weight
    val name = if (halves <= 2) portion.name else portion.plural
    return stringResource(
        R.string.recipe_weight_and_portion,
        weight,
        stringResource(R.string.food_portions, halvesText(halves), name),
    )
}

/** What a serving weighs, if the pot was on the scale, and what is in it. */
@Composable
internal fun OneServing(
    recipe: Recipe,
    /** Null when it is not known. */
    paise: Int?,
    modifier: Modifier = Modifier,
) = Column(modifier) {
    val weight = recipe.servingGrams
    Text(
        text =
            if (weight == null) {
                stringResource(R.string.recipe_one_serving)
            } else {
                stringResource(R.string.recipe_one_serving_weighs, wholeNumber(weight))
            },
        style = ZorliftType.section,
        modifier = Modifier.padding(bottom = Spacing.xs).semantics { heading() },
    )
    ServingNumbers(recipe.serving, paise = paise)
}

/** The numbers of one serving, next to each other as long as the text is small enough. */
@Composable
internal fun ServingNumbers(
    serving: Nutrition,
    modifier: Modifier = Modifier,
    paise: Int? = null,
) {
    val parts =
        listOfNotNull(
            stringResource(R.string.unit_kcal) to (serving.kcalTenths?.let { wholeNumber(kcal(it)) } ?: NO_NUMBER),
            stringResource(R.string.protein).lowercase() to gramsText(serving.proteinMilligrams),
            stringResource(R.string.carbs).lowercase() to gramsText(serving.carbsMilligrams),
            stringResource(R.string.fat).lowercase() to gramsText(serving.fatMilligrams),
            paise?.let { stringResource(R.string.recipe_a_serving) to rupeesText(it) },
        )
    if (isTight()) {
        Column(modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp)) {
            parts.forEach { (name, number) ->
                Row(
                    modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(name, color = ZorliftTheme.colors.mut)
                    NumberText(number, ZorliftType.card)
                }
            }
        }
    } else {
        Row(modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            parts.forEach { (name, number) ->
                Column(Modifier.semantics(mergeDescendants = true) {}) {
                    NumberText(number, ZorliftType.heading)
                    Text(name, color = ZorliftTheme.colors.mut)
                }
            }
        }
    }
    if (serving.isIncomplete) {
        Text(
            text = stringResource(R.string.food_dash_is_missing),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = Spacing.xs),
        )
    }
}

private val Nutrition.isIncomplete: Boolean
    get() = null in listOf(kcalTenths, proteinMilligrams, carbsMilligrams, fatMilligrams)
