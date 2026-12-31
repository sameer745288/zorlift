package io.github.sameer745288.zorlift.recipe

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.budget.rupeesText
import io.github.sameer745288.zorlift.budget.toRupees
import io.github.sameer745288.zorlift.budget.wholeRupees
import io.github.sameer745288.zorlift.designsystem.CardButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.SmallCardButton
import io.github.sameer745288.zorlift.designsystem.SmallStrongButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.RecipeFilter
import io.github.sameer745288.zorlift.nutrition.DietMark
import io.github.sameer745288.zorlift.nutrition.PageTitle
import io.github.sameer745288.zorlift.nutrition.SearchField
import io.github.sameer745288.zorlift.nutrition.gramsText
import io.github.sameer745288.zorlift.nutrition.kcalText
import io.github.sameer745288.zorlift.nutrition.proteinText
import io.github.sameer745288.zorlift.shopping.BagButton
import io.github.sameer745288.zorlift.wholeNumber

@Composable
fun RecipesScreen(
    onBack: () -> Unit,
    onRecipe: (id: String) -> Unit,
    onNewRecipe: () -> Unit,
    /** Null when the user is choosing something for the plan. */
    onShopping: (() -> Unit)?,
    modifier: Modifier = Modifier,
    /** What fits today does not help with the plan of another day. */
    offersTonight: Boolean = true,
    viewModel: RecipesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val field = rememberTextFieldState(state.query)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(viewModel::search) }
    Surface(modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().imePadding()) {
            Column(Modifier.padding(horizontal = Spacing.screenEdge)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BackButton(onBack)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        onShopping?.let { BagButton(it) }
                        SmallCardButton(stringResource(R.string.recipe_new), onClick = onNewRecipe)
                    }
                }
                PageTitle(stringResource(R.string.recipes_title))
                SearchField(
                    field = field,
                    label = stringResource(R.string.recipes_search),
                    example = stringResource(R.string.recipes_search_example),
                    modifier = Modifier.padding(top = Spacing.l, bottom = Spacing.m),
                )
            }
            val isLarge = LocalDensity.current.fontScale > 1.3f
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (isLarge) 1 else 2),
                contentPadding =
                    PaddingValues(start = Spacing.screenEdge, end = Spacing.screenEdge, bottom = Spacing.xxl),
                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                wide("filters") { Filters(state, viewModel) }
                content(
                    state = state,
                    offersTonight = offersTonight,
                    onRecipe = onRecipe,
                    onTryAgain = viewModel::tryAgain,
                    onShowAll = {
                        field.clearText()
                        viewModel.choose(RecipeFilter.ALL)
                        viewModel.choose(DietFilter.EVERYTHING)
                    },
                )
            }
        }
    }
}

private fun LazyGridScope.wide(
    key: String,
    content: @Composable () -> Unit,
) = item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }

private fun LazyGridScope.content(
    state: RecipesState,
    offersTonight: Boolean,
    onRecipe: (id: String) -> Unit,
    onTryAgain: () -> Unit,
    onShowAll: () -> Unit,
) {
    when (val content = state.content) {
        RecipesContent.Loading -> {}

        RecipesContent.Failed -> {
            wide("failed") {
                ZorliftCard(color = ZorliftTheme.colors.food, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.recipes_failed), Modifier.padding(bottom = Spacing.l))
                    CardButton(stringResource(R.string.try_again), onTryAgain)
                }
            }
        }

        is RecipesContent.Ready -> {
            content.tonight
                ?.takeIf {
                    offersTonight
                }?.let { wide("tonight") { FitsTonight(it, onClick = { onRecipe(it.recipe.id) }) } }
            items(
                content.recipes,
                key = { it.id },
            ) { RecipeCard(it, content.paise[it.id], onClick = { onRecipe(it.id) }) }
            if (content.recipes.isEmpty()) wide("none") { NoRecipe(state, onShowAll) }
        }
    }
}

@Composable
private fun Filters(
    state: RecipesState,
    viewModel: RecipesViewModel,
) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
    ChipRow {
        (state.content as? RecipesContent.Ready)?.filters.orEmpty().forEach {
            ZorliftChip(stringResource(it.label), selected = it == state.filter, onClick = { viewModel.choose(it) })
        }
    }
    ChipRow {
        DietFilter.entries.forEach {
            ZorliftChip(stringResource(it.label), selected = it == state.diet, onClick = { viewModel.choose(it) })
        }
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) =
    Row(
        modifier =
            Modifier
                .toScreenEdges()
                .selectableGroup()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenEdge),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) { content() }

/** Chips that do not fit go on until the edge of the screen, and not only until that of the text. */
private fun Modifier.toScreenEdges() =
    layout { row, space ->
        val edge = Spacing.screenEdge.roundToPx()
        val placed = row.measure(space.copy(minWidth = space.maxWidth + 2 * edge, maxWidth = space.maxWidth + 2 * edge))
        layout(space.maxWidth, placed.height) { placed.place(-edge, 0) }
    }

@Composable
private fun FitsTonight(
    tonight: Tonight,
    onClick: () -> Unit,
) = Box(
    Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(Radius.hero))
        .background(ZorliftTheme.colors.acc)
        .clickable(role = Role.Button, onClick = onClick),
) {
    val recipe = tonight.recipe
    val colors = ZorliftTheme.colors
    val isLarge = LocalDensity.current.fontScale > 1.3f
    if (!isLarge) {
        DishPicture(recipe, 164.dp, Modifier.align(Alignment.CenterEnd).offset(x = 30.dp))
    }
    Column(
        Modifier
            .heightIn(min = 176.dp)
            .padding(start = Spacing.screenEdge, top = Spacing.xl, bottom = Spacing.xl)
            .padding(end = if (isLarge) Spacing.screenEdge else 150.dp),
    ) {
        Text(stringResource(R.string.recipes_tonight), color = colors.on)
        Text(recipe.name, style = ZorliftType.heading, color = colors.on)
        Text(
            text = tonightText(tonight),
            color = colors.on,
            modifier = Modifier.padding(top = Spacing.xs),
        )
    }
}

@Composable
private fun tonightText(tonight: Tonight): String {
    val kcal = kcalText(tonight.recipe.serving.kcalTenths)
    val protein = gramsText(tonight.recipe.serving.proteinMilligrams)
    val kcalLeft = wholeNumber(tonight.kcalLeft)
    if (tonight.paise == null || tonight.paiseLeft == null) {
        return stringResource(R.string.recipes_tonight_text, kcal, protein, kcalLeft)
    }
    val rupeesLeft = wholeRupees(tonight.paiseLeft.toRupees())
    return stringResource(
        R.string.recipes_tonight_money,
        kcal,
        protein,
        rupeesText(tonight.paise),
        kcalLeft,
        rupeesLeft,
    )
}

@Composable
private fun RecipeCard(
    recipe: Recipe,
    paise: Int?,
    onClick: () -> Unit,
) = Column(
    Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(Radius.cardLarge))
        .background(ZorliftTheme.colors.card)
        .clickable(role = Role.Button, onClick = onClick),
) {
    Box(
        modifier = Modifier.fillMaxWidth().height(118.dp).background(recipe.ground),
        contentAlignment = Alignment.Center,
    ) { DishPicture(recipe, 100.dp) }
    Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.m)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(
                text = recipe.name,
                style = ZorliftType.sub,
                fontWeight = FontWeight.SemiBold,
                // The cards of a row are equally high.
                minLines = if (LocalDensity.current.fontScale > 1.3f) 1 else 2,
                modifier = Modifier.weight(1f),
            )
            DietMark(recipe.diet, Modifier.padding(top = 3.dp))
        }
        Text(
            text = proteinText(recipe.serving.proteinMilligrams),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = 4.dp),
        )
        val minutes = stringResource(R.string.recipe_minutes, recipe.minutes)
        Text(
            text =
                listOfNotNull(
                    paise?.let { rupeesText(it) },
                    if (recipe.isOwn) stringResource(R.string.recipes_minutes_and_yours, minutes) else minutes,
                ).joinToString(),
            color = ZorliftTheme.colors.mut,
        )
    }
}

@Composable
private fun NoRecipe(
    state: RecipesState,
    onShowAll: () -> Unit,
) = ZorliftCard(Modifier.fillMaxWidth()) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val typed = state.query.trim()
        val hasBoth = state.filter != RecipeFilter.ALL && state.diet != DietFilter.EVERYTHING
        Text(
            text =
                when {
                    typed.isNotEmpty() -> stringResource(R.string.recipes_no_match, typed)
                    hasBoth -> stringResource(R.string.recipes_none_of_both)
                    else -> stringResource(R.string.recipes_none)
                },
            style = ZorliftType.card,
            textAlign = TextAlign.Center,
            modifier =
                Modifier.semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
        )
        Text(
            text =
                stringResource(
                    when (state.filter) {
                        RecipeFilter.SAVED -> R.string.recipes_none_saved
                        RecipeFilter.CHEAP -> R.string.recipes_none_cheap
                        else -> R.string.recipes_none_text
                    },
                ),
            color = ZorliftTheme.colors.mut,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp, bottom = Spacing.l),
        )
        SmallStrongButton(stringResource(R.string.recipes_show_all), onShowAll)
    }
}

@get:StringRes
private val RecipeFilter.label: Int
    get() =
        when (this) {
            RecipeFilter.ALL -> R.string.recipes_all
            RecipeFilter.HIGH_PROTEIN -> R.string.recipes_high_protein
            RecipeFilter.CHEAP -> R.string.recipes_cheap
            RecipeFilter.QUICK -> R.string.recipes_quick
            RecipeFilter.SAVED -> R.string.recipes_saved
            RecipeFilter.OWN -> R.string.recipes_own
        }

@get:StringRes
internal val DietFilter.label: Int
    get() =
        when (this) {
            DietFilter.EVERYTHING -> R.string.recipes_everything
            DietFilter.VEGETARIAN -> R.string.diet_vegetarian
            DietFilter.WITH_EGGS -> R.string.recipes_with_eggs
        }
