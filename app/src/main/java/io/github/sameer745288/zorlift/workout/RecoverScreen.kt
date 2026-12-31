package io.github.sameer745288.zorlift.workout

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PageHeading
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.training.LiveWorkout
import io.github.sameer745288.zorlift.weightText

/** Asks what to do with a workout that was left open. */
@Composable
fun RecoverScreen(
    wasClosed: Boolean,
    onContinue: () -> Unit,
    onFinish: () -> Unit,
    onNoWorkout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecoverViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        when (val current = state) {
            RecoverState.Loading -> {}

            RecoverState.NothingOpen -> {
                LaunchedEffect(Unit) { onNoWorkout() }
            }

            is RecoverState.Open -> {
                Question(
                    state = current,
                    wasClosed = wasClosed,
                    onContinue = onContinue,
                    onFinish = if (current.workout.loggedSets == 0) viewModel::discard else onFinish,
                )
            }
        }
    }
}

@Composable
private fun Question(
    state: RecoverState.Open,
    wasClosed: Boolean,
    onContinue: () -> Unit,
    onFinish: () -> Unit,
) = Column(Modifier.safeDrawingPadding().padding(horizontal = Spacing.screenEdge)) {
    val workout = state.workout
    Column(
        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Box(
            modifier =
                Modifier
                    .padding(
                        top = Spacing.xxl,
                    ).size(148.dp)
                    .background(ZorliftTheme.colors.acc, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_clock),
                contentDescription = null,
                tint = ZorliftTheme.colors.on,
                modifier = Modifier.size(74.dp),
            )
        }
        PageHeading(
            text = stringResource(R.string.recover_title),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 32.dp),
        )
        Text(
            text = explanation(state, wasClosed),
            style = ZorliftType.sub,
            color = ZorliftTheme.colors.mut,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.m).widthIn(max = 320.dp),
        )
        Progress(workout, Modifier.padding(vertical = 26.dp))
    }
    val goOn = stringResource(R.string.recover_continue, workout.routineName)
    val finish = stringResource(R.string.recover_finish)
    // The better choice comes first.
    Column(Modifier.padding(bottom = Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        if (state.isForgotten) {
            StrongButton(finish, onFinish, Modifier.fillMaxWidth(), large = true)
            PlainButton(goOn, onContinue, Modifier.fillMaxWidth())
        } else {
            StrongButton(goOn, onContinue, Modifier.fillMaxWidth(), large = true)
            PlainButton(finish, onFinish, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun explanation(
    state: RecoverState.Open,
    wasClosed: Boolean,
): String {
    val workout = state.workout
    val day = if (state.isToday) 0 else DateUtils.FORMAT_SHOW_DATE
    val time =
        DateUtils.formatDateTime(
            LocalContext.current,
            state.closedAt.toInstant().toEpochMilli(),
            DateUtils.FORMAT_SHOW_TIME or day,
        )
    val what =
        if (wasClosed) {
            stringResource(R.string.recover_closed, workout.routineName, time)
        } else {
            stringResource(R.string.recover_open, workout.routineName)
        }
    val sets = workout.loggedSets
    val safe =
        if (sets ==
            0
        ) {
            stringResource(R.string.recover_nothing)
        } else {
            pluralStringResource(R.plurals.recover_safe, sets, sets)
        }
    return "$what $safe"
}

@Composable
private fun Progress(
    workout: LiveWorkout,
    modifier: Modifier,
) = Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(Radius.cardLarge),
    color = ZorliftTheme.colors.card,
) {
    Column(Modifier.padding(horizontal = Spacing.xl, vertical = 6.dp)) {
        workout.exercises.forEachIndexed { index, exercise ->
            if (index > 0) HorizontalDivider(color = ZorliftTheme.colors.line)
            Row(
                modifier =
                    Modifier
                        .heightIn(
                            min = 47.dp,
                        ).padding(vertical = 4.dp)
                        .semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = progress(exercise.workingSets, exercise.plannedSets),
                    color = ZorliftTheme.colors.mut,
                    modifier = Modifier.widthIn(min = 40.dp),
                )
                Text(
                    text = exercise.name,
                    style = ZorliftType.sub,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                val weight = exercise.logged.lastOrNull()?.weightGrams
                val note =
                    when {
                        exercise.id == workout.current?.id -> stringResource(R.string.recover_next)
                        weight != null -> weightText(weight)
                        else -> ""
                    }
                Text(note, color = ZorliftTheme.colors.mut)
            }
        }
    }
}

@Composable
private fun progress(
    sets: Int,
    planned: Int?,
): String =
    if (planned == null) {
        pluralStringResource(R.plurals.sets, sets, sets)
    } else {
        stringResource(R.string.recover_progress, sets, planned)
    }
