package io.github.sameer745288.zorlift.recipe

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.DarkStatusBarIcons
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.budget.toRupees
import io.github.sameer745288.zorlift.budget.wholeRupees
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.RoundStep
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.asButton
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.designsystem.spokenOnChange
import io.github.sameer745288.zorlift.designsystem.spokenOnChangeOf
import io.github.sameer745288.zorlift.domain.food.CostTotal
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.meals.PlanPlace
import io.github.sameer745288.zorlift.nutrition.ChangeFailed
import io.github.sameer745288.zorlift.nutrition.DietMark
import io.github.sameer745288.zorlift.nutrition.Line
import io.github.sameer745288.zorlift.nutrition.Notice
import io.github.sameer745288.zorlift.nutrition.PageTitle
import io.github.sameer745288.zorlift.nutrition.RowCard
import io.github.sameer745288.zorlift.nutrition.description
import io.github.sameer745288.zorlift.nutrition.label
import io.github.sameer745288.zorlift.planner.dayName
import java.time.format.TextStyle

@Composable
fun RecipeScreen(
    id: String,
    /** Null when the user did not come from a meal. */
    meal: Meal?,
    /** Null when it is not opened to plan it. */
    planFor: PlanPlace?,
    onBack: () -> Unit,
    onCook: (people: Int) -> Unit,
    /** Changes an own recipe, or makes an own version of one of the app. */
    onEdit: () -> Unit,
    /** A serving was added to the meal, or planned. */
    onAdded: () -> Unit,
    onShop: (servings: Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecipeViewModel =
        hiltViewModel<RecipeViewModel, RecipeViewModel.Factory>(creationCallback = { it.create(id, meal, planFor) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isGone = state?.let { it.recipe == null } == true
    LaunchedEffect(isGone) { if (isGone) onBack() }
    val isDone by viewModel.isDone.collectAsStateWithLifecycle()
    LaunchedEffect(isDone) { if (isDone) onAdded() }
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        val recipe = current.recipe ?: return@Surface
        val scroll = rememberScrollState()
        Box {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).verticalScroll(scroll)) {
                    Hero(recipe, onBack) {
                        if (recipe.isOwn) EditButton(onEdit) else HeartButton(recipe.isSaved, viewModel::changeSaved)
                    }
                    Column(
                        Modifier
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            .padding(horizontal = Spacing.screenEdge)
                            .padding(top = Spacing.screenEdge, bottom = Spacing.xxl),
                    ) {
                        About(recipe, current.paise)
                        Ingredients(recipe, current, viewModel::cookFor)
                        // What is planned gets on the list by itself.
                        if (planFor == null) {
                            QuietButton(
                                text = stringResource(R.string.recipe_shop),
                                onClick = { onShop(current.people) },
                                modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs, bottom = Spacing.s),
                            )
                        }
                        Steps(recipe)
                        if (!recipe.isOwn) ChangeButton(onEdit)
                    }
                }
                Column(
                    modifier =
                        Modifier
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                            ).padding(horizontal = Spacing.screenEdge, vertical = Spacing.m),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    if (current.changeFailed) ChangeFailed()
                    if (planFor == null) {
                        Buttons(current, onAdd = viewModel::addServing, onCook = { onCook(current.people) })
                    } else {
                        StrongButton(
                            text = planText(planFor, viewModel.isPlannedForToday),
                            onClick = viewModel::planServing,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            StatusBarGround(recipe, scroll)
        }
    }
}

/** For example "Plan for Thursday’s dinner". */
@Composable
private fun planText(
    place: PlanPlace,
    isToday: Boolean,
): String {
    val meal = stringResource(place.meal.label).lowercase()
    return if (isToday) {
        stringResource(R.string.recipe_plan_today, meal)
    } else {
        stringResource(R.string.recipe_plan, place.date.dayName(TextStyle.FULL), meal)
    }
}

/** Side by side, or below each other when large text needs the width. */
@Composable
private fun Buttons(
    state: RecipeState,
    onAdd: () -> Unit,
    onCook: () -> Unit,
) {
    val add = stringResource(R.string.add_food_title, stringResource(state.meal.label).lowercase())
    val cook = stringResource(if (state.isCooking) R.string.cook_go_on else R.string.cook_start)
    val hasSteps = state.recipe?.steps?.isNotEmpty() == true
    if (!hasSteps) {
        StrongButton(add, onAdd, Modifier.fillMaxWidth())
    } else if (isTight()) {
        QuietButton(add, onAdd, Modifier.fillMaxWidth())
        StrongButton(cook, onCook, Modifier.fillMaxWidth())
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            QuietButton(add, onAdd, Modifier.weight(1f))
            StrongButton(cook, onCook, Modifier.weight(1f))
        }
    }
}

private val HeroHeight = 234.dp

/** The dish behind the clock of the phone, with the buttons on top. */
@Composable
private fun Hero(
    recipe: Recipe,
    onBack: () -> Unit,
    action: @Composable () -> Unit,
) = Box(
    Modifier
        .fillMaxWidth()
        .background(recipe.ground, RoundedCornerShape(bottomStart = 48.dp, bottomEnd = 48.dp))
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
        .height(HeroHeight),
) {
    DishPicture(recipe, 212.dp, Modifier.align(Alignment.Center))
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val back = stringResource(R.string.back)
        Surface(
            onClick = onBack,
            shape = CircleShape,
            color = ZorliftTheme.colors.card,
            modifier = Modifier.size(48.dp).semantics { contentDescription = back }.asButton(),
        ) { ButtonIcon(R.drawable.ic_back) }
        action()
    }
}

@Composable
private fun EditButton(onClick: () -> Unit) =
    Surface(onClick = onClick, Modifier.asButton(), shape = CircleShape, color = ZorliftTheme.colors.card) {
        Box(
            modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = Spacing.xl),
            contentAlignment = Alignment.Center,
        ) { Text(stringResource(R.string.demo_edit), style = ZorliftType.section) }
    }

@Composable
private fun ChangeButton(onClick: () -> Unit) {
    QuietButton(
        text = stringResource(R.string.recipe_change),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.xxl, bottom = Spacing.xs),
    )
    Text(
        text = stringResource(R.string.recipe_change_hint),
        color = ZorliftTheme.colors.mut,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

@Composable
private fun HeartButton(
    isSaved: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val label = stringResource(R.string.recipe_save)
    Surface(
        checked = isSaved,
        onCheckedChange = onChange,
        shape = CircleShape,
        color = ZorliftTheme.colors.card,
        contentColor = if (isSaved) ZorliftTheme.colors.hi else ZorliftTheme.colors.ink,
        modifier =
            Modifier.size(48.dp).semantics {
                contentDescription = label
                role = Role.Checkbox
            },
    ) { ButtonIcon(if (isSaved) R.drawable.ic_heart_filled else R.drawable.ic_heart) }
}

@Composable
internal fun ButtonIcon(drawing: Int) =
    Box(contentAlignment = Alignment.Center) { Icon(painterResource(drawing), contentDescription = null) }

/** Keeps the text from running through the clock of the phone once the dish has scrolled away. */
@Composable
private fun StatusBarGround(
    recipe: Recipe,
    scroll: ScrollState,
) {
    val isDishGone = scroll.value > with(LocalDensity.current) { HeroHeight.roundToPx() }
    if (isDishGone) {
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.safeDrawing)
                .background(ZorliftTheme.colors.bg),
        )
    } else if (recipe.ground == ZorliftTheme.colors.acc) {
        // Lime is as light in the dark.
        DarkStatusBarIcons()
    }
}

@Composable
private fun ColumnScope.About(
    recipe: Recipe,
    paise: Int?,
) {
    PageTitle(recipe.name)
    Row(
        modifier = Modifier.padding(top = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DietMark(recipe.diet, isSpoken = false)
        val words =
            listOfNotNull(
                stringResource(recipe.diet.description),
                stringResource(R.string.recipe_minutes, recipe.minutes),
                stringResource(R.string.recipe_soaks).takeIf { recipe.soaksOvernight },
            )
        Text(words.joinToString(), color = ZorliftTheme.colors.mut)
    }
    OneServing(recipe, paise, Modifier.padding(top = Spacing.xxl))
    if (recipe.soaksOvernight) {
        val soaked = recipe.ingredients.filter { it.soaksOvernight }.joinToString { it.food.name }
        Notice(
            title = stringResource(R.string.recipe_soak_title),
            text = stringResource(R.string.recipe_soak_text, soaked),
            modifier = Modifier.padding(top = Spacing.screenEdge),
        )
    }
}

@Composable
private fun Ingredients(
    recipe: Recipe,
    state: RecipeState,
    onPeople: (Int) -> Unit,
) {
    val people = state.people
    val toBuy = toBuyText(state.toBuy)
    val title: @Composable (Modifier) -> Unit = {
        Column(it) {
            Text(
                text = stringResource(R.string.recipe_ingredients),
                style = ZorliftType.card,
                modifier = Modifier.semantics { heading() },
            )
            toBuy?.let { text -> Text(text, color = ZorliftTheme.colors.mut) }
        }
    }
    if (isTight()) {
        Column(Modifier.padding(top = Spacing.xxl), Arrangement.spacedBy(Spacing.xs)) {
            title(Modifier)
            People(people, onPeople)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.xxl),
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            title(Modifier.weight(1f))
            People(people, onPeople)
        }
    }
    RowCard(Modifier.padding(top = Spacing.m)) {
        recipe.ingredients.forEachIndexed { index, ingredient ->
            if (index > 0) Line()
            val amount = ingredientText(recipe.gramsFor(ingredient, people), ingredient.variant)
            val isAtHome = ingredient.food.id in state.atHome
            NameAndAmount(
                name = ingredient.food.name,
                amount = if (isAtHome) stringResource(R.string.recipe_at_home, amount) else amount,
                modifier = Modifier.semantics(mergeDescendants = true) {},
            )
        }
    }
    recipe.toTaste?.let {
        Text(
            text = stringResource(R.string.recipe_to_taste, it),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = Spacing.m),
        )
    }
}

/** For example "About ₹22 to buy". Null when nobody knows. */
@Composable
private fun toBuyText(cost: CostTotal?): String? {
    if (cost == null || cost.isUnknown) return null
    if (cost.paise == 0) return stringResource(R.string.shopping_all_at_home)
    val rupees = stringResource(R.string.recipe_to_buy, wholeRupees(cost.paise.toRupees()))
    if (cost.withoutPrice == 0) return rupees
    return "$rupees, ${stringResource(R.string.shopping_without_price, cost.withoutPrice)}"
}

@Composable
private fun People(
    people: Int,
    onChange: (Int) -> Unit,
) = Row(verticalAlignment = Alignment.CenterVertically) {
    val fill = ZorliftTheme.colors.surf
    RoundStep(
        sign = "−",
        label = stringResource(R.string.recipe_fewer_servings),
        onClick = { onChange(people - 1) },
        fill = fill,
        enabled = people > Recipe.Servings.first,
    )
    Column(
        modifier = Modifier.widthIn(min = 92.dp).semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(people.toString(), style = ZorliftType.heading, modifier = Modifier.spokenOnChangeOf(people))
        Text(pluralStringResource(R.plurals.recipe_servings, people))
    }
    RoundStep(
        sign = "+",
        label = stringResource(R.string.recipe_more_servings),
        onClick = { onChange(people + 1) },
        fill = fill,
        enabled = people < Recipe.Servings.last,
    )
}

/** Next to each other, or below each other when large text needs the width. */
@Composable
internal fun NameAndAmount(
    name: String,
    amount: String,
    modifier: Modifier = Modifier,
) {
    val row = modifier.fillMaxWidth().heightIn(min = 52.dp)
    if (isTight()) {
        Column(row.padding(vertical = Spacing.xs)) {
            Text(name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
            Text(amount, color = ZorliftTheme.colors.mut)
        }
    } else {
        Row(
            modifier = row,
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(amount, color = ZorliftTheme.colors.mut, textAlign = TextAlign.End)
        }
    }
}

@Composable
private fun Steps(recipe: Recipe) {
    if (recipe.steps.isEmpty()) return
    Text(
        text = stringResource(R.string.recipe_how_to),
        style = ZorliftType.card,
        modifier = Modifier.padding(top = Spacing.m).semantics { heading() },
    )
    Column(Modifier.padding(top = Spacing.m), Arrangement.spacedBy(Spacing.l)) {
        recipe.steps.forEachIndexed { index, step ->
            Row(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(Spacing.l),
            ) {
                StepNumber(index + 1)
                val minutes = step.minutes?.let { stringResource(R.string.recipe_minutes, it) }
                val quiet = ZorliftTheme.colors.mut
                Text(
                    text =
                        buildAnnotatedString {
                            append(step.text)
                            if (minutes != null) withStyle(SpanStyle(color = quiet)) { append(" $minutes") }
                        },
                    modifier = Modifier.weight(1f).padding(top = 5.dp),
                )
            }
        }
    }
}

@Composable
internal fun StepNumber(number: Int) =
    Box(
        modifier =
            Modifier
                .heightIn(
                    min = 32.dp,
                ).widthIn(min = 32.dp)
                .background(ZorliftTheme.colors.surf, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text(number.toString(), fontWeight = FontWeight.SemiBold) }
