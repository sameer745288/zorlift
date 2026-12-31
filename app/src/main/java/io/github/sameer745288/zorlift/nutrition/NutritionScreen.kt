package io.github.sameer745288.zorlift.nutrition

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.CardButton
import io.github.sameer745288.zorlift.designsystem.ProgressRing
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.SmallMainButton
import io.github.sameer745288.zorlift.designsystem.SmallStrongButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.UndoBar
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.FoodTotal
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.wholeNumber
import kotlin.math.abs

@Composable
fun NutritionScreen(
    onAddFood: () -> Unit,
    onMeal: (Meal) -> Unit,
    onTargets: () -> Unit,
    onRecipes: () -> Unit,
    onWeek: () -> Unit,
    /** The best day for the budget. */
    onBudgetDay: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NutritionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        Box(Modifier.safeDrawingPadding()) {
            Column(
                modifier =
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Spacing.screenEdge, vertical = Spacing.xxl)
                        // Room to scroll the last meal out from under the bar.
                        .padding(bottom = if (current.undoable == null) 0.dp else 72.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                Heading(hasTargets = current.targets != null, onAddFood)
                val kcal = current.targets?.kcal
                if (kcal == null) {
                    Eaten(current.total, current.targets, onTargets.takeIf { current.targets != null })
                } else {
                    Left(kcal, current.total, current.targets, onTargets)
                }
                Missing(current.total)
                if (current.changeFailed) ChangeFailed()
                if (current.offersTargets) OfferTargets(onTargets)
                if (current.planned.isNotEmpty()) PlannedForToday(current.planned, viewModel::eat)
                current.idea?.let { DinnerIdeaCard(it, onBudgetDay) }
                if (current.meals.isEmpty()) NothingYet() else Meals(current.meals, onMeal)
                MorePages(onRecipes, onWeek)
            }
            current.undoable?.let {
                UndoBar(
                    text = undoText(it),
                    undo = stringResource(R.string.undo),
                    onUndo = viewModel::undo,
                    onGone = viewModel::forgetUndo,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = Spacing.m),
                )
            }
        }
    }
}

@Composable
private fun MorePages(
    onRecipes: () -> Unit,
    onWeek: () -> Unit,
) {
    val recipes = stringResource(R.string.recipes_title)
    val week = stringResource(R.string.nutrition_your_week)
    if (LocalDensity.current.fontScale > 1.3f) {
        QuietButton(recipes, onRecipes, Modifier.fillMaxWidth())
        QuietButton(week, onWeek, Modifier.fillMaxWidth())
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            QuietButton(recipes, onRecipes, Modifier.weight(1f))
            QuietButton(week, onWeek, Modifier.weight(1f))
        }
    }
}

@Composable
internal fun undoText(change: FoodChange): String =
    when (change) {
        is FoodChange.Added -> {
            val meal = stringResource(change.meal.label).lowercase()
            change.name?.let { stringResource(R.string.nutrition_added, it, meal) }
                ?: stringResource(R.string.nutrition_copied, meal)
        }

        is FoodChange.Deleted -> {
            stringResource(R.string.nutrition_deleted, change.entry.name)
        }
    }

@Composable
private fun Heading(
    hasTargets: Boolean,
    onAddFood: () -> Unit,
) = FlowRow(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    Text(
        text = stringResource(R.string.nutrition_today),
        style = ZorliftType.title,
        modifier = Modifier.semantics { heading() },
    )
    val add = stringResource(R.string.nutrition_add)
    if (hasTargets) SmallMainButton(add, onAddFood) else SmallStrongButton(add, onAddFood)
}

/** What is left of the day. Tapping it changes the targets. */
@Composable
private fun Left(
    kcal: Int,
    total: FoodTotal,
    targets: DailyTargets,
    onTargets: () -> Unit,
) {
    val ring: @Composable () -> Unit = {
        val eaten = kcal(total.nutrition.kcalTenths ?: 0)
        val left = kcal - eaten
        val spoken = stringResource(R.string.nutrition_eaten_of, wholeNumber(eaten), wholeNumber(kcal))
        ProgressRing(
            fraction = eaten.toFloat() / kcal,
            size = 172.dp,
            stroke = 20.dp,
            color = ZorliftTheme.colors.hi,
            modifier = Modifier.semantics { contentDescription = spoken },
        ) {
            Column(
                // The ring does not grow with the text.
                modifier = Modifier.padding(26.dp).clearAndSetSemantics {},
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BasicText(
                    text = wholeNumber(abs(left)),
                    style = ZorliftType.bigNumber.copy(color = ZorliftTheme.colors.ink),
                    maxLines = 1,
                    softWrap = false,
                    autoSize =
                        TextAutoSize.StepBased(
                            minFontSize = 20.sp,
                            maxFontSize = ZorliftType.bigNumber.fontSize,
                        ),
                )
                Text(
                    text = stringResource(if (left < 0) R.string.nutrition_kcal_over else R.string.nutrition_kcal_left),
                    color = ZorliftTheme.colors.mut,
                    maxLines = 1,
                )
            }
        }
    }
    val bars: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, Arrangement.spacedBy(Spacing.l)) {
            val eaten = total.nutrition
            val colors = ZorliftTheme.colors
            Bar(stringResource(R.string.protein), eaten.proteinMilligrams, targets.proteinGrams, colors.chartProtein)
            Bar(stringResource(R.string.carbs), eaten.carbsMilligrams, targets.carbsGrams, colors.chartCarbs)
            Bar(stringResource(R.string.fat), eaten.fatMilligrams, targets.fatGrams, colors.chartFat)
        }
    }
    val change = stringResource(R.string.nutrition_change_targets)
    val modifier =
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.cardLarge))
            .clickable(onClickLabel = change, role = Role.Button, onClick = onTargets)
            .padding(vertical = 6.dp)
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(modifier, Arrangement.spacedBy(Spacing.xl), Alignment.CenterHorizontally) {
            ring()
            bars(Modifier.fillMaxWidth())
        }
    } else {
        Row(modifier, Arrangement.spacedBy(20.dp), Alignment.CenterVertically) {
            ring()
            bars(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Bar(
    name: String,
    milligrams: Int?,
    target: Int?,
    color: Color,
) = Column(Modifier.semantics(mergeDescendants = true) {}) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(name)
        EatenOf(milligrams, target)
    }
    if (target != null) {
        Box(
            Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .height(10.dp)
                .background(ZorliftTheme.colors.surf, CircleShape),
        ) {
            val eaten = grams(milligrams ?: 0)
            if (eaten > 0) {
                // A round dot is the least that still looks like a bar.
                val fraction = (eaten.toFloat() / target).coerceIn(0.08f, 1f)
                Box(Modifier.fillMaxWidth(fraction).height(10.dp).background(color, CircleShape))
            }
        }
    }
}

/** Without a number of calories to stay under. */
@Composable
private fun Eaten(
    total: FoodTotal,
    targets: DailyTargets?,
    onTargets: (() -> Unit)?,
) = Column(
    modifier =
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.hero))
            .background(ZorliftTheme.colors.card)
            .then(
                if (onTargets == null) {
                    Modifier
                } else {
                    Modifier.clickable(
                        onClickLabel = stringResource(R.string.nutrition_change_targets),
                        role = Role.Button,
                        onClick = onTargets,
                    )
                },
            ).padding(Spacing.xxl),
) {
    BigKcal(total.nutrition.kcalTenths, stringResource(R.string.nutrition_kcal_eaten))
    Nutrients(total.nutrition, ZorliftType.card, Modifier.padding(top = Spacing.l), targets)
}

/** A total that leaves something out says so. */
@Composable
internal fun Missing(
    total: FoodTotal,
    modifier: Modifier = Modifier,
) {
    val missing =
        listOf(
            R.plurals.nutrition_without_kcal to total.withoutKcal,
            R.plurals.nutrition_without_protein to total.withoutProtein,
            R.plurals.nutrition_without_carbs to total.withoutCarbs,
            R.plurals.nutrition_without_fat to total.withoutFat,
        ).filter { (_, count) -> count > 0 }
    if (missing.isEmpty()) return
    Column(modifier) {
        missing.forEach { (text, count) ->
            Text(pluralStringResource(text, count, count), color = ZorliftTheme.colors.mut)
        }
    }
}

@Composable
private fun OfferTargets(onTargets: () -> Unit) =
    ZorliftCard(color = ZorliftTheme.colors.food, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.nutrition_offer), style = ZorliftType.card)
        Text(stringResource(R.string.nutrition_offer_text), modifier = Modifier.padding(top = 6.dp, bottom = Spacing.l))
        CardButton(stringResource(R.string.nutrition_set_targets), onTargets)
    }

@Composable
private fun NothingYet() =
    ZorliftCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.nutrition_nothing), style = ZorliftType.section)
        Text(
            text = stringResource(R.string.nutrition_nothing_text),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = 4.dp),
        )
    }

@Composable
private fun Meals(
    meals: List<EatenMeal>,
    onMeal: (Meal) -> Unit,
) = RowCard {
    meals.forEachIndexed { index, meal ->
        if (index > 0) Line()
        EatenRow(
            name = stringResource(meal.meal.label),
            text = meal.names.joinToString(),
            nutrition = meal.total.nutrition,
            onClick = { onMeal(meal.meal) },
        )
    }
}
