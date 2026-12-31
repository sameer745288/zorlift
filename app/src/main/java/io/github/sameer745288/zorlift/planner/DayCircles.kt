package io.github.sameer745288.zorlift.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.exercise.label
import io.github.sameer745288.zorlift.history.currentLocale
import java.time.DayOfWeek
import java.time.format.TextStyle

/** The week as seven circles. With [onDay] they can be tapped, and [selected] has a ring. */
@Composable
internal fun DayCircles(
    days: Map<DayOfWeek, Routine?>,
    modifier: Modifier = Modifier,
    selected: DayOfWeek? = null,
    onDay: ((DayOfWeek) -> Unit)? = null,
) = Row(modifier.fillMaxWidth().then(if (onDay == null) Modifier else Modifier.selectableGroup())) {
    val locale = currentLocale()
    val rest = stringResource(R.string.planner_rest)
    // Seven circles fill the width, so what is in them can not grow. The names are below in full size.
    val density = LocalDensity.current
    val isLarge = density.fontScale > 1.3f
    days.forEach { (day, routine) ->
        val spoken = "${day.getDisplayName(TextStyle.FULL, locale)}, ${routine?.name ?: rest}"
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .then(
                        if (onDay == null) {
                            Modifier
                        } else {
                            Modifier.selectable(day == selected, role = Role.Tab, onClick = { onDay(day) })
                        },
                    ).semantics(mergeDescendants = true) { contentDescription = spoken },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1f)),
            ) { DayCircle(routine, isSelected = day == selected) }
            Text(
                text = day.getDisplayName(if (isLarge) TextStyle.NARROW else TextStyle.SHORT, locale),
                style = ZorliftType.label,
                fontWeight = if (day == selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (onDay == null) ZorliftTheme.colors.mut else ZorliftTheme.colors.ink,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun DayCircle(
    routine: Routine?,
    isSelected: Boolean,
) {
    val colors = ZorliftTheme.colors
    Box(
        modifier =
            Modifier
                .widthIn(max = 56.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .then(if (isSelected) Modifier.border(3.dp, colors.hi, CircleShape) else Modifier)
                .padding(5.dp)
                .background(if (routine == null) colors.surf else colors.acc, CircleShape)
                .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            // "Push A" and "Push B" are both "Push" here. The full name is in the card of the day.
            text = routine?.name?.trim()?.substringBefore(' ') ?: "–",
            style = ZorliftType.label,
            fontWeight = FontWeight.SemiBold,
            color = if (routine == null) colors.mut else colors.on,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            // "Upper" is a little too wide for the circle of a narrow phone.
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = ZorliftType.label.fontSize),
            modifier = Modifier.padding(horizontal = 1.dp),
        )
    }
}
