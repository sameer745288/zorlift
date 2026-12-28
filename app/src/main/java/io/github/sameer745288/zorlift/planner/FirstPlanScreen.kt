package io.github.sameer745288.zorlift.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.planning.PlanReason
import io.github.sameer745288.zorlift.domain.planning.ReadyPlan
import io.github.sameer745288.zorlift.domain.planning.WeekCheck
import io.github.sameer745288.zorlift.domain.settings.TrainingTime
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.FullGym
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.estimatedMinutes
import io.github.sameer745288.zorlift.equipment.names
import io.github.sameer745288.zorlift.history.currentLocale
import io.github.sameer745288.zorlift.numberInWords
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.welcome.FirstStep
import io.github.sameer745288.zorlift.welcome.FirstStepDots
import java.time.DayOfWeek
import java.time.format.TextStyle

/** The week that suits the answers of the first start, and why. */
@Composable
fun FirstPlanScreen(
    onBack: () -> Unit,
    onStarted: () -> Unit,
    onChange: (readyPlanId: String) -> Unit,
    onBuild: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FirstPlanViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        when (val current = state) {
            null -> {}

            is FirstPlanState.NoneFits -> {
                NoneFits(current.least, onBack, onBuild)
            }

            is FirstPlanState.Fits -> {
                LaunchedEffect(current.isDone) { if (current.isDone) onStarted() }
                Fits(current, onBack, onStart = viewModel::start, onChange = { onChange(current.plan.id) })
            }
        }
    }
}

@Composable
private fun NoneFits(
    least: TrainingTime,
    onBack: () -> Unit,
    onBuild: () -> Unit,
) = EditorPage(
    onBack = onBack,
    action = { FirstStepDots(FirstStep.PLAN) },
    button = {
        StrongButton(stringResource(R.string.plans_build), onBuild, Modifier.fillMaxWidth(), large = true)
        PlainButton(stringResource(R.string.first_plan_change_answers), onBack, Modifier.fillMaxWidth())
    },
) {
    val days = checkNotNull(least.daysAWeek)
    Title(
        title = stringResource(R.string.first_plan_none),
        text =
            pluralStringResource(
                R.plurals.first_plan_none_text,
                days,
                numberInWords(days),
                lengthText(checkNotNull(least.minutes)),
            ),
    )
}

@Composable
private fun Fits(
    state: FirstPlanState.Fits,
    onBack: () -> Unit,
    onStart: () -> Unit,
    onChange: () -> Unit,
) = EditorPage(
    onBack = onBack,
    action = { FirstStepDots(FirstStep.PLAN) },
    button = {
        if (state.saveFailed) NotSaved()
        StrongButton(stringResource(R.string.first_plan_use), onStart, Modifier.fillMaxWidth(), large = true)
        PlainButton(stringResource(R.string.first_plan_change), onChange, Modifier.fillMaxWidth())
    },
) {
    Title(stringResource(R.string.first_plan_title), state.plan.size(state.wishes.owned.orEmpty()))
    Surface(
        shape = RoundedCornerShape(Radius.cardLarge),
        color = ZorliftTheme.colors.card,
        modifier = Modifier.padding(top = Spacing.xl),
    ) {
        Column(Modifier.padding(horizontal = Spacing.xl, vertical = 6.dp)) {
            DayOfWeek.entries.forEach { day ->
                if (day != DayOfWeek.MONDAY) HorizontalDivider(color = ZorliftTheme.colors.line)
                Day(day, state.plan.days[day])
            }
        }
    }
    Text(
        text = stringResource(R.string.first_plan_why),
        style = ZorliftType.section,
        modifier = Modifier.padding(top = Spacing.xxl, bottom = 2.dp).semantics { heading() },
    )
    Column(Modifier.padding(bottom = Spacing.l)) { state.reasons.forEach { Reason(it.text()) } }
}

@Composable
private fun Title(
    title: String,
    text: String,
) {
    Text(title, style = ZorliftType.title, modifier = Modifier.semantics { heading() })
    Text(text, style = ZorliftType.sub, color = ZorliftTheme.colors.mut, modifier = Modifier.padding(top = 6.dp))
}

/** For example "Three days, about an hour each, in a full gym." */
@Composable
private fun ReadyPlan.size(owned: Set<Equipment>): String {
    val lengths = days.values.map { estimatedMinutes(it.sets) }.toSet()
    val longest = if (minutes == 60) stringResource(R.string.first_plan_hour) else lengthText(minutes)
    return stringResource(
        R.string.first_plan_size,
        pluralStringResource(R.plurals.first_plan_days, days.size, numberInWords(days.size, isAtStart = true)),
        stringResource(if (lengths.size == 1) R.string.first_plan_about else R.string.first_plan_up_to, longest),
        when {
            requires.isEmpty() -> stringResource(R.string.first_plan_without)
            owned.containsAll(FullGym) -> stringResource(R.string.first_plan_in_gym)
            else -> stringResource(R.string.first_plan_with, requires.sorted().names())
        },
    )
}

@Composable
private fun Day(
    day: DayOfWeek,
    routine: Routine?,
) = Row(
    modifier =
        Modifier
            .fillMaxWidth()
            .heightIn(min = 47.dp)
            .padding(vertical = Spacing.xs)
            .semantics(mergeDescendants = true) {},
    verticalAlignment = Alignment.CenterVertically,
) {
    val colors = ZorliftTheme.colors
    val locale = currentLocale()
    val fontScale = LocalDensity.current.fontScale
    val fullName = day.getDisplayName(TextStyle.FULL, locale)
    Text(
        text = day.getDisplayName(TextStyle.SHORT, locale),
        color = colors.mut,
        // Wide enough for every short name, so that the workouts start in one line.
        modifier =
            Modifier
                .widthIn(min = 48.dp * fontScale.coerceAtLeast(1f))
                .semantics { contentDescription = fullName },
    )
    val name: @Composable (Modifier) -> Unit = {
        Text(
            text = routine?.name ?: stringResource(R.string.planner_rest),
            style = ZorliftType.sub,
            fontWeight = if (routine == null) FontWeight.Normal else FontWeight.SemiBold,
            color = if (routine == null) colors.mut else colors.ink,
            modifier = it,
        )
    }
    val size: @Composable () -> Unit = {
        if (routine != null) {
            val count = routine.exercises.size
            Text(pluralStringResource(R.plurals.library_count, count, count), color = colors.mut)
        }
    }
    if (fontScale > 1.3f) {
        Column {
            name(Modifier)
            size()
        }
    } else {
        name(Modifier.weight(1f))
        size()
    }
}

@Composable
private fun Reason(text: String) =
    Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Box(
            modifier = Modifier.size(22.dp).background(ZorliftTheme.colors.acc, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = ZorliftTheme.colors.on,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(text, Modifier.weight(1f))
    }

@Composable
private fun PlanReason.text(): String =
    when (this) {
        is PlanReason.Often -> {
            // English has a word of its own for two times.
            val times =
                if (days == 2) {
                    stringResource(R.string.first_plan_twice)
                } else {
                    stringResource(R.string.first_plan_times, numberInWords(days))
                }
            stringResource(
                if (suitsMuscle) R.string.first_plan_often_for_muscle else R.string.first_plan_often,
                WeekCheck.Counted.names(),
                if (isAtLeast) stringResource(R.string.first_plan_at_least, times) else times,
            )
        }

        is PlanReason.FewerDays -> {
            pluralStringResource(
                if (isForBeginner) R.plurals.first_plan_fewer_days_new else R.plurals.first_plan_fewer_days,
                wished - days,
                numberInWords(days),
                numberInWords(wished),
            )
        }

        is PlanReason.FewerSets -> {
            stringResource(R.string.first_plan_fewer_sets, lengthText(minutes))
        }

        is PlanReason.FirstWeek -> {
            stringResource(if (hasWeights) R.string.first_plan_light else R.string.first_plan_first_reps)
        }

        PlanReason.OwnEquipment -> {
            stringResource(R.string.first_plan_own_equipment)
        }

        PlanReason.OnlyFloor -> {
            stringResource(R.string.first_plan_only_floor)
        }
    }
