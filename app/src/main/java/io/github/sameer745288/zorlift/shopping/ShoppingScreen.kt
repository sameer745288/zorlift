package io.github.sameer745288.zorlift.shopping

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.budget.rupeesText
import io.github.sameer745288.zorlift.budget.toRupees
import io.github.sameer745288.zorlift.budget.wholeRupees
import io.github.sameer745288.zorlift.budget.withoutPriceText
import io.github.sameer745288.zorlift.designsystem.PageHeading
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.SmallCardButton
import io.github.sameer745288.zorlift.designsystem.SmallQuietButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.UndoBar
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.asButton
import io.github.sameer745288.zorlift.domain.food.CostTotal
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.ShoppingItem
import io.github.sameer745288.zorlift.exercise.ChoiceRing
import io.github.sameer745288.zorlift.nutrition.ChangeFailed
import io.github.sameer745288.zorlift.nutrition.Line
import io.github.sameer745288.zorlift.nutrition.PageText
import io.github.sameer745288.zorlift.nutrition.PageTitle
import io.github.sameer745288.zorlift.nutrition.RowCard
import io.github.sameer745288.zorlift.recipe.ButtonIcon
import io.github.sameer745288.zorlift.routine.EditorPage

/** What to buy for the meals of the week. Without a list it starts with what to cook. */
@Composable
fun ShoppingScreen(
    /** Goes on the list. Null when the user did not come from one. */
    recipeId: String?,
    servings: Int,
    onBack: () -> Unit,
    onRecipes: () -> Unit,
    onAddFood: () -> Unit,
    onKitchen: () -> Unit,
    onPrice: (foodId: String) -> Unit,
    onPrices: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ShoppingViewModel =
        hiltViewModel<ShoppingViewModel, ShoppingViewModel.Factory>(
            creationCallback = { it.create(recipeId, servings) },
        ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        when (val current = state) {
            null -> {}

            is ShoppingState.Picking -> {
                BackHandler(enabled = current.hasList, onBack = viewModel::backToList)
                PickRecipesPage(
                    state = current,
                    viewModel = viewModel,
                    onBack = if (current.hasList) viewModel::backToList else onBack,
                )
            }

            is ShoppingState.Listing -> {
                ListPage(
                    state = current,
                    viewModel = viewModel,
                    onBack = onBack,
                    onRecipes = onRecipes,
                    onAddFood = onAddFood,
                    onKitchen = onKitchen,
                    onAddPrices = { foods -> foods.singleOrNull()?.let { onPrice(it.id) } ?: onPrices() },
                )
            }
        }
    }
}

/** The way to it from other pages. */
@Composable
internal fun BagButton(onClick: () -> Unit) {
    val label = stringResource(R.string.shopping_title)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = ZorliftTheme.colors.card,
        modifier = Modifier.size(48.dp).semantics { contentDescription = label }.asButton(),
    ) { ButtonIcon(R.drawable.ic_bag) }
}

@Composable
private fun ListPage(
    state: ShoppingState.Listing,
    viewModel: ShoppingViewModel,
    onBack: () -> Unit,
    onRecipes: () -> Unit,
    onAddFood: () -> Unit,
    onKitchen: () -> Unit,
    onAddPrices: (List<Food>) -> Unit,
) = EditorPage(
    onBack = onBack,
    action = { SmallCardButton(stringResource(R.string.shopping_change), viewModel::changeRecipes) },
    button = {
        val inTheBag = state.inTheBag
        state.undoable?.let {
            UndoBar(
                text =
                    when (it) {
                        is ListChange.PutAway -> {
                            pluralStringResource(R.plurals.shopping_was_put_away, it.foods, it.foods)
                        }

                        is ListChange.Added -> {
                            stringResource(R.string.shopping_was_added, it.recipe)
                        }
                    },
                undo = stringResource(R.string.undo),
                onUndo = viewModel::undo,
                onGone = viewModel::forgetUndo,
            )
        }
        if (inTheBag > 0) {
            StrongButton(
                text =
                    if (inTheBag == state.items.toBuy.size) {
                        stringResource(R.string.shopping_put_all_away)
                    } else {
                        pluralStringResource(R.plurals.shopping_put_away, inTheBag, inTheBag)
                    },
                onClick = viewModel::putInKitchen,
                large = true,
                modifier = Modifier.fillMaxWidth(),
            )
        } else if (state.items.toBuy.isEmpty()) {
            StrongButton(
                text = stringResource(R.string.shopping_cook),
                onClick = onRecipes,
                large = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    },
) {
    PageTitle(stringResource(R.string.shopping_title))
    listedFor(state)?.let { PageText(it) }
    if (state.changeFailed) ChangeFailed(Modifier.padding(top = Spacing.m))
    if (state.isOutdated) Outdated(viewModel::updateList)
    if (state.items.toBuy.isEmpty()) {
        NothingToBuy(state)
    } else {
        LeftToBuy(state.items.toBuy.size, state.inTheBag, state.cost?.left?.takeUnless { it.isUnknown })
        state.cost?.let { WithoutPrice(it) { onAddPrices(it.withoutPrice) } }
        val bySection = state.items.toBuy.groupBy { it.food.group }
        ShoppingGroup.entries.forEach { group ->
            bySection[group]?.let { items ->
                SectionTitle(stringResource(group.label))
                RowCard {
                    items.forEachIndexed { index, item ->
                        if (index > 0) Line()
                        ItemRow(
                            item = item,
                            price = state.cost?.let { priceOf(item, it) },
                            onTick = { viewModel.tick(item, it) },
                            onTakeOff = { viewModel.takeOff(item) },
                        )
                    }
                }
            }
        }
    }
    if (state.items.atHome.isNotEmpty()) {
        SectionTitle(stringResource(R.string.shopping_at_home))
        RowCard {
            state.items.atHome.forEachIndexed { index, item ->
                if (index > 0) Line()
                AtHomeRow(item) { viewModel.runsLow(item) }
            }
        }
    }
    Buttons(onAddFood, onKitchen)
    if (state.items.toBuy.isNotEmpty()) {
        Text(
            text =
                stringResource(
                    if (state.cost == null) R.string.shopping_amounts else R.string.shopping_amounts_and_prices,
                ),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = Spacing.s),
        )
    }
}

/** Side by side, or below each other when large text needs the width. */
@Composable
private fun Buttons(
    onAddFood: () -> Unit,
    onKitchen: () -> Unit,
) {
    val add = stringResource(R.string.shopping_add_food)
    val kitchen = stringResource(R.string.kitchen_title)
    val space = Modifier.padding(top = Spacing.l, bottom = Spacing.xs)
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(space, Arrangement.spacedBy(Spacing.s)) {
            QuietButton(add, onAddFood, Modifier.fillMaxWidth())
            QuietButton(kitchen, onKitchen, Modifier.fillMaxWidth())
        }
    } else {
        Row(space, Arrangement.spacedBy(Spacing.s)) {
            QuietButton(add, onAddFood, Modifier.weight(1f))
            QuietButton(kitchen, onKitchen, Modifier.weight(1f))
        }
    }
}

@Composable
private fun listedFor(state: ShoppingState.Listing): String? =
    when {
        state.recipes > 0 -> {
            stringResource(
                R.string.shopping_for,
                pluralStringResource(R.plurals.shopping_recipes, state.recipes, state.recipes),
                shoppingServingsText(state.halfServings),
            )
        }

        state.hasFoods -> {
            null
        }

        else -> {
            stringResource(R.string.shopping_no_recipes)
        }
    }

@Composable
private fun Outdated(onUpdate: () -> Unit) =
    ZorliftCard(
        color = ZorliftTheme.colors.water,
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.l).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(stringResource(R.string.shopping_outdated), style = ZorliftType.section)
        Text(stringResource(R.string.shopping_outdated_text), Modifier.padding(top = 4.dp, bottom = Spacing.m))
        SmallCardButton(stringResource(R.string.shopping_update), onUpdate)
    }

/** In rupees once something has a price. */
@Composable
private fun LeftToBuy(
    all: Int,
    inTheBag: Int,
    cost: CostTotal?,
) {
    val colors = ZorliftTheme.colors
    ZorliftCard(
        color = colors.acc,
        contentColor = colors.on,
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.l).semantics(mergeDescendants = true) {},
    ) {
        Text(
            cost?.let { wholeRupees(it.paise.toRupees()) } ?: (all - inTheBag).toString(),
            style = ZorliftType.bigNumber,
        )
        val left = stringResource(R.string.shopping_left)
        val bag = stringResource(R.string.shopping_in_the_bag, inTheBag, all)
        if (LocalDensity.current.fontScale > 1.3f) {
            Text(left)
            Text(bag)
        } else {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text(left)
                Text(bag)
            }
        }
        // Lime is as light in the dark, and so is what lies on it.
        Box(
            Modifier
                .padding(top = Spacing.m)
                .fillMaxWidth()
                .height(12.dp)
                .background(Color.White, CircleShape),
        ) {
            if (inTheBag > 0) {
                Box(
                    Modifier
                        .fillMaxWidth((inTheBag.toFloat() / all).coerceAtLeast(0.05f))
                        .height(12.dp)
                        .background(colors.on, CircleShape),
                )
            }
        }
    }
}

/** Something without a price is not free. */
@Composable
private fun WithoutPrice(
    cost: ListCost,
    onAdd: () -> Unit,
) {
    val foods = cost.withoutPrice
    if (foods.isEmpty()) return
    ZorliftCard(
        color = ZorliftTheme.colors.water,
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.m),
    ) {
        Text(withoutPriceText(foods), style = ZorliftType.section)
        Text(
            text =
                if (cost.left.isUnknown) {
                    stringResource(R.string.shopping_cost_unknown)
                } else {
                    val rupees = wholeRupees(cost.left.paise.toRupees())
                    pluralStringResource(R.plurals.shopping_not_in_it, foods.size, rupees)
                },
            modifier = Modifier.padding(top = 4.dp, bottom = Spacing.m),
        )
        SmallCardButton(
            text = stringResource(if (foods.size == 1) R.string.price_add else R.string.budget_add_prices),
            onClick = onAdd,
        )
    }
}

private const val NO_PRICE = "–"

/** For example "₹11", or "–" without a price. What was added by hand has no amount, and so nothing to pay for. */
@Composable
private fun priceOf(
    item: ShoppingItem,
    cost: ListCost,
): String? = if (item.grams == null) null else cost.ofFoods[item.food.id]?.let { rupeesText(it) } ?: NO_PRICE

@Composable
private fun NothingToBuy(state: ShoppingState.Listing) =
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 48.dp, bottom = Spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val colors = ZorliftTheme.colors
        Box(Modifier.size(148.dp).background(colors.acc, CircleShape), contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(R.drawable.ic_bag),
                contentDescription = null,
                tint = colors.on,
                modifier = Modifier.size(76.dp),
            )
        }
        val isEmpty = state.recipes == 0 && !state.hasFoods
        PageHeading(
            text = stringResource(if (isEmpty) R.string.shopping_empty else R.string.shopping_done),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.xxl),
        )
        Text(
            text =
                when {
                    isEmpty -> {
                        stringResource(R.string.shopping_empty_text)
                    }

                    state.recipes == 0 -> {
                        stringResource(R.string.shopping_done_foods)
                    }

                    else -> {
                        pluralStringResource(R.plurals.shopping_done_recipes, state.recipes, state.recipes)
                    }
                },
            style = ZorliftType.sub,
            color = colors.mut,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.s),
        )
    }

@Composable
private fun ItemRow(
    item: ShoppingItem,
    price: String?,
    onTick: (Boolean) -> Unit,
    onTakeOff: () -> Unit,
) {
    val note = itemNote(item)
    val amount = item.grams?.let { itemAmount(it, item) }
    TickRow(item.isTicked, onTick) {
        val isStacked = LocalDensity.current.fontScale > 1.3f
        Column(Modifier.weight(1f)) {
            Text(
                text = item.food.name,
                style = ZorliftType.sub,
                fontWeight = FontWeight.SemiBold,
                color = if (item.isTicked) ZorliftTheme.colors.mut else Color.Unspecified,
                textDecoration = if (item.isTicked) TextDecoration.LineThrough else null,
            )
            note?.let { Text(it, color = ZorliftTheme.colors.mut) }
            if (isStacked && amount != null) {
                val known = price.takeIf { it != NO_PRICE }
                Text(listOfNotNull(amount, known).joinToString(), color = ZorliftTheme.colors.mut)
            }
        }
        if (!isStacked && amount != null) {
            Text(amount, color = ZorliftTheme.colors.mut, textAlign = TextAlign.End)
            price?.let {
                val spoken = if (it == NO_PRICE) stringResource(R.string.prices_none_yet) else it
                Text(
                    text = it,
                    color = if (item.isTicked) ZorliftTheme.colors.mut else ZorliftTheme.colors.ink,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(min = 34.dp).semantics { contentDescription = spoken },
                )
            }
        }
        // A meal does not need it, so the user can change their mind.
        if (item.isAdded && amount == null) {
            // Puts the cross itself, not its larger touch area, below the amounts.
            IconButton(onTakeOff, Modifier.offset(x = 12.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.shopping_take_off, item.food.name),
                    tint = ZorliftTheme.colors.mut,
                )
            }
        }
    }
}

/** A row that is on or off. */
@Composable
internal fun TickRow(
    isTicked: Boolean,
    onTick: (Boolean) -> Unit,
    content: @Composable RowScope.() -> Unit,
) = Row(
    modifier =
        Modifier
            .fillMaxWidth()
            .toggleable(isTicked, role = Role.Checkbox, onValueChange = onTick)
            .heightIn(min = 58.dp)
            .padding(vertical = Spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    verticalAlignment = Alignment.CenterVertically,
) {
    ChoiceRing(isTicked, size = 28.dp)
    content()
}

@Composable
private fun AtHomeRow(
    item: ShoppingItem,
    onRunsLow: () -> Unit,
) {
    val quiet = ZorliftTheme.colors.mut
    val amount = item.grams?.let { itemWeight(it) }
    val name: @Composable (Modifier) -> Unit = {
        Text(
            text =
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(item.food.name) }
                    if (amount != null) withStyle(SpanStyle(color = quiet)) { append(", $amount") }
                },
            style = ZorliftType.sub,
            modifier = it,
        )
    }
    val spoken = stringResource(R.string.shopping_runs_low_spoken, item.food.name)
    val button: @Composable () -> Unit = {
        SmallQuietButton(
            text = stringResource(R.string.shopping_runs_low),
            onClick = onRunsLow,
            modifier = Modifier.semantics { contentDescription = spoken },
        )
    }
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(Modifier.fillMaxWidth().padding(vertical = Spacing.s), Arrangement.spacedBy(Spacing.xs)) {
            name(Modifier)
            button()
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 62.dp).padding(vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            name(Modifier.weight(1f))
            button()
        }
    }
}
