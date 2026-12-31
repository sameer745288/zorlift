package io.github.sameer745288.zorlift.shopping

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.budget.toRupees
import io.github.sameer745288.zorlift.budget.wholeRupees
import io.github.sameer745288.zorlift.designsystem.RoundStep
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.designsystem.spoken
import io.github.sameer745288.zorlift.designsystem.spokenOnChange
import io.github.sameer745288.zorlift.designsystem.spokenOnChangeOf
import io.github.sameer745288.zorlift.domain.food.CostTotal
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.nutrition.ChangeFailed
import io.github.sameer745288.zorlift.nutrition.Line
import io.github.sameer745288.zorlift.nutrition.PageText
import io.github.sameer745288.zorlift.nutrition.PageTitle
import io.github.sameer745288.zorlift.nutrition.RowCard
import io.github.sameer745288.zorlift.nutrition.amountText
import io.github.sameer745288.zorlift.nutrition.halvesText
import io.github.sameer745288.zorlift.nutrition.proteinText
import io.github.sameer745288.zorlift.recipe.DishPicture
import io.github.sameer745288.zorlift.routine.EditorPage

@Composable
internal fun PickRecipesPage(
    state: ShoppingState.Picking,
    viewModel: ShoppingViewModel,
    onBack: () -> Unit,
) = EditorPage(
    onBack = onBack,
    action = {},
    button = {
        if (state.changeFailed) ChangeFailed()
        Sum(state)
        StrongButton(
            text = stringResource(R.string.shopping_make),
            onClick = viewModel::makeList,
            large = true,
            modifier = Modifier.fillMaxWidth(),
        )
    },
) {
    PageTitle(stringResource(R.string.shopping_pick_title))
    val planned = state.plannedMeals
    PageText(
        if (planned == 0) {
            stringResource(R.string.shopping_pick_text)
        } else {
            pluralStringResource(R.plurals.shopping_pick_planned, planned, planned)
        },
    )
    if (state.fromPlan.isNotEmpty()) {
        SectionTitle(stringResource(R.string.shopping_from_plan))
        Recipes(state.fromPlan, viewModel)
    }
    if (state.nextToThem.isNotEmpty()) {
        // Without recipes there is nothing that they could be next to.
        val title = if (state.fromPlan.isEmpty()) R.string.shopping_from_plan else R.string.shopping_next_to_them
        SectionTitle(stringResource(title))
        RowCard {
            state.nextToThem.forEachIndexed { index, picked ->
                if (index > 0) Line()
                FoodRow(picked) { viewModel.want(picked, it) }
            }
        }
    }
    if (state.others.isNotEmpty()) {
        if (planned == 0) {
            Spacer(Modifier.height(Spacing.l))
        } else {
            SectionTitle(stringResource(R.string.shopping_other_recipes))
        }
        Recipes(state.others, viewModel)
    }
    Spacer(Modifier.height(Spacing.m))
}

@Composable
private fun Sum(state: ShoppingState.Picking) =
    FlowRow(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp)
                .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(shoppingServingsText(state.halfServings))
        Text(
            text =
                when {
                    state.cost != null && state.cost.paise > 0 -> {
                        costText(state.cost)
                    }

                    state.thingsToBuy > 0 -> {
                        pluralStringResource(R.plurals.shopping_things, state.thingsToBuy, state.thingsToBuy)
                    }

                    state.isNothingPicked -> {
                        stringResource(R.string.shopping_nothing_picked)
                    }

                    else -> {
                        stringResource(R.string.shopping_all_at_home)
                    }
                },
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.spokenOnChange(),
        )
    }

/** For example "₹135 to buy, 1 without a price". */
@Composable
private fun costText(cost: CostTotal): String {
    val rupees = stringResource(R.string.shopping_to_buy, wholeRupees(cost.paise.toRupees()))
    if (cost.withoutPrice == 0) return rupees
    return "$rupees, ${stringResource(R.string.shopping_without_price, cost.withoutPrice)}"
}

@Composable
private fun Recipes(
    recipes: List<PickedRecipe>,
    viewModel: ShoppingViewModel,
) = RowCard {
    recipes.forEachIndexed { index, picked ->
        if (index > 0) Line()
        RecipeRow(picked, onFewer = { viewModel.fewer(picked) }, onMore = { viewModel.more(picked) })
    }
}

@Composable
private fun RecipeRow(
    picked: PickedRecipe,
    onFewer: () -> Unit,
    onMore: () -> Unit,
) {
    val recipe = picked.recipe
    val dish: @Composable (Modifier) -> Unit = {
        Row(it, Arrangement.spacedBy(Spacing.s), Alignment.CenterVertically) {
            DishPicture(recipe, 44.dp)
            Column(Modifier.weight(1f)) {
                Text(recipe.name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
                val protein = proteinText(recipe.serving.proteinMilligrams)
                val minutes = stringResource(R.string.recipe_minutes, recipe.minutes)
                Text(listOf(protein, minutes.unbroken()).joinToString(), color = ZorliftTheme.colors.mut)
            }
        }
    }
    if (isTight()) {
        Column(Modifier.fillMaxWidth().padding(vertical = Spacing.s), Arrangement.spacedBy(Spacing.xs)) {
            dish(Modifier.fillMaxWidth())
            Servings(picked, onFewer, onMore)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            dish(Modifier.weight(1f))
            Servings(picked, onFewer, onMore)
        }
    }
}

/** Keeps the number and its unit on one line. */
private fun String.unbroken() = replace(' ', '\u00A0')

@Composable
private fun Servings(
    picked: PickedRecipe,
    onFewer: () -> Unit,
    onMore: () -> Unit,
) = Row(verticalAlignment = Alignment.CenterVertically) {
    val colors = ZorliftTheme.colors
    val halves = picked.halfServings
    RoundStep(
        sign = "−",
        label = stringResource(R.string.shopping_fewer, picked.recipe.name),
        onClick = onFewer,
        fill = colors.surf,
        enabled = halves > 0,
    )
    val servings = shoppingServingsText(halves)
    Text(
        text = if (halves == 0) "0" else halvesText(halves),
        style = ZorliftType.card,
        color = if (halves == 0) colors.mut else colors.ink,
        textAlign = TextAlign.Center,
        modifier =
            Modifier
                .widthIn(min = 32.dp)
                .padding(horizontal = 2.dp)
                .spokenOnChangeOf(halves)
                .spoken("${picked.recipe.name}, $servings"),
    )
    RoundStep(
        sign = "+",
        label = stringResource(R.string.shopping_more, picked.recipe.name),
        onClick = onMore,
        fill = colors.acc,
        textColor = colors.on,
        enabled = halves < ShoppingViewModel.MOST_SERVINGS * 2,
    )
}

@Composable
private fun FoodRow(
    picked: PickedFood,
    onWant: (Boolean) -> Unit,
) = TickRow(picked.isWanted, onWant) {
    val name = picked.food.name
    val isCooked = picked.variant.form == FoodForm.COOKED
    FlowRow(
        modifier = Modifier.weight(1f),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (isCooked) stringResource(R.string.shopping_name_cooked, name) else name,
            style = ZorliftType.sub,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(end = Spacing.m),
        )
        Text(amountText(picked.grams, picked.variant.portions), color = ZorliftTheme.colors.mut)
    }
}
