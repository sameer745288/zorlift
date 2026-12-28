package io.github.sameer745288.zorlift.goal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.settings.Experience
import io.github.sameer745288.zorlift.domain.settings.Goal
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.welcome.FirstStep
import io.github.sameer745288.zorlift.welcome.FirstStepDots

@Composable
fun GoalScreen(
    /** Then the user can go on without an answer. */
    isFirstStart: Boolean,
    onBack: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GoalViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        LaunchedEffect(current.isDone) {
            if (current.isDone) {
                viewModel.leave()
                onDone()
            }
        }
        EditorPage(
            onBack = onBack,
            action = { if (isFirstStart) FirstStepDots(FirstStep.GOAL) },
            button = {
                if (current.saveFailed) {
                    ZorliftCard(
                        color = ZorliftTheme.colors.food,
                        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
                    ) { Text(stringResource(R.string.past_not_saved)) }
                }
                StrongButton(
                    text = stringResource(if (isFirstStart) R.string.goal_next else R.string.equipment_save),
                    onClick = viewModel::save,
                    large = true,
                    enabled = isFirstStart || current.aim.goal != null,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        ) {
            Text(
                text = stringResource(R.string.goal_title),
                style = ZorliftType.title,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.goal_text),
                style = ZorliftType.sub,
                color = ZorliftTheme.colors.mut,
                modifier = Modifier.padding(top = 6.dp, bottom = 20.dp),
            )
            Column(Modifier.selectableGroup(), Arrangement.spacedBy(10.dp)) {
                Goal.entries.forEach { GoalCard(it, it == current.aim.goal, onClick = { viewModel.choose(it) }) }
            }
            Text(
                text = stringResource(R.string.experience_title),
                style = ZorliftType.section,
                modifier = Modifier.padding(top = 28.dp, bottom = Spacing.m).semantics { heading() },
            )
            FlowRow(
                modifier = Modifier.selectableGroup().padding(bottom = Spacing.l),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Experience.entries.forEach {
                    ZorliftChip(
                        text = stringResource(it.label),
                        selected = it == current.aim.experience,
                        onClick = { viewModel.choose(it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalCard(
    goal: Goal,
    isChosen: Boolean,
    onClick: () -> Unit,
) {
    val colors = ZorliftTheme.colors
    val textColor = if (isChosen) colors.on else colors.ink
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.card))
                .background(if (isChosen) colors.acc else colors.card)
                .selectable(isChosen, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 76.dp)
                .padding(horizontal = 22.dp, vertical = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(goal.label), style = ZorliftType.section, color = textColor)
            Text(stringResource(goal.text), color = textColor, modifier = Modifier.padding(top = 2.dp))
        }
        val ring =
            if (isChosen) {
                Modifier.border(
                    8.dp,
                    colors.on,
                    CircleShape,
                )
            } else {
                Modifier.border(2.dp, colors.mut, CircleShape)
            }
        Box(Modifier.size(24.dp).then(ring))
    }
}
