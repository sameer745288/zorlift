package io.github.sameer745288.zorlift.history

import android.icu.text.DateIntervalFormat
import android.icu.util.DateInterval
import android.icu.util.TimeZone
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.WorkoutWeek
import io.github.sameer745288.zorlift.domain.training.weekStart
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    onWorkout: (id: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        LazyColumn(
            modifier =
                Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                ),
            contentPadding =
                PaddingValues(
                    start = Spacing.screenEdge,
                    end = Spacing.screenEdge,
                    bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding() + Spacing.xxl,
                ),
        ) {
            item(key = "heading") {
                BackButton(onBack)
                Text(
                    text = stringResource(R.string.history_title),
                    style = ZorliftType.title,
                    modifier = Modifier.semantics { heading() },
                )
            }
            state?.let { state ->
                if (state.weeks.isEmpty()) {
                    item(key = "nothing") { NoWorkouts() }
                } else {
                    item(key = "month") {
                        Text(
                            text = thisMonth(state.thisMonth, state.today),
                            style = ZorliftType.sub,
                            color = ZorliftTheme.colors.mut,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(state.weeks, key = { it.monday.toString() }) { Week(it, state.today, onWorkout) }
                }
            }
        }
    }
}

@Composable
private fun NoWorkouts() =
    ZorliftCard(Modifier.fillMaxWidth().padding(top = Spacing.xl)) {
        Text(stringResource(R.string.history_nothing), style = ZorliftType.card)
        Text(
            text = stringResource(R.string.history_nothing_text),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = 4.dp),
        )
    }

@Composable
private fun Week(
    week: WorkoutWeek,
    today: LocalDate,
    onWorkout: (id: String) -> Unit,
) = Column(Modifier.padding(top = Spacing.xxl), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text =
                if (week.monday ==
                    today.weekStart()
                ) {
                    stringResource(R.string.history_this_week)
                } else {
                    week.dates(today)
                },
            style = ZorliftType.section,
        )
        Text(
            text = pluralStringResource(R.plurals.history_done, week.workouts.size, week.workouts.size),
            color = ZorliftTheme.colors.mut,
        )
    }
    Surface(
        shape = RoundedCornerShape(Radius.cardLarge),
        color = ZorliftTheme.colors.card,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 6.dp)) {
            week.workouts.forEachIndexed { index, workout ->
                if (index > 0) {
                    HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
                }
                WorkoutRow(workout, onClick = { onWorkout(workout.id) })
            }
        }
    }
}

@Composable
private fun WorkoutRow(
    workout: FinishedWorkout,
    onClick: () -> Unit,
) = Row(
    modifier =
        Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.xl, vertical = 9.dp),
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    verticalAlignment = Alignment.CenterVertically,
) {
    DateBadge(workout.date)
    Column(Modifier.weight(1f)) {
        Text(workout.routineName, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
        Text(
            text =
                stringResource(
                    R.string.history_minutes_and_sets,
                    workout.minutes,
                    pluralStringResource(R.plurals.sets, workout.sets, workout.sets),
                ),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
    Icon(painterResource(R.drawable.ic_forward), contentDescription = null, tint = ZorliftTheme.colors.mut)
}

@Composable
private fun DateBadge(date: LocalDate) {
    val locale = currentLocale()
    val spoken = date.format("EEEEdMMMM", locale)
    Column(
        modifier =
            Modifier
                .background(ZorliftTheme.colors.surf, RoundedCornerShape(Radius.card))
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .padding(horizontal = 6.dp)
                .clearAndSetSemantics { contentDescription = spoken },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(date.dayOfMonth.toString(), style = ZorliftType.section.copy(lineHeight = ZorliftType.section.fontSize))
        Text(
            text = date.format(DateTimeFormatter.ofPattern("LLL", locale)),
            style = ZorliftType.label.copy(lineHeight = ZorliftType.label.fontSize),
            color = ZorliftTheme.colors.mut,
            fontWeight = FontWeight.Normal,
        )
    }
}

@Composable
private fun thisMonth(
    count: Int,
    today: LocalDate,
): String {
    val month = today.format(DateTimeFormatter.ofPattern("LLLL", currentLocale()))
    return if (count == 0) {
        stringResource(R.string.history_none_this_month, month)
    } else {
        pluralStringResource(R.plurals.history_this_month, count, count, month)
    }
}

/** For example "14 – 20 December", in the order the user's language has. */
@Composable
private fun WorkoutWeek.dates(today: LocalDate): String {
    val parts = if (monday.year == today.year && sunday.year == today.year) "dMMMM" else "dMMMMyyyy"
    val format = DateIntervalFormat.getInstance(parts, currentLocale())
    format.timeZone = TimeZone.GMT_ZONE
    return format.format(DateInterval(monday.utcMillis(), sunday.utcMillis()))
}

private fun LocalDate.utcMillis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun LocalDate.format(
    parts: String,
    locale: Locale,
): String = format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, parts), locale))

@Composable
internal fun currentLocale(): Locale = LocalConfiguration.current.locales[0]
