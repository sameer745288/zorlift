package io.github.sameer745288.zorlift.equipment

import androidx.annotation.DrawableRes
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.settings.TrainingTime
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.exercise.ChoiceRing
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.welcome.FirstStep
import io.github.sameer745288.zorlift.welcome.FirstStepDots

@Composable
fun EquipmentScreen(
    /** Then a plan can come next. */
    isFirstStart: Boolean,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onPlan: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EquipmentViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        LaunchedEffect(current.isDone) {
            if (current.isDone) {
                viewModel.leave()
                if (current.wantsPlan) onPlan() else onSaved()
            }
        }
        EditorPage(
            onBack = onBack,
            action = { if (isFirstStart) FirstStepDots(FirstStep.EQUIPMENT) },
            button = {
                if (current.saveFailed) {
                    ZorliftCard(
                        color = ZorliftTheme.colors.food,
                        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
                    ) { Text(stringResource(R.string.past_not_saved)) }
                }
                StrongButton(
                    text = stringResource(if (isFirstStart) current.planButton else R.string.equipment_save),
                    onClick = { viewModel.save(wantsPlan = isFirstStart) },
                    large = true,
                    enabled = if (isFirstStart) current.canBuildPlan else current.canSave,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isFirstStart) {
                    PlainButton(
                        text = stringResource(R.string.equipment_without_plan),
                        onClick = { viewModel.save() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
        ) {
            Text(
                text = stringResource(R.string.equipment_title),
                style = ZorliftType.title,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.equipment_text),
                style = ZorliftType.sub,
                color = ZorliftTheme.colors.mut,
                modifier = Modifier.padding(top = 6.dp, bottom = Spacing.l),
            )
            Choices(current, viewModel::chooseNothing, viewModel::toggleFullGym, viewModel::toggle)
            Amounts(
                title = stringResource(R.string.equipment_days),
                amounts = TrainingTime.DaysAWeek,
                chosen = current.time.daysAWeek,
                text = { it.toString() },
                spoken = R.plurals.plan_days,
                onAmount = viewModel::chooseDays,
            )
            Amounts(
                title = stringResource(R.string.equipment_time),
                amounts = TrainingTime.Minutes,
                chosen = current.time.minutes,
                text = { stringResource(R.string.planner_minutes, it) },
                spoken = R.plurals.minutes,
                onAmount = viewModel::chooseMinutes,
                modifier = Modifier.padding(bottom = Spacing.l),
            )
        }
    }
}

/** Says what a plan still needs to know, one thing at a time. */
private val EquipmentState.planButton: Int
    @StringRes get() =
        when {
            owned == null -> R.string.equipment_needs_equipment
            time.daysAWeek == null -> R.string.equipment_needs_days
            time.minutes == null -> R.string.equipment_needs_time
            else -> R.string.equipment_build_plan
        }

@Composable
private fun Amounts(
    title: String,
    amounts: Iterable<Int>,
    chosen: Int?,
    text: @Composable (Int) -> String,
    /** With the word for it, because a number alone says little without the title. */
    @PluralsRes spoken: Int,
    onAmount: (Int) -> Unit,
    modifier: Modifier = Modifier,
) = Column(modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
    Text(title, style = ZorliftType.section, modifier = Modifier.semantics { heading() })
    FlowRow(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        amounts.forEach { amount ->
            val description = pluralStringResource(spoken, amount, amount)
            ZorliftChip(
                text = text(amount),
                selected = amount == chosen,
                onClick = { onAmount(amount) },
                modifier = Modifier.semantics { contentDescription = description },
            )
        }
    }
}

@Composable
private fun Choices(
    state: EquipmentState,
    onNothing: () -> Unit,
    onFullGym: () -> Unit,
    onItem: (Equipment) -> Unit,
) = BoxWithConstraints {
    // As many as fit without breaking a word.
    val columns = (maxWidth / (112.dp * LocalDensity.current.fontScale)).toInt().coerceIn(1, 3)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val nothing: @Composable (Modifier) -> Unit = {
            WideTile(
                text = stringResource(R.string.equipment_none),
                icon = R.drawable.ic_equipment_no_equipment,
                isChosen = state.owned?.isEmpty() == true,
                onClick = onNothing,
                modifier = it,
            )
        }
        val fullGym: @Composable (Modifier) -> Unit = {
            WideTile(
                text = stringResource(R.string.equipment_full_gym),
                icon = R.drawable.ic_equipment_all,
                isChosen = state.hasFullGym,
                onClick = onFullGym,
                modifier = it,
            )
        }
        if (columns == 3) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                nothing(Modifier.weight(1.25f))
                fullGym(Modifier.weight(1f))
            }
        } else {
            nothing(Modifier.fillMaxWidth())
            fullGym(Modifier.fillMaxWidth())
        }
        Equipment.entries.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { Tile(it, it in state.owned.orEmpty(), onClick = { onItem(it) }, Modifier.weight(1f)) }
                // Keeps the last ones as wide as the others.
                repeat(columns - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun WideTile(
    text: String,
    @DrawableRes icon: Int,
    isChosen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) = Row(
    modifier =
        modifier
            .choice(isChosen, ZorliftTheme.colors.food, onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 14.dp, vertical = Spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(painterResource(icon), contentDescription = null, Modifier.size(26.dp))
    Text(text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
    ChoiceRing(isChosen, size = 26.dp)
}

@Composable
private fun Tile(
    item: Equipment,
    isChosen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) = Column(
    modifier =
        modifier
            .choice(isChosen, ZorliftTheme.colors.card, onClick)
            .heightIn(min = 88.dp)
            .padding(start = 15.dp, end = 13.dp, top = 13.dp, bottom = 13.dp),
    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Icon(painterResource(item.icon), contentDescription = null, Modifier.size(30.dp))
        ChoiceRing(isChosen, size = 26.dp)
    }
    Text(stringResource(item.label), fontWeight = FontWeight.SemiBold)
}

private fun Modifier.choice(
    isChosen: Boolean,
    color: Color,
    onClick: () -> Unit,
) = clip(RoundedCornerShape(26.dp))
    .background(color)
    .toggleable(isChosen, role = Role.Checkbox) { onClick() }
