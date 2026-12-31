package io.github.sameer745288.zorlift.nutrition

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.LocalUnits
import io.github.sameer745288.zorlift.NumberInput
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.RoundStep
import io.github.sameer745288.zorlift.designsystem.SmallStepper
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.spokenOnChange
import io.github.sameer745288.zorlift.designsystem.spokenOnChangeOf
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.LESS_FOR_FAT_PERCENT
import io.github.sameer745288.zorlift.domain.food.MORE_FOR_MUSCLE_PERCENT
import io.github.sameer745288.zorlift.domain.food.UsualDay
import io.github.sameer745288.zorlift.domain.food.WorkedOutTargets
import io.github.sameer745288.zorlift.domain.settings.Goal
import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import io.github.sameer745288.zorlift.parseNumber
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.short
import io.github.sameer745288.zorlift.symbol
import io.github.sameer745288.zorlift.weightText
import io.github.sameer745288.zorlift.wholeNumber
import java.math.BigDecimal

@Composable
internal fun TargetResult(
    state: TargetsState,
    viewModel: TargetsViewModel,
    onBack: () -> Unit,
    onGoal: () -> Unit,
) = EditorPage(onBack = onBack, action = {}, button = { UseTargets(state, viewModel) }) {
    val worked = state.workedOut ?: return@EditorPage
    val targets = state.targets
    PageTitle(stringResource(R.string.targets_title))
    GoalLine(state.goal, worked.isAlreadyLight, onGoal)
    Hero {
        RoundStep(
            sign = "−",
            label = stringResource(R.string.targets_fewer_kcal),
            onClick = { viewModel.stepKcal(up = false) },
            fill = Color.White.copy(alpha = 0.55f),
            textColor = ZorliftTheme.colors.on,
            size = 56.dp,
            enabled = (targets.kcal ?: 0) > state.lowestKcal,
        )
        Column(
            modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {},
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = wholeNumber(targets.kcal ?: 0),
                style = ZorliftType.bigNumber,
                modifier = Modifier.spokenOnChangeOf(targets.kcal),
            )
            Text(stringResource(R.string.targets_kcal_a_day), style = ZorliftType.sub)
        }
        RoundStep(
            sign = "+",
            label = stringResource(R.string.targets_more_kcal),
            onClick = { viewModel.stepKcal(up = true) },
            fill = Color.White.copy(alpha = 0.55f),
            textColor = ZorliftTheme.colors.on,
            size = 56.dp,
        )
    }
    if (worked.isAlreadyLight) {
        Notice(
            title = stringResource(R.string.targets_no_cut),
            text = stringResource(R.string.targets_no_cut_text),
            modifier = Modifier.padding(top = Spacing.m),
        )
    }
    if (worked.kcalForGoal < state.lowestKcal || targets.kcal == state.lowestKcal) {
        Notice(
            title = stringResource(R.string.targets_lowest),
            text =
                if (worked.kcalForGoal < state.lowestKcal) {
                    stringResource(
                        R.string.targets_goal_too_low,
                        wholeNumber(worked.kcalForGoal),
                        wholeNumber(state.lowestKcal),
                    )
                } else {
                    stringResource(R.string.targets_lowest_text, wholeNumber(state.lowestKcal))
                },
            modifier = Modifier.padding(top = Spacing.m),
        )
    }
    RowCard(Modifier.padding(top = Spacing.m)) {
        TargetStepper(
            R.string.protein,
            R.string.targets_protein_text,
            grams(targets.proteinGrams),
            viewModel::stepProtein,
        )
        Line()
        TargetStepper(R.string.fat, R.string.targets_fat_text, grams(targets.fatGrams), viewModel::stepFat)
        Line()
        CarbsRow(targets)
        Line()
        TargetStepper(
            R.string.water,
            R.string.targets_water_text,
            litres(targets.waterMillilitres),
            viewModel::stepWater,
        )
    }
    if (targets.isOverfull) Overfull(targets)
    HowItIsWorkedOut(worked, state.draft.answers.day, state.draft.answers.workoutsAWeek ?: 0)
    Notice(
        title = stringResource(R.string.targets_first_guess),
        text = stringResource(R.string.targets_first_guess_text),
        modifier = Modifier.padding(top = Spacing.m),
    )
    AskYourDoctor()
}

/** The numbers of a doctor, a dietitian or the user. Each can stay empty. */
@Composable
internal fun OwnTargets(
    state: TargetsState,
    viewModel: TargetsViewModel,
    onBack: () -> Unit,
) = EditorPage(onBack = onBack, action = {}, button = { UseTargets(state, viewModel) }) {
    val targets = state.targets
    PageTitle(stringResource(R.string.targets_title))
    PageText(stringResource(R.string.targets_own_text))
    NumberInput(
        initial = targets.kcal?.toString().orEmpty(),
        label = stringResource(R.string.targets_kcal_a_day),
        onTyped = { text -> viewModel.changeOwn { it.copy(kcal = text.toIntOrNull()) } },
        style = ZorliftType.bigNumber,
        color = ZorliftTheme.colors.on,
        modifier = Modifier.fillMaxWidth(),
    ) { number ->
        Hero {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                number()
                Text(stringResource(R.string.targets_kcal_a_day), style = ZorliftType.sub)
            }
        }
    }
    if (state.isTooLow) {
        Notice(
            title = stringResource(R.string.targets_too_low),
            text = stringResource(R.string.targets_lowest_text, wholeNumber(state.lowestKcal)),
            modifier = Modifier.padding(top = Spacing.m),
        )
    }
    RowCard(Modifier.padding(top = Spacing.m)) {
        NumberRow(
            name = stringResource(R.string.protein),
            initial = targets.proteinGrams?.toString().orEmpty(),
            unit = stringResource(R.string.unit_g),
            onTyped = { text -> viewModel.changeOwn { it.copy(proteinGrams = text.toIntOrNull()) } },
        )
        Line()
        NumberRow(
            name = stringResource(R.string.fat),
            initial = targets.fatGrams?.toString().orEmpty(),
            unit = stringResource(R.string.unit_g),
            onTyped = { text -> viewModel.changeOwn { it.copy(fatGrams = text.toIntOrNull()) } },
        )
        Line()
        NumberRow(
            name = stringResource(R.string.water),
            initial = targets.waterMillilitres?.let { it.toBigDecimal().movePointLeft(3).short() }.orEmpty(),
            unit = stringResource(R.string.unit_litres),
            spokenUnit = stringResource(R.string.unit_litres_spoken),
            decimals = 2,
            isLast = true,
            onTyped = { text ->
                viewModel.changeOwn { it.copy(waterMillilitres = parseNumber(text)?.movePointRight(3)?.toInt()) }
            },
        )
        if (targets.carbsGrams != null) {
            Line()
            CarbsRow(targets)
        }
    }
    if (targets.isOverfull && !state.isTooLow) Overfull(targets)
    AskYourDoctor()
}

@Composable
private fun ColumnScope.UseTargets(
    state: TargetsState,
    viewModel: TargetsViewModel,
) {
    if (state.saveFailed) SaveFailed()
    StrongButton(
        text =
            stringResource(
                state.missing ?: if (state.targets.isEmpty) R.string.targets_remove else R.string.targets_use,
            ),
        onClick = viewModel::save,
        enabled = state.missing == null,
        large = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun GoalLine(
    goal: Goal?,
    isAlreadyLight: Boolean,
    onGoal: () -> Unit,
) = FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
    Text(
        text = stringResource(if (isAlreadyLight) R.string.targets_for_keeping else goal.purpose),
        style = ZorliftType.sub,
        color = ZorliftTheme.colors.mut,
        modifier = Modifier.padding(end = 6.dp),
    )
    Box(
        modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onGoal),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(if (goal == null) R.string.targets_choose_goal else R.string.targets_change_goal),
            style = ZorliftType.sub,
            fontWeight = FontWeight.SemiBold,
            color = ZorliftTheme.colors.hi,
            textDecoration = TextDecoration.Underline,
        )
    }
}

@Composable
private fun Hero(content: @Composable RowScope.() -> Unit) =
    Surface(
        shape = RoundedCornerShape(Radius.hero),
        color = ZorliftTheme.colors.acc,
        contentColor = ZorliftTheme.colors.on,
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.s),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = Spacing.xxl),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }

@Composable
private fun TargetStepper(
    @StringRes name: Int,
    @StringRes text: Int,
    value: String,
    onStep: (up: Boolean) -> Unit,
) {
    val label = stringResource(name)
    SmallStepper(
        name = label,
        text = stringResource(text),
        value = value,
        decreaseLabel = stringResource(R.string.targets_less_of, label.lowercase()),
        increaseLabel = stringResource(R.string.targets_more_of, label.lowercase()),
        onDecrease = { onStep(false) },
        onIncrease = { onStep(true) },
    )
}

@Composable
private fun CarbsRow(targets: DailyTargets) =
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.carbs), style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.targets_carbs_text), color = ZorliftTheme.colors.mut)
        }
        Text(grams(targets.carbsGrams), style = ZorliftType.heading)
    }

@Composable
private fun Overfull(targets: DailyTargets) =
    Notice(
        title = stringResource(R.string.targets_overfull),
        text = stringResource(R.string.targets_overfull_text, wholeNumber(targets.kcal ?: 0)),
        modifier = Modifier.padding(top = Spacing.m),
    )

@Composable
private fun AskYourDoctor() =
    Text(
        text = stringResource(R.string.targets_ask_doctor),
        modifier = Modifier.padding(horizontal = 2.dp, vertical = Spacing.l),
    )

@Composable
private fun ColumnScope.HowItIsWorkedOut(
    worked: WorkedOutTargets,
    day: UsualDay?,
    workouts: Int,
) {
    Text(
        text = stringResource(R.string.targets_how),
        style = ZorliftType.section,
        modifier = Modifier.padding(top = 24.dp, bottom = Spacing.s).semantics { heading() },
    )
    RowCard {
        Step(
            title = stringResource(R.string.targets_at_rest),
            text = stringResource(R.string.targets_at_rest_text),
            value = wholeNumber(worked.kcalAtRest),
        )
        Line()
        val usual = stringResource(day.sentence)
        Step(
            title =
                if (workouts == 0) {
                    usual
                } else {
                    stringResource(
                        R.string.targets_day_and_workouts,
                        usual,
                        pluralStringResource(R.plurals.targets_workouts, workouts, workouts),
                    )
                },
            text = stringResource(R.string.targets_times, BigDecimal.valueOf(worked.dayHundredths.toLong(), 2).short()),
            value = wholeNumber(worked.kcalNeeded),
        )
        goalStep(worked)?.let { (title, text) ->
            Line()
            Step(title, text, wholeNumber(worked.kcalForGoal))
        }
        Line()
        Step(stringResource(R.string.protein), proteinRule(worked), grams(worked.targets.proteinGrams))
        Line()
        Step(stringResource(R.string.fat), stringResource(R.string.targets_fat_rule), grams(worked.targets.fatGrams))
    }
}

/** Null when the goal changes nothing. */
@Composable
private fun goalStep(worked: WorkedOutTargets): Pair<String, String>? =
    when {
        worked.goal == Goal.BUILD_MUSCLE -> {
            stringResource(R.string.goal_building_muscle) to
                stringResource(R.string.targets_percent_more, MORE_FOR_MUSCLE_PERCENT)
        }

        worked.goal == Goal.LOSE_FAT && !worked.isAlreadyLight -> {
            stringResource(R.string.goal_losing_fat) to
                if (worked.isLessByMost) {
                    stringResource(R.string.targets_kcal_less, wholeNumber(worked.kcalNeeded - worked.kcalForGoal))
                } else {
                    stringResource(R.string.targets_percent_less, LESS_FOR_FAT_PERCENT)
                }
        }

        else -> {
            null
        }
    }

@Composable
private fun proteinRule(worked: WorkedOutTargets): String {
    val unit = LocalUnits.current.weights
    val perKilogram = BigDecimal.valueOf(worked.proteinTenths.toLong(), 1)
    val each = if (unit == WeightUnit.KILOGRAMS) perKilogram else unit.gramsFrom(perKilogram)
    val rule = stringResource(R.string.targets_protein_rule, each.short(), unit.symbol())
    val counted = worked.proteinWeightGrams ?: return rule
    return stringResource(
        R.string.targets_protein_up_to,
        each.short(),
        unit.symbol(),
        weightText(counted, decimals = 0),
    )
}

/** Turns grams for each kilogram into grams for each of this unit. */
private fun WeightUnit.gramsFrom(perKilogram: BigDecimal): BigDecimal =
    (perKilogram * grams(BigDecimal.ONE).toBigDecimal()).movePointLeft(3)

@Composable
private fun Step(
    title: String,
    text: String,
    value: String,
) = Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.m).semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
) {
    Column(Modifier.weight(1f)) {
        Text(title, fontWeight = FontWeight.SemiBold)
        Text(text, color = ZorliftTheme.colors.mut)
    }
    Text(value, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun grams(grams: Int?): String = stringResource(R.string.grams, wholeNumber(grams ?: 0))

@get:StringRes
private val Goal?.purpose: Int
    get() =
        when (this) {
            Goal.BUILD_MUSCLE -> R.string.targets_for_muscle
            Goal.GET_STRONGER -> R.string.targets_for_strength
            Goal.LOSE_FAT -> R.string.targets_for_losing_fat
            Goal.STAY_ACTIVE -> R.string.targets_for_staying_active
            null -> R.string.targets_for_keeping
        }

@get:StringRes
private val UsualDay?.sentence: Int
    get() =
        when (this) {
            UsualDay.ON_FEET -> R.string.targets_day_on_feet
            UsualDay.HEAVY_WORK -> R.string.targets_day_heavy_work
            else -> R.string.targets_day_sitting
        }
