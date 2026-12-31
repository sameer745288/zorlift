package io.github.sameer745288.zorlift.workout

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.DarkStatusBarIcons
import io.github.sameer745288.zorlift.LocalUnits
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PageName
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.TiltedDumbbell
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.designsystem.spoken
import io.github.sameer745288.zorlift.domain.training.ExerciseTotal
import io.github.sameer745288.zorlift.domain.training.NextStep
import io.github.sameer745288.zorlift.domain.training.StepAnswer
import io.github.sameer745288.zorlift.domain.training.WorkoutSummary
import io.github.sameer745288.zorlift.symbol
import io.github.sameer745288.zorlift.weightText
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** What was done today. The workout stays open until it is saved here, so going back continues it. */
@Composable
fun FinishedScreen(
    onDone: () -> Unit,
    onExercise: (id: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FinishedViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    DarkStatusBarIcons()
    Surface(modifier.fillMaxSize()) {
        state.summary?.let { Summary(it, state, onExercise, viewModel::save) }
    }
}

@Composable
private fun Summary(
    summary: WorkoutSummary,
    state: FinishedState,
    onExercise: (id: String) -> Unit,
    onSave: () -> Unit,
) = Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
    // Stays in place, so that nothing scrolls under the clock.
    Spacer(Modifier.fillMaxWidth().background(ZorliftTheme.colors.acc).windowInsetsTopHeight(WindowInsets.safeDrawing))
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        Header(summary, state.name)
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = Spacing.screenEdge, vertical = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.screenEdge),
        ) {
            Totals(summary)
            if (summary.withoutVolume.isNotEmpty()) {
                Text(
                    text =
                        stringResource(
                            R.string.finished_without_volume,
                            LocalUnits.current.weights.symbol(),
                            summary.withoutVolume.joinToString(),
                        ),
                    color = ZorliftTheme.colors.mut,
                )
            }
            val hasLast = summary.lastDate != null
            if (summary.reps.isNotEmpty()) {
                TotalsTable(stringResource(R.string.finished_reps), summary.reps, hasLast) { RepsRow(it, hasLast) }
            }
            if (summary.times.isNotEmpty()) {
                TotalsTable(stringResource(R.string.finished_time), summary.times, hasLast) { TimeRow(it, hasLast) }
            }
            val isOnlyOne = state.steps.size == 1 && summary.reps.size + summary.times.size > 1
            state.steps.forEach { step -> StepCard(step, isOnlyOne, onClick = { onExercise(step.exerciseId) }) }
        }
    }
    Column(
        modifier =
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = Spacing.screenEdge, vertical = Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        if (state.saveFailed) {
            ZorliftCard(
                color = ZorliftTheme.colors.food,
                modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
            ) { Text(stringResource(R.string.finished_not_saved)) }
        }
        StrongButton(stringResource(R.string.finished_save), onSave, Modifier.fillMaxWidth(), large = true)
    }
}

/** Only a suggestion. The user chooses on the page of the exercise, next to the numbers that it comes from. */
@Composable
private fun StepCard(
    step: NextStep,
    /** Others were done too, and stay as they are. */
    isOnlyOne: Boolean,
    onClick: () -> Unit,
) = ZorliftCard(Modifier.fillMaxWidth(), color = ZorliftTheme.colors.water) {
    Text(step.title(), style = ZorliftType.card, modifier = Modifier.semantics { heading() })
    val reached =
        if (step.sets == 1) {
            pluralStringResource(R.plurals.finished_step_one_set, step.repsMax, step.repsMax)
        } else {
            pluralStringResource(R.plurals.finished_step_all_sets, step.repsMax, step.repsMax, step.sets)
        }
    Text(
        text = if (isOnlyOne) stringResource(R.string.finished_step_only, reached) else reached,
        modifier = Modifier.padding(top = 4.dp),
    )
    Text(
        text = stringResource(if (step.answer == null) R.string.finished_step_why else R.string.finished_step_change),
        fontWeight = FontWeight.SemiBold,
        textDecoration = TextDecoration.Underline,
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp).wrapContentHeight(),
    )
}

@Composable
private fun NextStep.title(): String =
    when (val change = change) {
        is NextStep.Change.Weight -> {
            when (answer) {
                null -> stringResource(R.string.finished_step_ready, name, weightText(change.toGrams))
                StepAnswer.USED -> stringResource(R.string.finished_step_weight_used, name, weightText(change.toGrams))
                StepAnswer.STAYED -> stringResource(R.string.finished_step_stayed, name, weightText(weightGrams ?: 0))
            }
        }

        is NextStep.Change.Sets -> {
            val count = setsAfter(answer ?: StepAnswer.USED)
            val sets = pluralStringResource(R.plurals.sets, count, count)
            when (answer) {
                null -> stringResource(R.string.finished_step_ready, name, sets)
                StepAnswer.USED -> stringResource(R.string.finished_step_sets_used, name, sets)
                StepAnswer.STAYED -> stringResource(R.string.finished_step_stayed, name, sets)
            }
        }
    }

@Composable
private fun Header(
    summary: WorkoutSummary,
    name: String?,
) {
    // Large text needs the whole width.
    val largeText = isTight()
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 226.dp)
            .clip(RoundedCornerShape(bottomStart = 48.dp, bottomEnd = 48.dp))
            .background(ZorliftTheme.colors.acc),
    ) {
        if (!largeText) TiltedDumbbell(Modifier.align(Alignment.BottomEnd).offset(x = 34.dp, y = 20.dp))
        Column(
            Modifier
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
                ).padding(start = 24.dp, end = 24.dp, top = Spacing.l, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            val color = ZorliftTheme.colors.on
            Text(summary.date.format("EEEEdMMMM"), style = ZorliftType.sub, color = color)
            val title =
                name?.let { stringResource(R.string.finished_title_name, it) }
                    ?: stringResource(R.string.finished_title)
            PageName(title)
            Text(
                text = title,
                style = ZorliftType.bigNumber,
                color = color,
                modifier = Modifier.semantics { heading() },
            )
            val more = summary.moreReps
            val lastDate = summary.lastDate
            if (more != null && lastDate != null) {
                Text(
                    text =
                        pluralStringResource(
                            R.plurals.finished_more_reps,
                            more,
                            more,
                            lastTime(lastDate, summary.date),
                        ),
                    color = color,
                    modifier = if (largeText) Modifier else Modifier.widthIn(max = 210.dp),
                )
            }
        }
    }
}

@Composable
private fun Totals(summary: WorkoutSummary) =
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        Total(summary.minutes.toLong(), pluralStringResource(R.plurals.finished_minutes, summary.minutes))
        Total(summary.sets.toLong(), pluralStringResource(R.plurals.finished_sets, summary.sets))
        if (summary.volumeGrams > 0) {
            val unit = LocalUnits.current.weights
            Total(
                unit.numberOf(summary.volumeGrams, decimals = 0).toLong(),
                stringResource(R.string.finished_lifted, unit.symbol()),
            )
        }
    }

@Composable
private fun Total(
    value: Long,
    unit: String,
) = Column(Modifier.semantics(mergeDescendants = true) {}) {
    val locale = LocalConfiguration.current.locales[0]
    Text(NumberFormat.getIntegerInstance(locale).format(value), style = ZorliftType.total)
    Text(unit, color = ZorliftTheme.colors.mut)
}

@Composable
private fun TotalsTable(
    title: String,
    exercises: List<ExerciseTotal>,
    hasLast: Boolean,
    row: @Composable (ExerciseTotal) -> Unit,
) = Surface(
    shape = RoundedCornerShape(Radius.cardLarge),
    color = ZorliftTheme.colors.card,
    modifier = Modifier.fillMaxWidth(),
) {
    Column(Modifier.padding(start = Spacing.xl, end = Spacing.xl, top = 16.dp, bottom = 6.dp)) {
        TableRow(Modifier.padding(bottom = Spacing.xs)) {
            NameCell(title, FontWeight.Medium)
            NumberCell(stringResource(R.string.finished_today))
            if (hasLast) NumberCell(stringResource(R.string.finished_last))
        }
        exercises.forEach { exercise ->
            HorizontalDivider(color = ZorliftTheme.colors.line)
            row(exercise)
        }
    }
}

@Composable
private fun RepsRow(
    exercise: ExerciseTotal,
    hasLast: Boolean,
) = ExerciseRow(
    exercise = exercise,
    hasLast = hasLast,
    today = pluralStringResource(R.plurals.finished_spoken_reps, exercise.today, exercise.name, exercise.today),
    last = exercise.last?.toString(),
    show = Int::toString,
)

@Composable
private fun TimeRow(
    exercise: ExerciseTotal,
    hasLast: Boolean,
) = ExerciseRow(
    exercise = exercise,
    hasLast = hasLast,
    today = stringResource(R.string.finished_spoken_time, exercise.name, spokenDuration(exercise.today)),
    last = exercise.last?.let { spokenDuration(it) },
    show = ::clock,
)

/** [today] and [last] are for a screen reader. */
@Composable
private fun ExerciseRow(
    exercise: ExerciseTotal,
    hasLast: Boolean,
    today: String,
    last: String?,
    show: (Int) -> String,
) {
    val spoken = if (last == null) today else stringResource(R.string.finished_spoken_last, today, last)
    val isMore = exercise.last?.let { exercise.today > it } ?: false
    TableRow(Modifier.padding(vertical = 11.dp).spoken(spoken)) {
        NameCell(exercise.name, FontWeight.SemiBold)
        NumberCell(show(exercise.today), isBold = isMore)
        if (hasLast) NumberCell(exercise.last?.let(show) ?: stringResource(R.string.table_nothing))
    }
}

@Composable
private fun TableRow(
    modifier: Modifier,
    cells: @Composable RowScope.() -> Unit,
) = Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, content = cells)

/** Large text gives the numbers more of the width, so that "Today" fits on one line. */
@Composable
private fun numberShare(): Float = if (isTight()) 0.3f else 0.22f

@Composable
private fun RowScope.NameCell(
    text: String,
    weight: FontWeight,
) = Text(text, Modifier.weight(1 - 2 * numberShare()), fontWeight = weight)

@Composable
private fun RowScope.NumberCell(
    text: String,
    isBold: Boolean = false,
) = Text(
    text = text,
    modifier = Modifier.weight(numberShare()),
    textAlign = TextAlign.End,
    fontWeight = if (isBold) FontWeight.SemiBold else FontWeight.Medium,
)

/** Finishes the sentence "You did 8 more reps than …", seen from the day of the workout. */
@Composable
private fun lastTime(
    last: LocalDate,
    date: LocalDate,
): String =
    when (ChronoUnit.DAYS.between(last, date)) {
        0L -> {
            stringResource(R.string.finished_last_time)
        }

        1L -> {
            stringResource(R.string.finished_day_before)
        }

        in 2L..7L -> {
            stringResource(R.string.finished_last_weekday, last.format(DateTimeFormatter.ofPattern("EEEE", locale())))
        }

        else -> {
            stringResource(
                R.string.finished_on_date,
                last.format(
                    if (last.year ==
                        date.year
                    ) {
                        "dMMMM"
                    } else {
                        "dMMMMyyyy"
                    },
                ),
            )
        }
    }

@Composable
private fun locale() = LocalConfiguration.current.locales[0]

/** Puts the parts in the order that the user's language expects. */
@Composable
private fun LocalDate.format(parts: String): String {
    val locale = locale()
    return format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, parts), locale))
}
