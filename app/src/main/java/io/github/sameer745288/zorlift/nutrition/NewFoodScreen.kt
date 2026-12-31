package io.github.sameer745288.zorlift.nutrition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.NameBox
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.parseNumber
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.short
import java.math.RoundingMode

@Composable
fun NewFoodScreen(
    /** What the user searched for. */
    name: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NewFoodViewModel =
        hiltViewModel<NewFoodViewModel, NewFoodViewModel.Factory>(creationCallback = { it.create(name) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onClose() }
    Surface(modifier.fillMaxSize()) {
        EditorPage(
            onBack = onClose,
            action = {},
            button = {
                if (state.saveFailed) SaveFailed()
                MainButton(
                    text = stringResource(state.missing ?: R.string.new_food_save),
                    onClick = viewModel::save,
                    enabled = state.missing == null,
                    large = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        ) {
            PageTitle(stringResource(R.string.new_food_title))
            PageText(stringResource(R.string.new_food_text))
            Spacer(Modifier.height(20.dp))
            NameBox(stringResource(R.string.new_food_name), state.draft.name, viewModel::rename)
            FlowRow(
                modifier = Modifier.selectableGroup().padding(top = Spacing.m),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Diet.entries.forEach {
                    ZorliftChip(
                        text = stringResource(it.label),
                        selected = it == state.draft.diet,
                        onClick = { viewModel.choose(it) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.new_food_for_100_grams),
                style = ZorliftType.section,
                modifier = Modifier.padding(top = 26.dp, bottom = Spacing.s).semantics { heading() },
            )
            Numbers(state, viewModel)
            if (state.isImpossible) {
                Notice(
                    title = stringResource(R.string.new_food_impossible),
                    text = stringResource(R.string.new_food_impossible_text),
                    modifier = Modifier.padding(top = Spacing.m),
                )
            }
            Text(
                text = stringResource(R.string.new_food_unknown),
                color = ZorliftTheme.colors.mut,
                modifier = Modifier.padding(vertical = Spacing.m),
            )
        }
    }
}

@Composable
private fun Numbers(
    state: NewFoodState,
    viewModel: NewFoodViewModel,
) {
    val nutrition = state.draft.nutrition
    val grams = stringResource(R.string.unit_g)
    RowCard {
        NumberRow(
            name = stringResource(R.string.new_food_calories),
            initial = nutrition.kcalTenths.typed(places = 1),
            unit = stringResource(R.string.unit_kcal),
            decimals = 1,
            onTyped = { text -> viewModel.change { it.copy(kcalTenths = text.toWhole(places = 1)) } },
        )
        Line()
        NumberRow(
            name = stringResource(R.string.protein),
            initial = nutrition.proteinMilligrams.typed(places = 3),
            unit = grams,
            decimals = 1,
            onTyped = { text -> viewModel.change { it.copy(proteinMilligrams = text.toWhole(places = 3)) } },
        )
        Line()
        NumberRow(
            name = stringResource(R.string.carbs),
            initial = nutrition.carbsMilligrams.typed(places = 3),
            unit = grams,
            decimals = 1,
            onTyped = { text -> viewModel.change { it.copy(carbsMilligrams = text.toWhole(places = 3)) } },
        )
        Line()
        NumberRow(
            name = stringResource(R.string.fat),
            initial = nutrition.fatMilligrams.typed(places = 3),
            unit = grams,
            decimals = 1,
            onTyped = { text -> viewModel.change { it.copy(fatMilligrams = text.toWhole(places = 3)) } },
        )
        Line()
        NumberRow(
            name = stringResource(R.string.new_food_price),
            initial = state.draft.paise.typed(places = 2),
            unit = stringResource(R.string.rupee_sign),
            decimals = 2,
            isLast = true,
            onTyped = { text -> viewModel.changePrice(text.toWhole(places = 2)) },
        )
    }
}

/** From tenths or thousandths to what the user typed. */
private fun Int?.typed(places: Int): String =
    this
        ?.toBigDecimal()
        ?.movePointLeft(places)
        ?.short()
        .orEmpty()

/** Null when there is no number. A packet never has enough digits to be rounded. */
private fun String.toWhole(places: Int): Int? =
    parseNumber(this)?.movePointRight(places)?.setScale(0, RoundingMode.HALF_UP)?.toInt()
