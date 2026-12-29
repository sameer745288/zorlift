package io.github.sameer745288.zorlift.nutrition

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.UndoBar
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.food.Eaten
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.routine.EditorPage

@Composable
fun LoggedMealScreen(
    meal: Meal,
    onBack: () -> Unit,
    onAddFood: () -> Unit,
    onFood: (entryId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoggedMealViewModel =
        hiltViewModel<LoggedMealViewModel, LoggedMealViewModel.Factory>(creationCallback = { it.create(meal) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        // Nothing is left to show, and the page of the day also offers Undo.
        LaunchedEffect(current.foods.isEmpty()) { if (current.foods.isEmpty()) onBack() }
        EditorPage(
            onBack = onBack,
            action = {},
            button = {
                current.undoable?.let {
                    UndoBar(
                        text = undoText(it),
                        undo = stringResource(R.string.undo),
                        onUndo = viewModel::undo,
                        onGone = viewModel::forgetUndo,
                    )
                }
                MainButton(
                    text = stringResource(R.string.add_food_title, stringResource(meal.label).lowercase()),
                    onClick = onAddFood,
                    large = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        ) {
            PageTitle(stringResource(meal.label))
            PageText(stringResource(R.string.logged_today))
            ZorliftCard(Modifier.fillMaxWidth().padding(vertical = Spacing.m).padding(top = 6.dp)) {
                val nutrition = current.total.nutrition
                BigKcal(nutrition.kcalTenths, stringResource(R.string.unit_kcal))
                Nutrients(nutrition, ZorliftType.card, Modifier.padding(top = Spacing.l))
            }
            Missing(current.total, Modifier.padding(bottom = Spacing.m))
            if (current.undoFailed) ChangeFailed(Modifier.padding(bottom = Spacing.m))
            Foods(current.foods, onFood)
        }
    }
}

@Composable
private fun Foods(
    foods: List<LoggedFood>,
    onFood: (entryId: String) -> Unit,
) = RowCard {
    foods.forEachIndexed { index, logged ->
        if (index > 0) Line()
        EatenRow(
            name = logged.entry.name,
            text =
                when (val eaten = logged.entry.eaten) {
                    is Eaten.OfFood -> amountText(eaten.grams, logged.variant)
                    is Eaten.OfRecipe -> servingsText(eaten.halfServings)
                },
            nutrition = logged.entry.nutrition,
            onClick = { onFood(logged.entry.id) },
            mark = logged.diet?.let { { DietMark(it) } },
        )
    }
}
