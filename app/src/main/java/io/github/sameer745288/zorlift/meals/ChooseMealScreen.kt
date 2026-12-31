package io.github.sameer745288.zorlift.meals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.budget.toRupees
import io.github.sameer745288.zorlift.budget.wholeRupees
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.domain.food.Dish
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.diet
import io.github.sameer745288.zorlift.domain.food.nutrition
import io.github.sameer745288.zorlift.exercise.ChoiceRing
import io.github.sameer745288.zorlift.nutrition.DietMark
import io.github.sameer745288.zorlift.nutrition.Line
import io.github.sameer745288.zorlift.nutrition.PageText
import io.github.sameer745288.zorlift.nutrition.PageTitle
import io.github.sameer745288.zorlift.nutrition.RowCard
import io.github.sameer745288.zorlift.nutrition.SaveFailed
import io.github.sameer745288.zorlift.nutrition.label
import io.github.sameer745288.zorlift.recipe.DishPicture
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.wholeNumber
import kotlin.math.abs

/** What to eat for one meal of the plan. A tap is enough. */
@Composable
fun ChooseMealScreen(
    place: PlanPlace,
    onBack: () -> Unit,
    onAllRecipes: () -> Unit,
    onNewMeal: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChooseMealViewModel =
        hiltViewModel<ChooseMealViewModel, ChooseMealViewModel.Factory>(creationCallback = { it.create(place) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saveFailed by viewModel.saveFailed.collectAsStateWithLifecycle()
    val isDone by viewModel.isDone.collectAsStateWithLifecycle()
    // Nobody plans a day that is over.
    val isOver = state?.let { place.date < it.today } == true
    LaunchedEffect(isDone, isOver) { if (isDone || isOver) onDone() }
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        EditorPage(
            onBack = onBack,
            action = {},
            button = { if (saveFailed) SaveFailed() },
        ) {
            PageTitle(place.text(current.today))
            leftText(current)?.let { PageText(it) }
            Choices(R.string.choose_meal_own, current.own, viewModel::choose)
            Choices(R.string.choose_meal_zorlift, current.fromApp, viewModel::choose)
            MoreChoices(onAllRecipes, onNewMeal)
            if (current.planned != null) {
                PlainButton(leaveEmptyText(place.meal), viewModel::leaveEmpty, Modifier.fillMaxWidth())
            }
        }
    }
}

/** For example "1,108 kcal and ₹56 left for the day". Null when nothing is known. */
@Composable
private fun leftText(state: ChooseMealState): String? {
    val kcal = state.kcalLeft?.let { (it < 0) to stringResource(R.string.kcal, wholeNumber(abs(it))) }
    val rupees = state.paiseLeft?.toRupees()?.let { (it < 0) to wholeRupees(abs(it)) }
    val (over, left) = listOfNotNull(kcal, rupees).partition { (isOver, _) -> isOver }
    val overText = joined(over.map { it.second })
    val leftText = joined(left.map { it.second })
    return when {
        overText == null -> leftText?.let { stringResource(R.string.choose_meal_left, it) }
        leftText == null -> stringResource(R.string.choose_meal_over, overText)
        else -> stringResource(R.string.choose_meal_over_and_left, overText, leftText)
    }
}

@Composable
private fun joined(parts: List<String>): String? =
    if (parts.size == 2) stringResource(R.string.choose_meal_both, parts[0], parts[1]) else parts.firstOrNull()

/** Side by side, or below each other when large text needs the width. */
@Composable
private fun MoreChoices(
    onAllRecipes: () -> Unit,
    onNewMeal: () -> Unit,
) {
    val recipes = stringResource(R.string.add_food_all_recipes)
    val meal = stringResource(R.string.meal_new)
    val modifier = Modifier.padding(top = Spacing.m)
    if (isTight()) {
        Column(modifier, Arrangement.spacedBy(Spacing.s)) {
            QuietButton(recipes, onAllRecipes, Modifier.fillMaxWidth())
            QuietButton(meal, onNewMeal, Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier, Arrangement.spacedBy(Spacing.s)) {
            QuietButton(recipes, onAllRecipes, Modifier.weight(1f))
            QuietButton(meal, onNewMeal, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Choices(
    title: Int,
    choices: List<MealChoice>,
    onChoose: (Dish) -> Unit,
) {
    if (choices.isEmpty()) return
    Text(
        text = stringResource(title),
        style = ZorliftType.section,
        modifier = Modifier.padding(top = Spacing.xl, bottom = Spacing.s).semantics { heading() },
    )
    RowCard(Modifier.selectableGroup()) {
        choices.forEachIndexed { index, choice ->
            if (index > 0) Line()
            ChoiceRow(choice, onClick = { onChoose(choice.meal) })
        }
    }
}

@Composable
private fun ChoiceRow(
    choice: MealChoice,
    onClick: () -> Unit,
) = Row(
    modifier =
        Modifier
            .fillMaxWidth()
            .selectable(choice.isPlanned, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 82.dp)
            .padding(vertical = Spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    verticalAlignment = Alignment.CenterVertically,
) {
    val meal = choice.meal
    DishPicture(meal, PictureSize)
    Column(Modifier.weight(1f)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = meal.name,
                style = ZorliftType.sub,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f, fill = false),
            )
            DietMark(meal.diet)
        }
        Text(mealNumbers(meal.nutrition, choice.paise), color = ZorliftTheme.colors.mut)
        choice.rupeesOver?.let { Text(stringResource(R.string.choose_meal_over_budget, wholeRupees(it))) }
        choice.note?.let { Text(stringResource(it.text)) }
    }
    ChoiceRing(choice.isPlanned, size = 28.dp)
}

private val MealNote.text: Int
    get() =
        when (this) {
            MealNote.SOYA_TWICE -> R.string.choose_meal_soya
            MealNote.SOAKED_LAST_NIGHT -> R.string.choose_meal_soaked
            MealNote.SOAKS_THE_NIGHT_BEFORE -> R.string.choose_meal_soak
        }

/** For example "Leave dinner empty". */
@Composable
internal fun leaveEmptyText(meal: Meal): String =
    stringResource(R.string.meal_leave_empty, stringResource(meal.label).lowercase())
