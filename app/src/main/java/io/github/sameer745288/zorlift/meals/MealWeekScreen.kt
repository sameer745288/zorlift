package io.github.sameer745288.zorlift.meals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.UndoBar
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealDay
import io.github.sameer745288.zorlift.domain.food.MealSlot
import io.github.sameer745288.zorlift.domain.food.Nutrition
import io.github.sameer745288.zorlift.domain.food.nutrition
import io.github.sameer745288.zorlift.domain.food.total
import io.github.sameer745288.zorlift.exercise.ChoiceRing
import io.github.sameer745288.zorlift.nutrition.ChangeFailed
import io.github.sameer745288.zorlift.nutrition.Line
import io.github.sameer745288.zorlift.nutrition.Missing
import io.github.sameer745288.zorlift.nutrition.PageText
import io.github.sameer745288.zorlift.nutrition.PageTitle
import io.github.sameer745288.zorlift.nutrition.RowCard
import io.github.sameer745288.zorlift.nutrition.gramsText
import io.github.sameer745288.zorlift.nutrition.kcal
import io.github.sameer745288.zorlift.nutrition.kcalText
import io.github.sameer745288.zorlift.nutrition.label
import io.github.sameer745288.zorlift.nutrition.proteinText
import io.github.sameer745288.zorlift.nutrition.undoText
import io.github.sameer745288.zorlift.planner.dayName
import io.github.sameer745288.zorlift.recipe.DishPicture
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.shopping.BagButton
import io.github.sameer745288.zorlift.wholeNumber
import java.time.LocalDate
import java.time.format.TextStyle

/** What the user plans to eat in the coming days. */
@Composable
fun MealWeekScreen(
    onBack: () -> Unit,
    onChoose: (PlanPlace) -> Unit,
    onPlanned: (PlanPlace) -> Unit,
    /** Only today has meals that are eaten. */
    onEaten: (Meal) -> Unit,
    onReminders: () -> Unit,
    onShopping: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MealWeekViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        val day = current.selected
        EditorPage(
            onBack = onBack,
            action = { BagButton(onShopping) },
            button = {
                current.undoable?.let {
                    UndoBar(
                        text = undoText(it),
                        undo = stringResource(R.string.undo),
                        onUndo = viewModel::undo,
                        onGone = viewModel::forgetUndo,
                    )
                }
            },
        ) {
            PageTitle(stringResource(R.string.meals_title))
            PageText(stringResource(R.string.meals_planned, current.planned, current.days.sumOf { it.slots.size }))
            if (current.undoFailed) ChangeFailed(Modifier.padding(top = Spacing.m))
            Days(current, viewModel::select)
            DayTotal(day, current.targets)
            Missing(day.total, Modifier.padding(top = Spacing.s))
            RowCard(Modifier.padding(top = Spacing.m)) {
                day.slots.forEachIndexed { index, slot ->
                    if (index > 0) Line()
                    SlotRow(slot) {
                        val place = PlanPlace(day.date, slot.meal)
                        when (slot) {
                            is MealSlot.Empty -> onChoose(place)
                            is MealSlot.Planned -> onPlanned(place)
                            is MealSlot.Eaten -> onEaten(slot.meal)
                        }
                    }
                }
            }
            current.soak?.let {
                val text = soakText(it, current.today, saysWhatFor = it.night == day.date)
                SoakCard(
                    text = if (current.remindsToSoak) "$text ${stringResource(R.string.soak_reminder)}" else text,
                    onClick = onReminders,
                )
            }
        }
    }
}

@Composable
private fun SoakCard(
    text: String,
    onClick: () -> Unit,
) = Row(
    modifier =
        Modifier
            .padding(top = Spacing.m)
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(ZorliftTheme.colors.water)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(Spacing.xl),
    horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(text, Modifier.weight(1f))
    Icon(painterResource(R.drawable.ic_forward), contentDescription = null, tint = ZorliftTheme.colors.mut)
}

@Composable
private fun Days(
    state: MealWeekState,
    onDay: (LocalDate) -> Unit,
) = Row(Modifier.fillMaxWidth().padding(top = Spacing.l, bottom = Spacing.l).selectableGroup()) {
    // Seven circles fill the width, so what is in them can not grow.
    val density = LocalDensity.current
    val isLarge = density.fontScale > 1.3f
    state.days.forEach { day ->
        val isSelected = day.date == state.selected.date
        val spoken =
            stringResource(
                R.string.meals_day_spoken,
                day.date.dayName(TextStyle.FULL),
                day.slots.count { it !is MealSlot.Empty },
                day.slots.size,
            )
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .selectable(isSelected, role = Role.Tab, onClick = { onDay(day.date) })
                    .semantics(mergeDescendants = true) { contentDescription = spoken },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1f)),
            ) { DayNumber(day, isSelected) }
            Text(
                text = day.date.dayName(if (isLarge) TextStyle.NARROW else TextStyle.SHORT),
                style = ZorliftType.label,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun DayNumber(
    day: MealDay,
    isSelected: Boolean,
) {
    val colors = ZorliftTheme.colors
    Box(
        modifier =
            Modifier
                .widthIn(max = 52.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .then(if (isSelected) Modifier.border(2.5.dp, colors.ink, CircleShape) else Modifier)
                .padding(5.dp)
                .background(if (day.isFull) colors.acc else colors.surf, CircleShape)
                .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = day.date.dayOfMonth.toString(),
            style = ZorliftType.sub,
            fontWeight = FontWeight.SemiBold,
            color = if (day.isFull) colors.on else colors.ink,
        )
    }
}

/** Lime once every meal has something. */
@Composable
private fun DayTotal(
    day: MealDay,
    targets: DailyTargets?,
) {
    val eaten = day.total.nutrition
    val kcal: @Composable (Modifier) -> Unit = {
        BigNumber(
            number = kcalNumber(eaten.kcalTenths),
            text =
                targets?.kcal?.let { target -> stringResource(R.string.meals_of_kcal, wholeNumber(target)) }
                    ?: stringResource(R.string.unit_kcal),
            modifier = it,
        )
    }
    val protein: @Composable (Modifier) -> Unit = {
        BigNumber(
            number = gramsText(eaten.proteinMilligrams),
            text =
                targets?.proteinGrams?.let { target ->
                    stringResource(R.string.meals_of_protein, wholeNumber(target))
                } ?: stringResource(R.string.protein).lowercase(),
            modifier = it,
        )
    }
    ZorliftCard(
        color = if (day.isFull) ZorliftTheme.colors.acc else ZorliftTheme.colors.surf,
        contentColor = if (day.isFull) ZorliftTheme.colors.on else ZorliftTheme.colors.ink,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (LocalDensity.current.fontScale > 1.3f) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                kcal(Modifier)
                protein(Modifier)
            }
        } else {
            Row {
                kcal(Modifier.weight(1f))
                protein(Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun BigNumber(
    number: String,
    text: String,
    modifier: Modifier = Modifier,
) = Column(modifier.semantics(mergeDescendants = true) {}) {
    Text(number, style = ZorliftType.heading)
    Text(text)
}

@Composable
private fun SlotRow(
    slot: MealSlot,
    onClick: () -> Unit,
) = Row(
    modifier =
        Modifier
            .fillMaxWidth()
            .clickable(
                onClick = onClick,
            ).heightIn(min = 82.dp)
            .padding(vertical = Spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    verticalAlignment = Alignment.CenterVertically,
) {
    when (slot) {
        is MealSlot.Empty -> {
            Plus()
            SlotText(slot.meal, stringResource(R.string.meals_choose), stringResource(R.string.meals_nothing))
        }

        is MealSlot.Planned -> {
            val dish = slot.planned.dish
            DishPicture(dish, PictureSize)
            SlotText(slot.meal, dish.name, mealNumbers(dish.nutrition))
        }

        is MealSlot.Eaten -> {
            DishPicture(slot.planned?.dish, PictureSize)
            SlotText(
                meal = slot.meal,
                name =
                    slot.entries
                        .map { it.name }
                        .distinct()
                        .joinToString(),
                text = mealNumbers(slot.entries.total().nutrition),
                modifier = Modifier.weight(1f),
            )
            val eaten = stringResource(R.string.meals_eaten)
            Box(Modifier.semantics { contentDescription = eaten }) { ChoiceRing(isChosen = true, size = 28.dp) }
        }
    }
}

@Composable
private fun SlotText(
    meal: Meal,
    name: String,
    text: String,
    modifier: Modifier = Modifier,
) = Column(modifier) {
    Text(stringResource(meal.label), color = ZorliftTheme.colors.mut)
    Text(name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
    Text(text, color = ZorliftTheme.colors.mut)
}

@Composable
private fun Plus() =
    Box(
        modifier = Modifier.size(PictureSize).background(ZorliftTheme.colors.surf, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(R.drawable.ic_plus), contentDescription = null) }

/** For example "2,331", or a dash when it is not known. */
@Composable
internal fun kcalNumber(tenths: Int?): String = tenths?.let { wholeNumber(kcal(it)) } ?: "–"

/** For example "597 kcal, 25 g protein". */
@Composable
internal fun mealNumbers(nutrition: Nutrition): String =
    stringResource(
        R.string.add_food_amount,
        kcalText(nutrition.kcalTenths),
        proteinText(nutrition.proteinMilligrams),
    )

internal val PictureSize = 56.dp
