package io.github.sameer745288.zorlift.nutrition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.budget.PAISE
import io.github.sameer745288.zorlift.budget.rupeesText
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.NumberStepper
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StepperLabels
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.FoodPortion
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Nutrition
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.wholeNumber

/** How much of a food it was, and what that adds up to. */
@Composable
internal fun ColumnScope.AmountEditor(
    food: Food,
    /** Null until the user says whether it was weighed raw or cooked. */
    variant: FoodVariant?,
    grams: Int,
    nutrition: Nutrition?,
    onForm: (FoodVariant) -> Unit,
    onGrams: (Int) -> Unit,
    /** Null when it is not known. */
    paise: Int? = null,
) {
    if (food.variants.size > 1) RawOrCooked(food, variant, onForm)
    if (variant == null) return
    NumberStepper(
        value = grams.toString(),
        unit = stringResource(R.string.unit_g),
        labels =
            StepperLabels(
                decrease = stringResource(R.string.food_less),
                increase = stringResource(R.string.food_more),
                type = stringResource(R.string.food_type),
            ),
        onDecrease = { onGrams(grams.nextGrams(up = false)) },
        onIncrease = { onGrams(grams.nextGrams(up = true)) },
        onTyped = { onGrams(it.toIntOrNull() ?: 0) },
        modifier = Modifier.padding(top = Spacing.xxl),
    )
    Portions(variant.portions, grams, onGrams)
    nutrition?.let { Totals(it, paise) }
}

/** Smaller steps for smaller amounts, such as a spoon of ghee. */
internal fun Int.nextGrams(up: Boolean): Int {
    val from = if (up) this else this - 1
    val step =
        when {
            from < 20 -> 1
            from < 50 -> 5
            else -> 10
        }
    return if (up) (this / step + 1) * step else from / step * step
}

@Composable
private fun RawOrCooked(
    food: Food,
    chosen: FoodVariant?,
    onChoose: (FoodVariant) -> Unit,
) = Column(Modifier.padding(top = Spacing.xl)) {
    Text(stringResource(R.string.food_raw_or_cooked), color = ZorliftTheme.colors.mut)
    FlowRow(
        modifier = Modifier.selectableGroup().padding(top = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        food.variants.forEach { variant ->
            variant.form.label?.let {
                ZorliftChip(stringResource(it), selected = variant == chosen, onClick = { onChoose(variant) })
            }
        }
    }
}

/** The usual portion also shows as a half and two, unless there are several sizes, such as small and large. */
@Composable
private fun Portions(
    portions: List<FoodPortion>,
    grams: Int,
    onChoose: (grams: Int) -> Unit,
) {
    if (portions.isEmpty()) return
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            // Keeps its place, so that the page does not jump.
            text = aboutText(grams, portions) ?: " ",
            color = ZorliftTheme.colors.mut,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.xs, bottom = Spacing.l),
        )
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            val usual = portions.first()
            val hasSizes = portions.size > 2
            if (!hasSizes) {
                ZorliftChip(
                    text = stringResource(R.string.food_half, usual.name),
                    selected = grams == usual.halfGrams,
                    onClick = { onChoose(usual.halfGrams) },
                )
            }
            ZorliftChip(portionText(usual, 1), grams == usual.grams, onClick = { onChoose(usual.grams) })
            if (!hasSizes) {
                ZorliftChip(portionText(usual, 2), grams == usual.grams * 2, onClick = { onChoose(usual.grams * 2) })
            }
            portions.drop(1).forEach {
                ZorliftChip(portionText(it, 1), selected = grams == it.grams, onClick = { onChoose(it.grams) })
            }
        }
    }
}

@Composable
internal fun Totals(
    nutrition: Nutrition,
    paise: Int?,
) = ZorliftCard(Modifier.fillMaxWidth().padding(top = Spacing.xxl)) {
    BigKcal(
        tenths = nutrition.kcalTenths,
        unit = kcalAndCost(paise),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
    Nutrients(nutrition, ZorliftType.heading, Modifier.padding(top = Spacing.m))
    val values =
        listOf(
            nutrition.kcalTenths,
            nutrition.proteinMilligrams,
            nutrition.carbsMilligrams,
            nutrition.fatMilligrams,
        )
    if (null in values) {
        Text(
            text = stringResource(R.string.food_dash_is_missing),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = Spacing.s),
        )
    }
}

/** What comes after the number of calories, for example "kcal, about ₹3". */
@Composable
private fun kcalAndCost(paise: Int?): String =
    when {
        paise == null -> stringResource(R.string.unit_kcal)
        paise < PAISE -> stringResource(R.string.kcal_and_cost, rupeesText(paise))
        else -> stringResource(R.string.kcal_and_about, rupeesText(paise))
    }
