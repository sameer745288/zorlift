package io.github.sameer745288.zorlift.planner

import android.icu.text.ListFormatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.ChooseDay
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.planning.ENOUGH_WEEKLY_SETS
import io.github.sameer745288.zorlift.domain.planning.WeekCheck
import io.github.sameer745288.zorlift.domain.planning.sets
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.estimatedMinutes
import io.github.sameer745288.zorlift.exercise.label
import io.github.sameer745288.zorlift.history.currentLocale
import io.github.sameer745288.zorlift.history.format
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle

/** The whole week at a glance, what is worth a second look, and when the plan starts and ends. */
@Composable
internal fun PlanReview(
    state: PlanBuilderState,
    viewModel: PlanBuilderViewModel,
) = PlanPage(onBack = { viewModel.review(false) }) {
    val check = state.check
    val noName = stringResource(R.string.builder_name_empty)
    Text(
        text = state.name.trim().ifEmpty { noName },
        style = ZorliftType.title,
        modifier = Modifier.semantics { heading() },
    )
    if (check.trainingDays > 0) {
        Text(
            text =
                stringResource(
                    R.string.review_size,
                    pluralStringResource(R.plurals.plan_days, check.trainingDays, check.trainingDays),
                    pluralStringResource(R.plurals.sets, check.sets, check.sets),
                    lengthText(estimatedMinutes(check.sets)),
                ),
            style = ZorliftType.sub,
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
    DayCircles(state.days, Modifier.padding(top = Spacing.xl))
    if (check.trainingDays > 0) {
        QuickCheck(state, onChange = viewModel::open)
        Timing(state.timing, viewModel)
    } else if (!state.isNew) {
        Text(stringResource(R.string.review_ends_plan), Modifier.padding(top = Spacing.xxl))
    }
    if (state.saveFailed) {
        ZorliftCard(
            color = ZorliftTheme.colors.food,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.l)
                    .semantics { liveRegion = LiveRegionMode.Assertive },
        ) { Text(stringResource(R.string.plan_not_saved)) }
    }
    MainButton(
        text =
            stringResource(
                when {
                    !state.canSave -> R.string.plan_needs_workout
                    state.isNew -> R.string.review_start_plan
                    else -> R.string.plan_save
                },
            ),
        onClick = { viewModel.save(noName) },
        enabled = state.canSave,
        large = true,
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.xxl),
    )
}

@Composable
private fun SectionTitle(text: String) =
    Text(
        text = text,
        style = ZorliftType.section,
        modifier = Modifier.padding(top = Spacing.xxl, bottom = Spacing.s).semantics { heading() },
    )

@Composable
private fun QuickCheck(
    state: PlanBuilderState,
    onChange: (DayOfWeek) -> Unit,
) {
    val check = state.check
    SectionTitle(stringResource(R.string.review_check))
    Surface(shape = RoundedCornerShape(Radius.cardLarge), color = ZorliftTheme.colors.card) {
        Column(Modifier.padding(horizontal = Spacing.xl, vertical = 6.dp)) {
            if (check.repeatedFocus.isEmpty()) {
                CheckRow(stringResource(R.string.review_recovery), stringResource(R.string.review_recovery_text))
            }
            check.repeatedFocus.forEach { (group, days) ->
                val muscle = listOf(group)
                CheckRow(
                    title =
                        stringResource(
                            R.string.review_little_rest,
                            stringResource(group.label).lowercase(currentLocale()),
                        ),
                    text =
                        pluralStringResource(
                            R.plurals.review_little_rest_text,
                            muscle.wordCount,
                            muscle.names(),
                            days.names(),
                        ),
                    isFine = false,
                )
            }
            if (!check.hasRestDay) {
                CheckRow(
                    title = stringResource(R.string.review_no_rest_day),
                    text = stringResource(R.string.review_no_rest_day_text),
                    isFine = false,
                )
            }
            if (check.low.isEmpty()) {
                CheckRow(
                    title = stringResource(R.string.review_balanced),
                    text = stringResource(R.string.review_balanced_text, ENOUGH_WEEKLY_SETS),
                )
            } else {
                CheckRow(
                    title = pluralStringResource(R.plurals.review_low, check.low.wordCount, check.low.names()),
                    text = lowText(check),
                    isFine = false,
                )
                // The day that trains it most is the easiest one to add a set to.
                val day =
                    DayOfWeek.entries
                        .filter { state.days[it].setsOf(check.low.first()) > 0 }
                        .maxByOrNull { state.days[it].setsOf(check.low.first()) }
                QuietButton(
                    text =
                        if (day == null) {
                            stringResource(R.string.review_change)
                        } else {
                            stringResource(R.string.review_change_day, listOf(day).names())
                        },
                    onClick = { onChange(day ?: state.day) },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = Spacing.m),
                )
            }
        }
    }
}

private fun Routine?.setsOf(group: MuscleGroup) = this?.sets(group) ?: 0

/** "8 sets a week. 2 more would help." or, for more than one, "Sets a week: chest 4 and legs 8. Aim for about 10 each." */
@Composable
private fun lowText(check: WeekCheck): String {
    val locale = currentLocale()
    val sets = check.low.map { checkNotNull(check.weeklySets[it]) }
    if (sets.size == 1) {
        val missing = ENOUGH_WEEKLY_SETS - sets.first()
        return pluralStringResource(
            R.plurals.review_low_one,
            missing,
            pluralStringResource(R.plurals.sets, sets.first(), sets.first()),
            missing,
        )
    }
    val each =
        check.low.mapIndexed {
            index,
            group,
            ->
            "${stringResource(group.label).lowercase(locale)} ${sets[index]}"
        }
    return stringResource(
        R.string.review_low_more,
        ListFormatter.getInstance(locale).format(each),
        ENOUGH_WEEKLY_SETS,
    )
}

@Composable
private fun CheckRow(
    title: String,
    text: String,
    isFine: Boolean = true,
) = Row(
    modifier = Modifier.padding(vertical = Spacing.s).semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
) {
    val colors = ZorliftTheme.colors
    Box(
        modifier = Modifier.size(28.dp).background(if (isFine) colors.acc else colors.food, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (isFine) {
            Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = colors.on)
        } else {
            Text("!", fontWeight = FontWeight.Bold, modifier = Modifier.clearAndSetSemantics {})
        }
    }
    Column(Modifier.weight(1f)) {
        Text(title, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
        Text(text, color = colors.mut)
    }
}

@Composable
private fun Timing(
    timing: PlanTiming,
    viewModel: PlanBuilderViewModel,
) {
    if (timing.canMoveStart) Start(timing, viewModel::startOn)
    SectionTitle(stringResource(R.string.review_keep_going))
    Choices {
        ZorliftChip(
            text = stringResource(R.string.review_until_changed),
            selected = timing.weeks == null,
            onClick = { viewModel.keepGoing(null) },
        )
        ZorliftChip(
            text = pluralStringResource(R.plurals.review_weeks, timing.offeredFromNow, timing.offeredFromNow),
            selected = timing.weeks != null,
            onClick = { viewModel.keepGoing(timing.offeredWeeks) },
        )
    }
    timing.lastDay?.let {
        Note(stringResource(R.string.review_last_day, it.format("EEEEdMMMM", currentLocale())))
    }
    timing.ends?.let { Note(stringResource(R.string.review_ends_other, it)) }
    timing.replaces?.let { Note(stringResource(R.string.review_replaces, it)) }
    Note(stringResource(R.string.review_past_stays))
}

@Composable
private fun Start(
    timing: PlanTiming,
    onStart: (LocalDate) -> Unit,
) {
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    val today = timing.today
    val nextMonday = timing.nextMonday
    val isOtherDay = timing.startsOn != today && timing.startsOn != nextMonday
    SectionTitle(stringResource(R.string.review_start))
    Choices {
        ZorliftChip(
            text = stringResource(R.string.planner_today),
            selected = timing.startsOn == today,
            onClick = { onStart(today) },
        )
        nextMonday?.let {
            ZorliftChip(it.dayName(TextStyle.FULL), selected = timing.startsOn == it, onClick = { onStart(it) })
        }
        ZorliftChip(
            text =
                if (isOtherDay) {
                    timing.startsOn.format("dMMMM", currentLocale())
                } else {
                    stringResource(R.string.review_pick_date)
                },
            selected = isOtherDay,
            onClick = { isChoosing = true },
        )
    }
    if (isChoosing) {
        ChooseDay(timing.startsOn, today..today.plusYears(1), onStart, onClose = { isChoosing = false })
    }
}

@Composable
private fun Choices(content: @Composable () -> Unit) =
    FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) { content() }

@Composable
private fun Note(text: String) =
    Text(text, color = ZorliftTheme.colors.mut, modifier = Modifier.padding(top = Spacing.xs))
