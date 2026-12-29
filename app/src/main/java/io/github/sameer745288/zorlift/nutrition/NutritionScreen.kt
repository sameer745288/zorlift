package io.github.sameer745288.zorlift.nutrition

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.SmallStrongButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.UndoBar
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.food.FoodTotal
import io.github.sameer745288.zorlift.wholeNumber

@Composable
fun NutritionScreen(
    onAddFood: () -> Unit,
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
                        .padding(horizontal = Spacing.screenEdge, vertical = Spacing.xxl),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                Heading(onAddFood)
                Eaten(current.total)
                Missing(current.total)
                if (current.undoFailed) {
                    ZorliftCard(
                        color = ZorliftTheme.colors.food,
                        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
                    ) { Text(stringResource(R.string.change_failed)) }
                }
                if (current.meals.isEmpty()) NothingYet() else Meals(current.meals)
            }
            current.added?.let {
                UndoBar(
                    text = addedText(it),
                    undo = stringResource(R.string.undo),
                    onUndo = viewModel::undo,
                    onGone = viewModel::forgetAdded,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = Spacing.m),
                )
            }
        }
    }
}

@Composable
private fun addedText(added: Added): String {
    val meal = stringResource(added.meal.label).lowercase()
    val name = added.name ?: return stringResource(R.string.nutrition_copied, meal)
    return stringResource(R.string.nutrition_added, name, meal)
}

@Composable
private fun Heading(onAddFood: () -> Unit) =
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.nutrition_today),
            style = ZorliftType.title,
            modifier = Modifier.semantics { heading() },
        )
        SmallStrongButton(stringResource(R.string.nutrition_add), onAddFood)
    }

@Composable
private fun Eaten(total: FoodTotal) =
    ZorliftCard(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val kcal = total.nutrition.kcalTenths?.let { wholeNumber(kcal(it)) } ?: "–"
            Text(kcal, style = ZorliftType.bigNumber, modifier = Modifier.alignByBaseline())
            Text(
                text = stringResource(R.string.nutrition_kcal_eaten),
                style = ZorliftType.sub,
                color = ZorliftTheme.colors.mut,
                modifier = Modifier.alignByBaseline(),
            )
        }
        Nutrients(total.nutrition, ZorliftType.card, Modifier.padding(top = Spacing.l))
    }

/** A total that leaves something out says so. */
@Composable
private fun Missing(total: FoodTotal) {
    val missing =
        listOf(
            R.plurals.nutrition_without_kcal to total.withoutKcal,
            R.plurals.nutrition_without_protein to total.withoutProtein,
            R.plurals.nutrition_without_carbs to total.withoutCarbs,
            R.plurals.nutrition_without_fat to total.withoutFat,
        ).filter { (_, count) -> count > 0 }
    if (missing.isEmpty()) return
    Column {
        missing.forEach { (text, count) ->
            Text(pluralStringResource(text, count, count), color = ZorliftTheme.colors.mut)
        }
    }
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
private fun Meals(meals: List<EatenMeal>) =
    RowCard {
        meals.forEachIndexed { index, meal ->
            if (index > 0) Line()
            MealRow(meal)
        }
    }

@Composable
private fun MealRow(meal: EatenMeal) {
    val eaten = meal.total.nutrition
    val protein =
        eaten.proteinMilligrams?.let { stringResource(R.string.grams_protein, wholeNumber(grams(it))) }
            ?: stringResource(R.string.protein_missing)
    val words: @Composable (Modifier) -> Unit = {
        Column(it) {
            Text(stringResource(meal.meal.label), style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
            Text(meal.names.joinToString(), color = ZorliftTheme.colors.mut)
        }
    }
    val numbers: @Composable (TextAlign) -> Unit = { align ->
        Text(kcalText(eaten.kcalTenths), fontWeight = FontWeight.SemiBold, textAlign = align)
        Text(protein, color = ZorliftTheme.colors.mut, textAlign = align)
    }
    val modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.m).semantics(mergeDescendants = true) {}
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(modifier) {
            words(Modifier)
            numbers(TextAlign.Start)
        }
    } else {
        Row(modifier, Arrangement.spacedBy(Spacing.m)) {
            words(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) { numbers(TextAlign.End) }
        }
    }
}
