package io.github.sameer745288.zorlift.budget

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.NumberStepper
import io.github.sameer745288.zorlift.designsystem.SmallCardButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StepperLabels
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.spokenOnChangeOf
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.nutrition.ChangeFailed
import io.github.sameer745288.zorlift.nutrition.Line
import io.github.sameer745288.zorlift.nutrition.PageText
import io.github.sameer745288.zorlift.nutrition.PageTitle
import io.github.sameer745288.zorlift.nutrition.RowCard
import io.github.sameer745288.zorlift.recipe.label
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.shopping.SectionTitle

/** What the user can spend on food, and what they pay for it. */
@Composable
fun BudgetScreen(
    onBack: () -> Unit,
    onPrice: (foodId: String) -> Unit,
    onPrices: () -> Unit,
    /** Puts something in the kitchen. */
    onAddFood: () -> Unit,
    onKitchen: () -> Unit,
    onPlan: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BudgetViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        val firstMissing = current.missing.firstOrNull()?.takeIf { current.needsPrices }
        EditorPage(
            onBack = onBack,
            action = {},
            button = {
                if (current.changeFailed) ChangeFailed()
                val hasAmount = current.budget.rupeesAMonth != null
                StrongButton(
                    text =
                        when {
                            firstMissing != null -> stringResource(R.string.budget_add_prices)
                            hasAmount -> stringResource(R.string.budget_plan)
                            else -> stringResource(R.string.budget_needs_amount)
                        },
                    onClick = {
                        viewModel.leaveFirst()
                        if (firstMissing != null) onPrice(firstMissing.id) else onPlan()
                    },
                    enabled = firstMissing != null || hasAmount,
                    large = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        ) {
            PageTitle(stringResource(R.string.budget_title))
            PageText(stringResource(R.string.budget_text))
            if (current.isFirst) FirstAmount(current, viewModel::type) else Amount(current.budget, viewModel)
            SectionTitle(stringResource(R.string.budget_diet))
            DietChips(current.budget.diet, viewModel::choose)
            SectionTitle(stringResource(R.string.shopping_at_home), stringResource(R.string.budget_used_first))
            AtHome(current, viewModel::change, onAddFood, onKitchen)
            Prices(current, onPrice, onPrices)
        }
    }
}

@Composable
private fun FirstAmount(
    state: BudgetState,
    onTyped: (Int?) -> Unit,
) = ZorliftCard(
    color = ZorliftTheme.colors.food,
    modifier = Modifier.fillMaxWidth().padding(top = Spacing.xl),
) {
    val question = stringResource(R.string.budget_question)
    // The field says it too.
    Text(question, modifier = Modifier.clearAndSetSemantics {})
    RupeeInput(
        initial =
            state.budget.rupeesAMonth
                ?.toString()
                .orEmpty(),
        label = question,
        onTyped = { onTyped(it.toIntOrNull()) },
        modifier = Modifier.padding(vertical = Spacing.s),
    )
    val aDay =
        when {
            state.isTooLittle -> stringResource(R.string.budget_too_little, wholeRupees(FoodBudget.STEP))
            else -> aDayText(state.budget) ?: stringResource(R.string.budget_a_day_unknown)
        }
    Text(
        text = aDay,
        modifier = Modifier.spokenOnChangeOf(aDay),
    )
}

@Composable
private fun Amount(
    budget: FoodBudget,
    viewModel: BudgetViewModel,
) = ZorliftCard(
    color = ZorliftTheme.colors.food,
    modifier = Modifier.fillMaxWidth().padding(top = Spacing.xl),
) {
    Text(stringResource(R.string.budget_month))
    NumberStepper(
        value = budget.rupeesAMonth?.let { wholeRupees(it) } ?: "–",
        unit = null,
        labels =
            StepperLabels(
                decrease = stringResource(R.string.budget_less),
                increase = stringResource(R.string.budget_more),
                type = stringResource(R.string.budget_type),
            ),
        onDecrease = { viewModel.step(isUp = false) },
        onIncrease = { viewModel.step(isUp = true) },
        onTyped = { text -> text.filter { it.isDigit() }.toIntOrNull()?.let(viewModel::type) },
        style = ZorliftType.bigNumber,
    )
    Text(
        text = aDayText(budget).orEmpty(),
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** For example "₹120 a day". */
@Composable
internal fun aDayText(budget: FoodBudget): String? =
    budget.rupeesADay?.let { stringResource(R.string.budget_a_day, wholeRupees(it)) }

@Composable
internal fun DietChips(
    chosen: DietFilter,
    onChoose: (DietFilter) -> Unit,
) = FlowRow(
    modifier = Modifier.selectableGroup(),
    // All three fit in one line.
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    listOf(DietFilter.VEGETARIAN, DietFilter.WITH_EGGS, DietFilter.EVERYTHING).forEach {
        TickChip(stringResource(it.label), isSelected = it == chosen, onClick = { onChoose(it) })
    }
}

@Composable
private fun AtHome(
    state: BudgetState,
    onChange: (Food, isAtHome: Boolean) -> Unit,
    onAdd: () -> Unit,
    onKitchen: () -> Unit,
) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    state.kitchen.forEach { (food, isAtHome) ->
        TickChip(food.name, isAtHome, onClick = { onChange(food, !isAtHome) }, role = Role.Checkbox)
    }
    if (state.moreAtHome == 0) {
        SmallCardButton(stringResource(R.string.budget_add), onClick = onAdd)
    } else {
        SmallCardButton(stringResource(R.string.budget_more_at_home, state.moreAtHome), onKitchen)
    }
}

/** What is missing until a full day is possible, and then what the user pays for the foods of most meals. */
@Composable
private fun Prices(
    state: BudgetState,
    onPrice: (foodId: String) -> Unit,
    onPrices: () -> Unit,
) {
    val known = state.foodsOfMeals - state.missing.size
    SectionTitle(
        text = stringResource(R.string.prices_title),
        hint =
            if (state.needsPrices) {
                stringResource(R.string.budget_prices_known, known, state.foodsOfMeals)
            } else {
                stringResource(R.string.prices_tap)
            },
    )
    RowCard {
        if (state.needsPrices) {
            state.missing.take(MOST_MISSING).forEach {
                MissingPriceRow(it.name, onClick = { onPrice(it.id) })
                Line()
            }
        } else {
            state.prices.forEach {
                PriceRow(it, onClick = { onPrice(it.food.id) })
                Line()
            }
        }
        AllPricesRow(state, onPrices)
    }
    val count = state.missingForADay ?: 0
    if (state.needsPrices && count > 0) {
        Text(
            text =
                pluralStringResource(
                    if (known == 0) R.plurals.budget_prices_enough else R.plurals.budget_prices_more_enough,
                    count,
                    count,
                ),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = Spacing.m),
        )
    }
}

@Composable
private fun AllPricesRow(
    state: BudgetState,
    onClick: () -> Unit,
) = Row(
    modifier =
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Text(
            text = stringResource(R.string.budget_all_foods, state.foodsOfMeals),
            style = ZorliftType.sub,
            fontWeight = FontWeight.SemiBold,
        )
        val missing = state.missing.size
        if (!state.needsPrices && missing > 0) {
            Text(
                text = pluralStringResource(R.plurals.budget_without_price, missing, missing),
                color = ZorliftTheme.colors.mut,
            )
        }
    }
    Icon(painterResource(R.drawable.ic_forward), contentDescription = null, tint = ZorliftTheme.colors.mut)
}

private const val MOST_MISSING = 4
