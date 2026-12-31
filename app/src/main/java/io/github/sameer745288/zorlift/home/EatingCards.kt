package io.github.sameer745288.zorlift.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.RoundStep
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.UndoBar
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.asButton
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.designsystem.spoken
import io.github.sameer745288.zorlift.nutrition.ChangeFailed
import io.github.sameer745288.zorlift.nutrition.GLASS
import io.github.sameer745288.zorlift.nutrition.NO_NUMBER
import io.github.sameer745288.zorlift.nutrition.WaterBar
import io.github.sameer745288.zorlift.nutrition.grams
import io.github.sameer745288.zorlift.nutrition.kcal
import io.github.sameer745288.zorlift.nutrition.litres
import io.github.sameer745288.zorlift.nutrition.proteinText
import io.github.sameer745288.zorlift.nutrition.waterGoalText
import io.github.sameer745288.zorlift.wholeNumber
import io.github.sameer745288.zorlift.workout.DOUBLE_TAP_MS
import kotlinx.coroutines.delay
import kotlin.math.abs

/** Food and water of today, next to each other or below each other in large text. */
@Composable
internal fun EatingCards(
    eating: Eating,
    onFood: () -> Unit,
    onWater: () -> Unit,
    viewModel: HomeViewModel,
) = Column {
    if (isTight()) {
        FoodCard(eating, onFood, Modifier.fillMaxWidth())
        Spacer(Modifier.height(Spacing.m))
        WaterCard(eating, onWater, viewModel::drink, Modifier.fillMaxWidth())
    } else {
        Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(Spacing.m)) {
            val modifier = Modifier.weight(1f).fillMaxHeight()
            FoodCard(eating, onFood, modifier)
            WaterCard(eating, onWater, viewModel::drink, modifier)
        }
    }
    if (eating.waterFailed) ChangeFailed(Modifier.padding(top = Spacing.m))
    if (eating.justDrunkMillilitres > 0) UndoWater(eating.justDrunkMillilitres, viewModel)
}

/** Not on top of the page as elsewhere, because there it can cover the plus. A second glass would undo the first. */
@Composable
private fun UndoWater(
    millilitres: Int,
    viewModel: HomeViewModel,
) {
    val inView = remember { BringIntoViewRequester() }
    LaunchedEffect(millilitres) {
        // The plus must not move away from someone who logs two glasses.
        delay(DOUBLE_TAP_MS)
        inView.bringIntoView()
    }
    Box(
        Modifier
            .bringIntoViewRequester(inView)
            .padding(top = Spacing.xs)
            .fillMaxWidth()
            .heightIn(min = 64.dp),
    ) {
        UndoBar(
            text = stringResource(R.string.home_water_added, litres(millilitres)),
            undo = stringResource(R.string.undo),
            onUndo = viewModel::undoWater,
            onGone = viewModel::forgetWater,
        )
    }
}

@Composable
private fun FoodCard(
    eating: Eating,
    onClick: () -> Unit,
    modifier: Modifier,
) = Surface(
    onClick = onClick,
    shape = RoundedCornerShape(Radius.cardLarge),
    color = ZorliftTheme.colors.food,
    modifier = modifier.asButton(),
) {
    Column(Modifier.heightIn(min = 172.dp).padding(18.dp)) {
        val eaten = eating.total.nutrition
        val target = eating.targets?.kcal
        Text(stringResource(R.string.home_food), style = ZorliftType.section)
        Spacer(Modifier.weight(1f).heightIn(min = Spacing.s))
        val left = target?.let { it - kcal(eaten.kcalTenths ?: 0) }
        Number((left?.let(::abs) ?: eaten.kcalTenths?.let(::kcal))?.let { wholeNumber(it) })
        Text(
            stringResource(
                when {
                    left == null -> R.string.nutrition_kcal_eaten
                    left < 0 -> R.string.nutrition_kcal_over
                    else -> R.string.nutrition_kcal_left
                },
            ),
        )
        val protein = eating.targets?.proteinGrams
        val toGo = protein?.let { it - grams(eaten.proteinMilligrams ?: 0) }
        Text(
            text =
                when {
                    toGo == null -> proteinText(eaten.proteinMilligrams)
                    toGo > 0 -> stringResource(R.string.home_protein_to_go, wholeNumber(toGo))
                    else -> stringResource(R.string.home_protein_reached)
                },
            modifier = Modifier.padding(top = Spacing.xs),
        )
    }
}

@Composable
private fun WaterCard(
    eating: Eating,
    onClick: () -> Unit,
    onDrink: () -> Unit,
    modifier: Modifier,
) = Surface(
    onClick = onClick,
    shape = RoundedCornerShape(Radius.cardLarge),
    color = ZorliftTheme.colors.water,
    modifier = modifier.asButton(),
) {
    Box {
        Column(Modifier.heightIn(min = 172.dp).padding(18.dp)) {
            val target = eating.targets?.waterMillilitres
            Text(stringResource(R.string.water), style = ZorliftType.section, modifier = Modifier.padding(end = 48.dp))
            Spacer(Modifier.weight(1f).heightIn(min = Spacing.s))
            Number(litres(eating.waterMillilitres))
            Text(waterGoalText(target))
            if (target != null) WaterBar(eating.waterMillilitres, target, Modifier.padding(top = Spacing.m))
        }
        RoundStep(
            sign = "+",
            label = stringResource(R.string.home_drink, GLASS),
            onClick = onDrink,
            fill = ZorliftTheme.colors.card,
            modifier = Modifier.align(Alignment.TopEnd).padding(Spacing.m),
        )
    }
}

/** Null is unknown. It gets smaller in a narrow card. */
@Composable
private fun Number(text: String?) =
    BasicText(
        text = text ?: NO_NUMBER,
        modifier = Modifier.spoken(stringResource(R.string.spoken_not_known).takeIf { text == null }),
        style = ZorliftType.bigNumber.copy(color = ZorliftTheme.colors.ink),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 24.sp, maxFontSize = ZorliftType.bigNumber.fontSize),
    )
