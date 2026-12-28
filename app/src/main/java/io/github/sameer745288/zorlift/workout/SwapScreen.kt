package io.github.sameer745288.zorlift.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.exercise.icon
import io.github.sameer745288.zorlift.exercise.label
import io.github.sameer745288.zorlift.exercise.muscleNames
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.weightText

/** Offers other exercises for the same main muscle, for when a bench is taken. */
@Composable
fun SwapScreen(
    id: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SwapViewModel =
        hiltViewModel<SwapViewModel, SwapViewModel.Factory>(creationCallback = { it.create(id) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        LaunchedEffect(current.isDone) { if (current.isDone) onClose() }
        // Nothing to show while it closes, because the workout is gone.
        if (current.choices.isEmpty()) return@Surface
        EditorPage(
            onBack = onClose,
            action = {},
            button = {
                if (current.saveFailed) {
                    ZorliftCard(
                        color = ZorliftTheme.colors.food,
                        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
                    ) { Text(stringResource(R.string.swap_failed)) }
                }
                StrongButton(
                    text = stringResource(R.string.swap_confirm),
                    onClick = viewModel::swap,
                    large = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        ) {
            Text(
                text = stringResource(R.string.swap_title, current.exerciseName),
                style = ZorliftType.title,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.swap_intro),
                style = ZorliftType.sub,
                color = ZorliftTheme.colors.mut,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (current.equipments.size > 1) {
                EquipmentChips(current.equipments, current.equipment, viewModel::filter)
            }
            Column(
                modifier = Modifier.padding(top = Spacing.l).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                current.shown.forEach { choice ->
                    val exerciseId = choice.option.exercise.id
                    ChoiceCard(choice, exerciseId == current.chosenId, onClick = { viewModel.choose(exerciseId) })
                }
            }
            HowLong(current, viewModel::changeRoutine)
        }
    }
}

@Composable
private fun EquipmentChips(
    equipments: List<EquipmentGroup>,
    selected: EquipmentGroup?,
    onSelect: (EquipmentGroup?) -> Unit,
) = FlowRow(
    modifier = Modifier.padding(top = Spacing.l).selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    ZorliftChip(stringResource(R.string.swap_any), selected == null, onClick = { onSelect(null) })
    equipments.forEach { ZorliftChip(stringResource(it.label), selected == it, onClick = { onSelect(it) }) }
}

@Composable
private fun ChoiceCard(
    choice: SwapChoice,
    isChosen: Boolean,
    onClick: () -> Unit,
) {
    val colors = ZorliftTheme.colors
    val shape = RoundedCornerShape(Radius.cardLarge)
    val exercise = choice.option.exercise
    Surface(
        shape = shape,
        color = if (isChosen) colors.acc else colors.card,
        contentColor = if (isChosen) colors.on else colors.ink,
        modifier = Modifier.clip(shape).selectable(isChosen, role = Role.RadioButton, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = Spacing.m),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Lime looks the same in light and dark, so the circle on it does too.
            val circle = if (isChosen) Color.White.copy(alpha = 0.5f) else colors.surf
            Box(Modifier.size(48.dp).background(circle, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(exercise.equipment.icon), contentDescription = null, Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(exercise.name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
                Text(choice.option.reason ?: exercise.muscleNames())
                choice.lastWeightGrams?.let { grams ->
                    val text = if (exercise.perHand) R.string.swap_last_time_per_hand else R.string.swap_last_time
                    Text(stringResource(text, weightText(grams)), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun HowLong(
    state: SwapState,
    onChangeRoutine: (Boolean) -> Unit,
) = Column(Modifier.padding(vertical = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
    val inRoutine = state.inRoutine
    if (inRoutine != null) {
        Text(
            text = stringResource(R.string.swap_how_long),
            style = ZorliftType.sub,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() },
        )
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            ZorliftChip(
                text = stringResource(R.string.swap_today),
                selected = !state.changesRoutine,
                onClick = { onChangeRoutine(false) },
            )
            ZorliftChip(
                text = stringResource(R.string.swap_from_now_on),
                selected = state.changesRoutine,
                onClick = { onChangeRoutine(true) },
            )
        }
        Text(
            text =
                if (state.changesRoutine) {
                    stringResource(R.string.swap_note_routine, inRoutine.routineName, inRoutine.exerciseName)
                } else {
                    stringResource(R.string.swap_note_today, inRoutine.exerciseName)
                },
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    if (state.loggedSets > 0) {
        Text(
            text =
                pluralStringResource(
                    R.plurals.swap_note_logged,
                    state.loggedSets,
                    state.loggedSets,
                    state.exerciseName,
                ),
            color = ZorliftTheme.colors.mut,
        )
    }
}
