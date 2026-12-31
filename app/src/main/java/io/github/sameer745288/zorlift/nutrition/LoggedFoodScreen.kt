package io.github.sameer745288.zorlift.nutrition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.SmallStepper
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.domain.food.Eaten
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.routine.EditorPage

@Composable
fun LoggedFoodScreen(
    entryId: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoggedFoodViewModel =
        hiltViewModel<LoggedFoodViewModel, LoggedFoodViewModel.Factory>(creationCallback = { it.create(entryId) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isDone by viewModel.isDone.collectAsStateWithLifecycle()
    LaunchedEffect(isDone) { if (isDone) onClose() }
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        val entry = current.logged.entry
        val food = current.logged.food
        EditorPage(
            onBack = onClose,
            action = { food?.let { DietLabel(it.diet) } },
            button = {
                if (current.saveFailed) SaveFailed()
                val canSave = current.canSave
                StrongButton(
                    text = stringResource(if (canSave) R.string.logged_save else R.string.food_needs_amount),
                    onClick = viewModel::save,
                    enabled = canSave,
                    large = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                PlainButton(
                    text = stringResource(R.string.logged_delete, stringResource(entry.meal.label).lowercase()),
                    onClick = viewModel::delete,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        ) {
            PageTitle(entry.name)
            food?.detail?.let { PageText(it) }
            val corrected = current.corrected
            when (val eaten = corrected.entry.eaten) {
                is Eaten.OfFood -> {
                    if (food == null) {
                        Totals(entry.nutrition, entry.paise)
                    } else {
                        AmountEditor(
                            food = food,
                            variant = corrected.variant,
                            grams = eaten.grams,
                            nutrition = corrected.entry.nutrition,
                            onForm = viewModel::choose,
                            onGrams = viewModel::change,
                            paise = corrected.entry.paise,
                        )
                    }
                }

                is Eaten.OfRecipe -> {
                    Servings(eaten.halfServings, viewModel::changeServings)
                    Totals(corrected.entry.nutrition, corrected.entry.paise)
                }
            }
            WhichMeal(corrected.entry.meal, viewModel::choose)
        }
    }
}

@Composable
internal fun Servings(
    halves: Int,
    onChange: (halves: Int) -> Unit,
) = RowCard(Modifier.padding(top = Spacing.xxl)) {
    SmallStepper(
        name = stringResource(R.string.servings),
        value = halvesText(halves),
        decreaseLabel = stringResource(R.string.recipe_fewer_servings),
        increaseLabel = stringResource(R.string.recipe_more_servings),
        onDecrease = { onChange(halves - 1) },
        onIncrease = { onChange(halves + 1) },
        canDecrease = halves > 1,
        fill = ZorliftTheme.colors.surf,
    )
}

@Composable
private fun WhichMeal(
    chosen: Meal,
    onChoose: (Meal) -> Unit,
) = Column(Modifier.padding(vertical = Spacing.xl)) {
    Text(stringResource(R.string.logged_which_meal), color = ZorliftTheme.colors.mut)
    FlowRow(
        modifier = Modifier.selectableGroup().padding(top = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Meal.entries.forEach {
            ZorliftChip(stringResource(it.label), selected = it == chosen, onClick = { onChoose(it) })
        }
    }
}
