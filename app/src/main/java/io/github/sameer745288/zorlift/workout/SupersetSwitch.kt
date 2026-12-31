package io.github.sameer745288.zorlift.workout

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.designsystem.spoken
import io.github.sameer745288.zorlift.designsystem.spokenOnChange

/** Shows both exercises of a superset and whose turn it is. */
@Composable
internal fun SupersetSwitch(
    exercises: List<SupersetExercise>,
    onChoose: (id: String) -> Unit,
    modifier: Modifier = Modifier,
) = Surface(
    shape = RoundedCornerShape(Radius.cardLarge),
    color = ZorliftTheme.colors.water,
    contentColor = ZorliftTheme.colors.ink,
    modifier = modifier.fillMaxWidth(),
) {
    // Large text needs the whole width for each name.
    if (isTight()) {
        Column(Modifier.padding(4.dp).selectableGroup()) {
            exercises.forEach { Choice(it, onChoose, Modifier.fillMaxWidth()) }
        }
    } else {
        Row(Modifier.padding(4.dp).height(IntrinsicSize.Max).selectableGroup()) {
            exercises.forEach { Choice(it, onChoose, Modifier.weight(1f).fillMaxHeight()) }
        }
    }
}

@Composable
private fun Choice(
    exercise: SupersetExercise,
    onChoose: (id: String) -> Unit,
    modifier: Modifier,
) {
    val colors = ZorliftTheme.colors
    val shape = RoundedCornerShape(Radius.card)
    Surface(
        shape = shape,
        color = if (exercise.isShown) colors.card else Color.Transparent,
        contentColor = colors.ink,
        modifier =
            modifier.clip(shape).selectable(
                selected = exercise.isShown,
                enabled = !exercise.isDone,
                role = Role.Tab,
                onClick = { onChoose(exercise.id) },
            ),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 9.dp)) {
            Text(exercise.name, fontWeight = FontWeight.SemiBold)
            Text(
                text =
                    pluralStringResource(
                        R.plurals.superset_progress,
                        exercise.plannedSets,
                        exercise.sets,
                        exercise.plannedSets,
                    ),
                style = ZorliftType.label,
                color = if (exercise.isShown) colors.mut else colors.ink,
            )
        }
    }
}

/** One line above the button, so that nobody waits for a rest that does not come. */
@Composable
internal fun WhatFollows(superset: SupersetState) {
    val rest = superset.restSeconds
    val text =
        when {
            superset.next != null -> stringResource(R.string.superset_next, superset.next)
            rest != null -> stringResource(R.string.superset_then_rest, clock(rest))
            else -> return
        }
    val spoken =
        if (superset.next == null && rest != null) {
            stringResource(R.string.superset_then_rest, spokenDuration(rest))
        } else {
            null
        }
    Text(
        text = text,
        color = ZorliftTheme.colors.mut,
        textAlign = TextAlign.Center,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(bottom = Spacing.xs / 4)
                .spokenOnChange()
                .spoken(spoken),
    )
}
