package io.github.sameer745288.zorlift.meals

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.food.MealPart
import io.github.sameer745288.zorlift.domain.food.SetMeal
import io.github.sameer745288.zorlift.domain.food.name
import io.github.sameer745288.zorlift.domain.food.nutrition
import io.github.sameer745288.zorlift.domain.food.total
import io.github.sameer745288.zorlift.nutrition.BigKcal
import io.github.sameer745288.zorlift.nutrition.ChangeFailed
import io.github.sameer745288.zorlift.nutrition.EatenRow
import io.github.sameer745288.zorlift.nutrition.Line
import io.github.sameer745288.zorlift.nutrition.Missing
import io.github.sameer745288.zorlift.nutrition.Nutrients
import io.github.sameer745288.zorlift.nutrition.PageText
import io.github.sameer745288.zorlift.nutrition.PageTitle
import io.github.sameer745288.zorlift.nutrition.RowCard
import io.github.sameer745288.zorlift.nutrition.amountText
import io.github.sameer745288.zorlift.nutrition.servingsText
import io.github.sameer745288.zorlift.routine.EditorPage

@Composable
fun PlannedMealScreen(
    place: PlanPlace,
    onBack: () -> Unit,
    onRecipe: (id: String) -> Unit,
    /** Changes an own meal, or makes an own version of one of the app. */
    onChange: (mealId: String) -> Unit,
    onChooseAnother: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlannedMealViewModel =
        hiltViewModel<PlannedMealViewModel, PlannedMealViewModel.Factory>(creationCallback = { it.create(place) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val changeFailed by viewModel.changeFailed.collectAsStateWithLifecycle()
    val isGone = state?.let { it.planned == null } == true
    LaunchedEffect(isGone) { if (isGone) onBack() }
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        val dish = current.planned?.dish ?: return@Surface
        EditorPage(
            onBack = onBack,
            action = {
                if (dish is SetMeal) PlainButton(stringResource(R.string.settings_change), { onChange(dish.id) })
            },
            button = {
                if (changeFailed) ChangeFailed()
                if (place.date == current.today) {
                    StrongButton(stringResource(R.string.planned_ate_all), viewModel::eat, Modifier.fillMaxWidth())
                }
                QuietButton(stringResource(R.string.meal_choose_another), onChooseAnother, Modifier.fillMaxWidth())
                PlainButton(leaveEmptyText(place.meal), viewModel::leaveEmpty, Modifier.fillMaxWidth())
            },
        ) {
            PageTitle(dish.name)
            PageText(place.text(current.today))
            ZorliftCard(Modifier.fillMaxWidth().padding(vertical = Spacing.m).padding(top = 6.dp)) {
                BigKcal(dish.nutrition.kcalTenths, stringResource(R.string.unit_kcal))
                Nutrients(dish.nutrition, ZorliftType.card, Modifier.padding(top = Spacing.l))
            }
            Missing(dish.parts.map { it.nutrition }.total(), Modifier.padding(bottom = Spacing.m))
            RowCard {
                dish.parts.forEachIndexed { index, part ->
                    if (index > 0) Line()
                    val recipeId = (part as? MealPart.OfRecipe)?.recipe?.id
                    EatenRow(
                        name = part.name,
                        text = partText(part),
                        nutrition = part.nutrition,
                        onClick = recipeId?.takeIf { it in current.recipeIds }?.let { { onRecipe(it) } },
                    )
                }
            }
            current.soak?.let {
                ZorliftCard(
                    color = ZorliftTheme.colors.water,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.m),
                ) { Text(soakText(it, current.today, saysWhatFor = false)) }
            }
        }
    }
}

/** For example "1 katori" or "Recipe, 1 serving". */
@Composable
internal fun partText(part: MealPart): String =
    when (part) {
        is MealPart.OfFood -> {
            amountText(part.grams, part.variant)
        }

        is MealPart.OfRecipe -> {
            stringResource(
                R.string.add_food_amount,
                stringResource(if (part.recipe.isOwn) R.string.add_food_own_recipe else R.string.add_food_recipe),
                servingsText(part.halfServings),
            )
        }
    }
