package io.github.sameer745288.zorlift.nutrition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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

@Composable
fun FoodAmountScreen(
    foodId: String,
    meal: Meal,
    onBack: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FoodAmountViewModel =
        hiltViewModel<FoodAmountViewModel, FoodAmountViewModel.Factory>(creationCallback = { it.create(foodId, meal) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        LaunchedEffect(current.isDone) { if (current.isDone) onDone() }
        val food = current.food
        EditorPage(
            onBack = onBack,
            action = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DietMark(food.diet, isSpoken = false)
                    Text(stringResource(food.diet.description))
                }
            },
            button = {
                if (current.saveFailed) SaveFailed()
                MainButton(
                    text =
                        when {
                            current.variant == null -> stringResource(R.string.food_needs_form)
                            current.grams == 0 -> stringResource(R.string.food_needs_amount)
                            else -> stringResource(R.string.add_food_title, stringResource(meal.label).lowercase())
                        },
                    onClick = viewModel::add,
                    enabled = current.canSave,
                    large = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        ) {
            PageTitle(food.name)
            food.detail?.let { PageText(it) }
            if (food.variants.size > 1) RawOrCooked(food, current.variant, viewModel::choose)
            current.variant?.let { variant ->
                NumberStepper(
                    value = current.grams.toString(),
                    unit = stringResource(R.string.unit_g),
                    labels =
                        StepperLabels(
                            decrease = stringResource(R.string.food_less),
                            increase = stringResource(R.string.food_more),
                            type = stringResource(R.string.food_type),
                        ),
                    onDecrease = { viewModel.step(up = false) },
                    onIncrease = { viewModel.step(up = true) },
                    onTyped = { viewModel.change(it.toIntOrNull() ?: 0) },
                    modifier = Modifier.padding(top = Spacing.xxl),
                )
                Portions(variant.portions, current.grams, viewModel::change)
                current.nutrition?.let { Totals(it) }
            }
            WaterNote(food)
        }
    }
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
private fun Totals(nutrition: Nutrition) =
    ZorliftCard(Modifier.fillMaxWidth().padding(top = Spacing.xxl)) {
        Row(
            modifier =
                Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val kcal = nutrition.kcalTenths?.let { wholeNumber(kcal(it)) } ?: "–"
            Text(kcal, style = ZorliftType.bigNumber, modifier = Modifier.alignByBaseline())
            Text(stringResource(R.string.unit_kcal), style = ZorliftType.sub, modifier = Modifier.alignByBaseline())
        }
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

/** Only where the difference is large enough to spoil a day. */
@Composable
private fun WaterNote(food: Food) {
    val raw = food.kcal(FoodForm.RAW) ?: return
    val cooked = food.kcal(FoodForm.COOKED)?.takeIf { it > 0 } ?: return
    // The calories stay the same while the water comes or goes.
    val grams = (raw * 10 + cooked / 2) / cooked * 10
    val text =
        when {
            grams >= 200 -> R.string.food_takes_water
            grams <= 85 && food.diet == Diet.NON_VEG -> R.string.food_loses_water
            else -> return
        }
    ZorliftCard(color = ZorliftTheme.colors.water, modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.m)) {
        Text(stringResource(text, grams))
    }
}

private fun Food.kcal(form: FoodForm): Int? = variants.find { it.form == form }?.nutrition?.kcalTenths
