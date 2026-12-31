package io.github.sameer745288.zorlift.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.history.currentLocale
import io.github.sameer745288.zorlift.history.format
import java.time.DayOfWeek
import java.time.format.TextStyle

private const val DAYS_IN_WEEK = 7

/** Trained days are filled and planned days are outlined, so that they differ without colour too. */
@Composable
internal fun MonthCalendar(state: PlannerState.Month) {
    Surface(
        shape = RoundedCornerShape(Radius.cardLarge),
        color = ZorliftTheme.colors.card,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = Spacing.m, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            WeekdayNames()
            // The first week starts with empty places.
            val places =
                List(
                    state.days
                        .first()
                        .date.dayOfWeek.ordinal,
                ) { null } + state.days
            places.chunked(DAYS_IN_WEEK).forEach { week ->
                Row(Modifier.fillMaxWidth()) {
                    repeat(DAYS_IN_WEEK) { index ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            week.getOrNull(index)?.let { DayCircle(it, isToday = it.date == state.today) }
                        }
                    }
                }
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
        Sign(stringResource(R.string.planner_trained), Modifier.background(ZorliftTheme.colors.acc, CircleShape))
        Sign(stringResource(R.string.planner_planned), Modifier.border(1.5.dp, ZorliftTheme.colors.mut, CircleShape))
    }
}

/** Every day says its own name to a screen reader, so these are only for the eye. */
@Composable
private fun WeekdayNames() =
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        // Seven short names do not fit next to each other in large text.
        val style = if (isTight()) TextStyle.NARROW else TextStyle.SHORT
        val locale = currentLocale()
        DayOfWeek.entries.forEach {
            Text(
                text = it.getDisplayName(style, locale),
                style = ZorliftType.label,
                fontWeight = FontWeight.Normal,
                color = ZorliftTheme.colors.mut,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }

@Composable
private fun DayCircle(
    day: MonthDay,
    isToday: Boolean,
) {
    val colors = ZorliftTheme.colors
    val isTrained = day.kind == MonthDay.Kind.TRAINED
    val isPlanned = day.kind == MonthDay.Kind.PLANNED
    val fill = if (isTrained) Modifier.background(colors.acc, CircleShape) else Modifier
    val ring =
        when {
            isToday -> Modifier.border(2.5.dp, colors.hi, CircleShape)
            isPlanned -> Modifier.border(1.5.dp, colors.mut, CircleShape)
            else -> Modifier
        }
    val spoken =
        listOfNotNull(
            day.date.format("dMMMM", currentLocale()),
            if (isToday) stringResource(R.string.planner_today) else null,
            if (isTrained) stringResource(R.string.planner_trained) else null,
            if (isPlanned) stringResource(R.string.planner_planned) else null,
        ).joinToString()
    Box(
        modifier =
            Modifier
                .size(44.dp)
                .then(ring)
                // In the dark theme both are lime, so a gap keeps the ring of today visible.
                .then(if (isToday) Modifier.padding(5.dp) else Modifier)
                .then(fill)
                .clearAndSetSemantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        // Seven circles fill the width, so the numbers can only grow as far as the circles allow.
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.5f)),
        ) {
            Text(
                text = day.date.dayOfMonth.toString(),
                style = ZorliftType.sub,
                fontWeight = if (isTrained || isToday) FontWeight.SemiBold else FontWeight.Normal,
                color =
                    when {
                        isTrained -> colors.on
                        isToday || isPlanned -> colors.ink
                        else -> colors.mut
                    },
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun Sign(
    text: String,
    look: Modifier,
) = Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
    Spacer(Modifier.size(16.dp).then(look))
    Text(text, color = ZorliftTheme.colors.mut)
}

@Composable
internal fun ComingUp(workouts: List<ComingWorkout>) {
    Text(
        text = stringResource(R.string.planner_coming_up),
        style = ZorliftType.section,
        modifier = Modifier.padding(top = Spacing.s).semantics { heading() },
    )
    Surface(shape = RoundedCornerShape(Radius.cardLarge), color = ZorliftTheme.colors.card) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 6.dp)) {
            workouts.forEachIndexed { index, workout ->
                if (index > 0) HorizontalDivider(color = ZorliftTheme.colors.line)
                ComingRow(workout)
            }
        }
    }
}

@Composable
private fun ComingRow(workout: ComingWorkout) {
    val fontScale = LocalDensity.current.fontScale
    val isLarge = fontScale > 1.3f
    val colors = ZorliftTheme.colors
    val date = workout.date.format("dMMMM", currentLocale())
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 47.dp)
                .padding(vertical = Spacing.xs)
                .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = workout.date.dayName(TextStyle.SHORT),
            color = colors.mut,
            modifier = Modifier.widthIn(min = 48.dp * fontScale.coerceAtLeast(1f)),
        )
        Column(Modifier.weight(1f)) {
            Text(workout.name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
            if (isLarge) Text(date, color = colors.mut)
        }
        if (!isLarge) Text(date, color = colors.mut, modifier = Modifier.padding(start = Spacing.s))
    }
}
