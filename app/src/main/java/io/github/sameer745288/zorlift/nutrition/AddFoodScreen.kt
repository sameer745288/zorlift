package io.github.sameer745288.zorlift.nutrition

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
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
import io.github.sameer745288.zorlift.designsystem.CardButton
import io.github.sameer745288.zorlift.designsystem.PageHeading
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftMenu
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Nutrition

@Composable
fun AddFoodScreen(
    /** Null when the clock has to guess it. */
    meal: Meal?,
    onBack: () -> Unit,
    onFood: (id: String, meal: Meal) -> Unit,
    onRecipe: (id: String, meal: Meal) -> Unit,
    onNewFood: (name: String) -> Unit,
    onNewRecipe: (meal: Meal) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AddFoodViewModel =
        hiltViewModel<AddFoodViewModel, AddFoodViewModel.Factory>(creationCallback = { it.create(meal) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    val field = rememberTextFieldState(state.query)
    val focus = remember { FocusRequester() }
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(viewModel::search) }
    Surface(modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().imePadding()) {
            Column(Modifier.padding(horizontal = Spacing.screenEdge)) {
                BackButton(onBack)
                Title(state.meal, viewModel::choose)
                SearchField(
                    field = field,
                    label = stringResource(R.string.add_food_search),
                    example = stringResource(R.string.add_food_search_example),
                    modifier = Modifier.padding(top = Spacing.l, bottom = Spacing.m).focusRequester(focus),
                )
            }
            val content = state.content
            val typed = state.query.trim()
            if (content is AddFoodContent.Ready && content.findsNothing && typed.isNotEmpty()) {
                NoMatch(
                    typed = typed,
                    onCreate = { onNewFood(typed) },
                    onSearchAgain = {
                        field.clearText()
                        focus.requestFocus()
                    },
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = Spacing.screenEdge),
                ) {
                    content(state, viewModel) {
                        when (it) {
                            is Choice.OfFood -> onFood(it.food.id, state.meal)
                            is Choice.OfRecipe -> onRecipe(it.recipe.id, state.meal)
                        }
                    }
                }
                NewButtons(onFood = { onNewFood("") }, onRecipe = { onNewRecipe(state.meal) })
            }
        }
    }
}

/** Side by side, or below each other when large text needs the width. */
@Composable
private fun NewButtons(
    onFood: () -> Unit,
    onRecipe: () -> Unit,
) {
    val food = stringResource(R.string.new_food_title)
    val recipe = stringResource(R.string.recipe_new)
    val modifier = Modifier.padding(horizontal = Spacing.screenEdge, vertical = Spacing.m)
    if (isTight()) {
        Column(modifier, Arrangement.spacedBy(Spacing.xs)) {
            QuietButton(food, onFood, Modifier.fillMaxWidth())
            QuietButton(recipe, onRecipe, Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier, Arrangement.spacedBy(Spacing.s)) {
            QuietButton(food, onFood, Modifier.weight(1f))
            QuietButton(recipe, onRecipe, Modifier.weight(1f))
        }
    }
}

private fun LazyListScope.content(
    state: AddFoodState,
    viewModel: AddFoodViewModel,
    onChoose: (Choice) -> Unit,
) {
    when (val content = state.content) {
        AddFoodContent.Loading -> {}

        AddFoodContent.Failed -> {
            item(key = "failed") {
                ZorliftCard(color = ZorliftTheme.colors.food, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.add_food_failed), Modifier.padding(bottom = Spacing.l))
                    CardButton(stringResource(R.string.try_again), viewModel::tryAgain)
                }
            }
        }

        is AddFoodContent.Ready -> {
            foodLists(content, state.filter, state.query.isNotBlank(), viewModel::choose, onChoose) {
                content.yesterday?.let {
                    item(key = "yesterday") { Yesterday(it, state, viewModel::copyYesterday) }
                }
            }
        }
    }
}

/** The foods and recipes to choose from, with their filters. */
internal fun LazyListScope.foodLists(
    content: AddFoodContent.Ready,
    filter: AddFoodFilter,
    isSearching: Boolean,
    onFilter: (AddFoodFilter) -> Unit,
    onChoose: (Choice) -> Unit,
    belowFilter: LazyListScope.() -> Unit = {},
) {
    if (content.filters.size > 1) {
        item(key = "filter") { Filter(content.filters, filter, onFilter) }
    }
    belowFilter()
    if (content.usual.isNotEmpty()) {
        choices(R.string.add_food_often, "often", content.usual, onChoose)
    }
    if (content.foods.isNotEmpty()) {
        choices(R.string.add_food_all.takeIf { !isSearching }, "all", content.foods, onChoose)
    }
    if (content.recipes.isNotEmpty()) {
        val title = if (isSearching) R.string.recipes_title else R.string.add_food_all_recipes
        choices(title, "recipes", content.recipes, onChoose)
    }
}

internal val AddFoodContent.Ready.findsNothing get() = foods.isEmpty() && recipes.isEmpty()

internal fun LazyListScope.choices(
    title: Int?,
    key: String,
    choices: List<Choice>,
    onChoose: (Choice) -> Unit,
) {
    if (title != null) {
        item(key = "$key title") {
            Text(
                text = stringResource(title),
                style = ZorliftType.section,
                modifier = Modifier.padding(top = Spacing.xl, bottom = Spacing.s).semantics { heading() },
            )
        }
    }
    itemsIndexed(choices, key = { _, it -> "$key ${it.key}" }) { index, choice ->
        val top = CornerSize(if (index == 0) Radius.cardLarge else 0.dp)
        val bottom = CornerSize(if (index == choices.lastIndex) Radius.cardLarge else 0.dp)
        Column(
            Modifier
                .background(ZorliftTheme.colors.card, RoundedCornerShape(top, top, bottom, bottom))
                .clip(RoundedCornerShape(top, top, bottom, bottom)),
        ) {
            ChoiceRow(choice, onClick = { onChoose(choice) })
            if (index < choices.lastIndex) Box(Modifier.padding(horizontal = Spacing.xl)) { Line() }
        }
    }
}

private val Choice.key: String
    get() =
        when (this) {
            is Choice.OfFood -> "food ${variant.id}"
            is Choice.OfRecipe -> "recipe ${recipe.id}"
        }

@Composable
private fun ChoiceRow(
    choice: Choice,
    onClick: () -> Unit,
) = Row(
    modifier =
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = Spacing.xl, vertical = Spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    verticalAlignment = Alignment.CenterVertically,
) {
    val name: String
    val diet: Diet
    val amount: String
    val nutrition: Nutrition
    when (choice) {
        is Choice.OfFood -> {
            name = choice.food.name
            diet = choice.food.diet
            amount = amountText(choice.grams, choice.variant)
            nutrition = choice.variant.nutrition.of(choice.grams)
        }

        is Choice.OfRecipe -> {
            name = choice.recipe.name
            diet = choice.recipe.diet
            amount = stringResource(if (choice.recipe.isOwn) R.string.add_food_own_recipe else R.string.add_food_recipe)
            nutrition = choice.recipe.serving
        }
    }
    DietMark(diet)
    Column(Modifier.weight(1f)) {
        Text(name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
        Text(
            text = stringResource(R.string.add_food_amount, amount, kcalText(nutrition.kcalTenths)),
            color = ZorliftTheme.colors.mut,
        )
    }
    Icon(painterResource(R.drawable.ic_plus), contentDescription = null, tint = ZorliftTheme.colors.hi)
}

/** Says which meal it is for. The clock only guesses it, so a tap changes it. */
@Composable
private fun Title(
    meal: Meal,
    onChoose: (Meal) -> Unit,
) = Box {
    var isOpen by remember { mutableStateOf(false) }
    Row(
        modifier =
            Modifier
                .clip(RoundedCornerShape(Radius.card))
                .clickable(
                    onClickLabel = stringResource(R.string.add_food_other_meal),
                    role = Role.DropdownList,
                ) { isOpen = true }
                .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageHeading(
            text = stringResource(R.string.add_food_title, stringResource(meal.label).lowercase()),
            modifier = Modifier.weight(1f, fill = false),
        )
        Icon(
            painter = painterResource(R.drawable.ic_forward),
            contentDescription = null,
            tint = ZorliftTheme.colors.mut,
            modifier = Modifier.rotate(90f),
        )
    }
    ZorliftMenu(isOpen, onDismiss = { isOpen = false }) {
        Meal.entries.forEach {
            DropdownMenuItem(
                text = { Text(stringResource(it.label), style = ZorliftType.sub) },
                onClick = {
                    isOpen = false
                    onChoose(it)
                },
            )
        }
    }
}

@Composable
private fun Filter(
    filters: List<AddFoodFilter>,
    chosen: AddFoodFilter,
    onChoose: (AddFoodFilter) -> Unit,
) = Row(
    modifier = Modifier.selectableGroup().horizontalScroll(rememberScrollState()).padding(bottom = Spacing.m),
    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    filters.forEach {
        val label =
            when (it) {
                AddFoodFilter.RECENT -> R.string.add_food_recent
                AddFoodFilter.RECIPES -> R.string.recipes_title
                AddFoodFilter.OWN -> R.string.add_food_own
            }
        ZorliftChip(stringResource(label), selected = it == chosen, onClick = { onChoose(it) })
    }
}

@Composable
private fun Yesterday(
    yesterday: YesterdaysMeal,
    state: AddFoodState,
    onCopy: () -> Unit,
) = ZorliftCard(color = ZorliftTheme.colors.food, modifier = Modifier.fillMaxWidth()) {
    val words: @Composable (Modifier) -> Unit = {
        Column(it) {
            Text(
                text = stringResource(R.string.add_food_yesterday, stringResource(state.meal.label).lowercase()),
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(
                    R.string.add_food_amount,
                    yesterday.entries
                        .map { entry -> entry.name }
                        .distinct()
                        .joinToString(),
                    kcalText(yesterday.total.nutrition.kcalTenths),
                ),
            )
        }
    }
    if (isTight()) {
        words(Modifier.padding(bottom = Spacing.m))
        CardButton(stringResource(R.string.add_food_copy), onCopy)
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            words(Modifier.weight(1f))
            CardButton(stringResource(R.string.add_food_copy), onCopy)
        }
    }
    if (state.copyFailed) {
        Text(
            text = stringResource(R.string.past_not_saved),
            modifier = Modifier.padding(top = Spacing.m).semantics { liveRegion = LiveRegionMode.Assertive },
        )
    }
}

@Composable
internal fun NoMatch(
    typed: String,
    onCreate: () -> Unit,
    onSearchAgain: () -> Unit,
) = Column(
    modifier = Modifier.fillMaxSize().padding(horizontal = Spacing.screenEdge),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(120.dp).background(ZorliftTheme.colors.food, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_search), contentDescription = null, modifier = Modifier.size(62.dp))
        }
        Text(
            text = stringResource(R.string.add_food_no_match, typed),
            style = ZorliftType.heading,
            textAlign = TextAlign.Center,
            modifier =
                Modifier.padding(top = 26.dp).semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                },
        )
        Text(
            text = stringResource(R.string.add_food_no_match_text),
            style = ZorliftType.sub,
            color = ZorliftTheme.colors.mut,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = Spacing.s),
        )
    }
    StrongButton(stringResource(R.string.add_food_create, typed), onCreate, Modifier.fillMaxWidth())
    PlainButton(stringResource(R.string.add_food_search_again), onSearchAgain, Modifier.fillMaxWidth())
}
