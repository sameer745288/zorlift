package io.github.sameer745288.zorlift.budget

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.SmallCardButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.UndoBar
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.domain.food.DayAnswer
import io.github.sameer745288.zorlift.domain.food.DayOfMeals
import io.github.sameer745288.zorlift.domain.food.DayWishes
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Saving
import io.github.sameer745288.zorlift.domain.food.SetMeal
import io.github.sameer745288.zorlift.domain.food.Way
import io.github.sameer745288.zorlift.domain.food.nutrition
import io.github.sameer745288.zorlift.meals.kcalNumber
import io.github.sameer745288.zorlift.nutrition.ChangeFailed
import io.github.sameer745288.zorlift.nutrition.Line
import io.github.sameer745288.zorlift.nutrition.PageText
import io.github.sameer745288.zorlift.nutrition.PageTitle
import io.github.sameer745288.zorlift.nutrition.RowCard
import io.github.sameer745288.zorlift.nutrition.grams
import io.github.sameer745288.zorlift.nutrition.gramsText
import io.github.sameer745288.zorlift.nutrition.label
import io.github.sameer745288.zorlift.nutrition.proteinText
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.wholeNumber
import kotlin.math.abs

/** What a day could look like for the money, or why there is no such day. */
@Composable
fun DayScreen(
    onBack: () -> Unit,
    onPrices: () -> Unit,
    onTargets: () -> Unit,
    onNewMeal: () -> Unit,
    /** The meals are on the plan. */
    onWeek: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isUsed by viewModel.isUsed.collectAsStateWithLifecycle()
    LaunchedEffect(isUsed) { if (isUsed) onWeek() }
    val back = { if (!viewModel.goBack()) onBack() }
    BackHandler(onBack = back)
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        val answer = current.answer
        val day = current.day
        EditorPage(
            onBack = back,
            action = {},
            button = {
                if (current.changeFailed) ChangeFailed()
                current.undoable?.let {
                    UndoBar(
                        text = changeText(it),
                        undo = stringResource(R.string.undo),
                        onUndo = viewModel::undo,
                        onGone = viewModel::forgetUndo,
                    )
                }
                val button = Modifier.fillMaxWidth()
                when {
                    day != null -> {
                        StrongButton(stringResource(R.string.day_use), viewModel::useForThisWeek, button, large = true)
                    }

                    answer == null -> {
                        StrongButton(stringResource(R.string.nutrition_set_targets), onTargets, button, large = true)
                    }

                    answer is DayAnswer.TooLittleProtein && !answer.wouldMoneyHelp -> {
                        StrongButton(stringResource(R.string.day_show), viewModel::showAnyway, button, large = true)
                    }

                    else -> {
                        StrongButton(stringResource(R.string.day_edit_prices), onBack, button, large = true)
                    }
                }
            },
        ) {
            val choose: (Way) -> Unit = { if (it == Way.OwnMeal) onNewMeal() else viewModel.choose(it) }
            when {
                day != null -> FullDay(current, day, viewModel::swap, onPrices)
                answer is DayAnswer.TooLittleProtein -> TooLittleProtein(current, answer, choose)
                answer is DayAnswer.NothingFits -> NothingFits(current, answer, choose)
                answer == null -> NoTargets()
                else -> NoDay(current.diet, onNewMeal)
            }
        }
    }
}

@Composable
private fun FullDay(
    state: DayState,
    day: DayOfMeals,
    onSwap: () -> Unit,
    onPrices: () -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
    val rupees = (day.paise ?: 0).toRupees()
    Column {
        PageTitle(stringResource(R.string.day_title, wholeRupees(rupees)))
        state.wishes.rupees?.let {
            val left = it - rupees
            val text = if (left > 0) stringResource(R.string.day_under_limit, wholeRupees(left)) else null
            PageText(text ?: stringResource(R.string.day_at_limit))
        }
    }
    Totals(day, state.wishes)
    RowCard {
        day.meals.entries.forEachIndexed { index, (meal, dish) ->
            if (index > 0) Line()
            MealRow(meal, dish, state.costs[meal])
        }
    }
    state.saving?.let { SavingCard(it, onSwap) }
    if (state.mealsLeftOut > 0) {
        WayCard(
            title =
                pluralStringResource(R.plurals.day_meals_left_out, state.mealsLeftOut, state.mealsLeftOut),
            text = withoutPriceText(state.foodsWithoutPrice),
            onClick = onPrices,
        )
    }
    Text(
        text = stringResource(R.string.day_worked_out),
        color = ZorliftTheme.colors.mut,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

/** Next to each other, or below each other when large text needs the width. */
@Composable
private fun Totals(
    day: DayOfMeals,
    wishes: DayWishes,
) {
    val protein: @Composable () -> Unit = {
        Total(
            number = gramsText(day.proteinMilligrams),
            text =
                wishes.proteinGrams?.let { stringResource(R.string.meals_of_protein, wholeNumber(it)) }
                    ?: stringResource(R.string.protein).lowercase(),
        )
    }
    val kcal: @Composable () -> Unit = {
        Total(
            number = kcalNumber(day.nutrition.kcalTenths),
            text =
                wishes.kcal?.let { stringResource(R.string.meals_of_kcal, wholeNumber(it)) }
                    ?: stringResource(R.string.unit_kcal),
        )
    }
    ZorliftCard(
        color = ZorliftTheme.colors.acc,
        contentColor = ZorliftTheme.colors.on,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (isTight()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                protein()
                kcal()
            }
        } else {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                protein()
                kcal()
            }
        }
    }
}

@Composable
private fun Total(
    number: String,
    text: String,
) = Column(Modifier.semantics(mergeDescendants = true) {}) {
    Text(number, style = ZorliftType.total)
    Text(text)
}

@Composable
private fun MealRow(
    meal: Meal,
    dish: SetMeal,
    paise: Int?,
) {
    val modifier =
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(vertical = 10.dp)
            .semantics(mergeDescendants = true) {}
    val quiet = ZorliftTheme.colors.mut
    val name: @Composable (Modifier) -> Unit = {
        Column(it) {
            Text(stringResource(meal.label), style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
            Text(dish.name, color = quiet)
        }
    }
    val cost = paise?.let { rupeesText(it) }.orEmpty()
    val protein = proteinText(dish.nutrition.proteinMilligrams)
    if (isTight()) {
        Column(modifier) {
            name(Modifier)
            Text(stringResource(R.string.add_food_amount, cost, protein))
        }
    } else {
        Row(modifier, Arrangement.spacedBy(Spacing.s), Alignment.CenterVertically) {
            name(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(cost, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
                Text(protein, color = quiet, textAlign = TextAlign.End)
            }
        }
    }
}

@Composable
private fun SavingCard(
    saving: Saving,
    onSwap: () -> Unit,
) = ZorliftCard(color = ZorliftTheme.colors.water, modifier = Modifier.fillMaxWidth()) {
    val meal = stringResource(saving.meal.label).lowercase()
    val title = if (saving.meal == Meal.SNACK) R.string.day_save_on else R.string.day_save_at
    Text(stringResource(title, wholeRupees(saving.paise.toRupees()), meal), style = ZorliftType.section)
    val lost = grams(abs(saving.proteinMilligrams))
    val protein =
        when {
            lost == 0 -> stringResource(R.string.day_same_protein)
            saving.proteinMilligrams > 0 -> stringResource(R.string.day_less_protein, wholeNumber(lost))
            else -> stringResource(R.string.day_more_protein, wholeNumber(lost))
        }
    Text(
        text = stringResource(R.string.day_have_instead, saving.dish.name, protein),
        modifier = Modifier.padding(top = 4.dp, bottom = Spacing.m),
    )
    SmallCardButton(stringResource(R.string.day_swap, meal), onSwap)
}

/** For example "Rajma and lemon juice have no price yet". */
@Composable
internal fun withoutPriceText(foods: List<Food>): String {
    val first = foods.firstOrNull()?.name.orEmpty()
    return when (foods.size) {
        1 -> stringResource(R.string.price_missing_one, first)
        2 -> stringResource(R.string.price_missing_two, first, foods.last().name.lowercase())
        else -> pluralStringResource(R.plurals.price_missing_many, foods.size, foods.size)
    }
}

@Composable
private fun ColumnScope.TooLittleProtein(
    state: DayState,
    answer: DayAnswer.TooLittleProtein,
    onChoose: (Way) -> Unit,
) {
    val wanted = state.wishes.proteinGrams ?: return
    val found = grams(answer.day.proteinMilligrams)
    if (answer.wouldMoneyHelp) {
        val limit = wholeRupees(state.wishes.rupees ?: 0)
        PageTitle(stringResource(R.string.day_wont_reach, limit, wholeNumber(wanted)))
        PageText(stringResource(R.string.day_best_gets, wholeNumber(found)))
    } else {
        PageTitle(stringResource(R.string.day_money_wont_reach, wholeNumber(wanted)))
        val cost = rupeesText(answer.day.paise ?: 0)
        val best =
            when (state.diet) {
                DietFilter.VEGETARIAN -> R.string.day_best_vegetarian
                DietFilter.WITH_EGGS -> R.string.day_best_with_eggs
                DietFilter.EVERYTHING -> R.string.day_best
            }
        PageText(stringResource(best, wholeNumber(found), cost))
    }
    Gauge(
        part = found.toFloat() / wanted,
        number = stringResource(R.string.grams, wholeNumber(found)),
        short = stringResource(R.string.day_grams_short, wholeNumber(wanted - found)),
    )
    Ways(R.string.day_ways, answer.ways, onChoose) { wayText(it, state.diet, isShortOfProtein = true) }
    Note(R.string.day_never_misses)
}

@Composable
private fun ColumnScope.NothingFits(
    state: DayState,
    answer: DayAnswer.NothingFits,
    onChoose: (Way) -> Unit,
) {
    val limit = state.wishes.rupees ?: return
    val cheapest = (answer.cheapest.paise ?: 0).toRupees()
    PageTitle(stringResource(R.string.day_none_for, wholeRupees(limit)))
    val text =
        when (state.diet) {
            DietFilter.VEGETARIAN -> R.string.day_cheapest_vegetarian
            DietFilter.WITH_EGGS -> R.string.day_cheapest_with_eggs
            DietFilter.EVERYTHING -> R.string.day_cheapest
        }
    PageText(stringResource(text, wholeRupees(cheapest)))
    Gauge(
        part = limit.toFloat() / cheapest,
        number = wholeRupees(limit),
        short = stringResource(R.string.day_short, wholeRupees((cheapest - limit).coerceAtLeast(1))),
    )
    Ways(R.string.day_what_you_can_do, answer.ways, onChoose) { wayText(it, state.diet, isShortOfProtein = false) }
    Note(R.string.day_never_leaves_out)
}

@Composable
private fun ColumnScope.NoTargets() {
    PageTitle(stringResource(R.string.day_no_targets))
    PageText(stringResource(R.string.day_no_targets_text))
}

/** Without prices, or without a meal for every time of the day. */
@Composable
private fun ColumnScope.NoDay(
    diet: DietFilter,
    onNewMeal: () -> Unit,
) {
    PageTitle(stringResource(R.string.day_none))
    PageText(stringResource(R.string.day_none_text))
    Ways(R.string.day_what_you_can_do, listOf(Way.OwnMeal), { onNewMeal() }) {
        wayText(it, diet, isShortOfProtein = false)
    }
}

@Composable
private fun Note(text: Int) =
    Text(
        text = stringResource(text),
        color = ZorliftTheme.colors.mut,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = Spacing.m),
    )

/** A title and a text for each way. */
@Composable
private fun wayText(
    way: Way,
    /** What the user eats now. */
    diet: DietFilter,
    isShortOfProtein: Boolean,
): Pair<String, String> =
    when (way) {
        is Way.Spend -> {
            val protein = wholeNumber(grams(way.day.proteinMilligrams))
            val month = wholeRupees(way.rupeesADay * FoodBudget.DAYS_A_MONTH)
            stringResource(R.string.day_spend, wholeRupees(way.rupeesADay)) to
                when {
                    !isShortOfProtein -> stringResource(R.string.day_spend_a_month, month, protein)
                    diet == DietFilter.VEGETARIAN -> stringResource(R.string.day_reaches_vegetarian, protein)
                    else -> stringResource(R.string.day_reaches, protein)
                }
        }

        is Way.EatMoreKinds -> {
            val protein = wholeNumber(grams(way.day.proteinMilligrams))
            val cost = rupeesText(way.day.paise ?: 0)
            val title = if (way.diet == DietFilter.WITH_EGGS) R.string.day_add_eggs else R.string.day_add_chicken
            val text = if (isShortOfProtein) R.string.day_reaches_for else R.string.day_with_for
            stringResource(title) to stringResource(text, protein, cost)
        }

        is Way.AimLower -> {
            stringResource(R.string.day_aim_lower, wholeNumber(way.proteinGrams)) to
                stringResource(R.string.day_aim_lower_text)
        }

        Way.OwnMeal -> {
            if (isShortOfProtein) {
                stringResource(R.string.day_own_meal) to stringResource(R.string.day_own_meal_text)
            } else {
                stringResource(R.string.day_cheaper_meal) to stringResource(R.string.day_cheaper_meal_text)
            }
        }
    }

@Composable
private fun changeText(change: DayChange): String =
    when (change) {
        is DayChange.Swapped -> {
            stringResource(R.string.day_swapped, stringResource(change.meal.label))
        }

        is DayChange.OtherBudget -> {
            if (change.now.diet == change.before.diet) {
                stringResource(R.string.day_budget_now, wholeRupees(change.now.rupeesADay ?: 0))
            } else {
                stringResource(
                    if (change.now.diet == DietFilter.WITH_EGGS) R.string.day_now_eggs else R.string.day_now_chicken,
                )
            }
        }

        is DayChange.OtherTargets -> {
            stringResource(R.string.day_aim_now, wholeNumber(change.now.proteinGrams ?: 0))
        }
    }
