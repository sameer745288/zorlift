package io.github.sameer745288.zorlift.budget

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.SmallQuietButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.nutrition.Line
import io.github.sameer745288.zorlift.nutrition.PageText
import io.github.sameer745288.zorlift.nutrition.PageTitle
import io.github.sameer745288.zorlift.nutrition.RowCard
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.shopping.SectionTitle

/** Every price that the user entered, and what is still missing. */
@Composable
fun PricesScreen(
    onBack: () -> Unit,
    onPrice: (foodId: String) -> Unit,
    onAddFood: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PricesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        EditorPage(
            onBack = onBack,
            action = {},
            button = { QuietButton(stringResource(R.string.shopping_add_food), onAddFood, Modifier.fillMaxWidth()) },
        ) {
            PageTitle(stringResource(R.string.prices_title))
            val known = current.foodsOfMeals - current.missing.size
            PageText(stringResource(R.string.prices_known, known, current.foodsOfMeals))
            if (current.missing.isNotEmpty()) Missing(current, onPrice)
            if (current.prices.isNotEmpty()) {
                SectionTitle(stringResource(R.string.prices_yours), stringResource(R.string.prices_tap))
                RowCard {
                    current.prices.forEachIndexed { index, priced ->
                        if (index > 0) Line()
                        PriceRow(
                            priced = priced,
                            onClick = { onPrice(priced.food.id) },
                            text = stringResource(R.string.price_since, sinceText(priced.price.since, current.today)),
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.prices_private),
                color = ZorliftTheme.colors.mut,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = Spacing.m),
            )
        }
    }
}

@Composable
private fun Missing(
    state: PricesState,
    onPrice: (foodId: String) -> Unit,
) {
    val leftOut = pluralStringResource(R.plurals.prices_meals_left_out, state.mealsLeftOut, state.mealsLeftOut)
    SectionTitle(stringResource(R.string.prices_none_yet), leftOut)
    RowCard {
        state.missing.forEachIndexed { index, missing ->
            if (index > 0) Line()
            MissingPriceRow(missing.food.name, onClick = { onPrice(missing.food.id) }, text = mealsText(missing.meals))
        }
    }
}

/** For example "Rajma rice, curd" or "Dal tadka, 3 roti and 4 more". */
@Composable
private fun mealsText(meals: List<String>): String? {
    val first = meals.firstOrNull() ?: return null
    return if (meals.size == 1) first else stringResource(R.string.prices_and_more, first, meals.size - 1)
}

/** A food that waits for its price. */
@Composable
internal fun MissingPriceRow(
    food: String,
    onClick: () -> Unit,
    text: String? = null,
) {
    val row = Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = Spacing.xs)
    val name: @Composable (Modifier) -> Unit = {
        Column(it) {
            Text(food, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
            text?.let { Text(it, color = ZorliftTheme.colors.mut) }
        }
    }
    val button: @Composable () -> Unit = {
        SmallQuietButton(
            text = stringResource(R.string.price_add),
            onClick = onClick,
            spoken = stringResource(R.string.price_add_for, food),
        )
    }
    // Next to the button, large text breaks in the middle of a word.
    if (isTight()) {
        Column(row, Arrangement.spacedBy(Spacing.xs)) {
            name(Modifier)
            button()
        }
    } else {
        Row(row, Arrangement.spacedBy(Spacing.s), Alignment.CenterVertically) {
            name(Modifier.weight(1f))
            button()
        }
    }
}

@Composable
internal fun PriceRow(
    priced: PricedFood,
    onClick: () -> Unit,
    text: String? = null,
) {
    val modifier =
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(vertical = 10.dp)
    val name: @Composable (Modifier) -> Unit = {
        Column(it) {
            Text(priced.food.name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
            text?.let { Text(it, color = ZorliftTheme.colors.mut) }
        }
    }
    val price = priceText(priced.price, priced.food)
    if (isTight()) {
        Column(modifier) {
            name(Modifier)
            Text(price)
        }
    } else {
        Row(modifier, Arrangement.spacedBy(Spacing.s), Alignment.CenterVertically) {
            name(Modifier.weight(1f))
            Text(price, color = ZorliftTheme.colors.mut)
        }
    }
}
