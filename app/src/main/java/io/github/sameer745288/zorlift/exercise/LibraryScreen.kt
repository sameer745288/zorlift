package io.github.sameer745288.zorlift.exercise

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Figure
import io.github.sameer745288.zorlift.designsystem.FigureCanvas
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.SmallCardButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.Exercise
import io.github.sameer745288.zorlift.domain.training.ExerciseSection
import io.github.sameer745288.zorlift.domain.training.MuscleGroup

@Composable
fun LibraryScreen(
    onBack: () -> Unit,
    onExercise: (String) -> Unit,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) = Surface(modifier.fillMaxSize()) {
    ExerciseList(viewModel, onExercise = onExercise) {
        BackButton(onBack, Modifier.padding(horizontal = Spacing.screenEdge))
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.library_title),
                style = ZorliftType.title,
                modifier = Modifier.semantics { heading() },
            )
            SmallCardButton(stringResource(R.string.library_create), onClick = onCreate)
        }
    }
}

/** The filters and the exercises. With [chosen] each row shows whether it is picked, instead of an arrow. */
@Composable
fun ExerciseList(
    viewModel: LibraryViewModel,
    onExercise: (String) -> Unit,
    modifier: Modifier = Modifier,
    chosen: Set<String>? = null,
    heading: @Composable () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ExerciseList(
        state = state,
        chosen = chosen,
        loadFigure = viewModel::figure,
        onEquipment = viewModel::choose,
        onMuscle = viewModel::choose,
        onTryAgain = viewModel::tryAgain,
        onExercise = onExercise,
        modifier = modifier,
        heading = heading,
    )
}

@Composable
private fun ExerciseList(
    state: LibraryState,
    chosen: Set<String>?,
    loadFigure: suspend (String) -> Figure,
    onEquipment: (EquipmentGroup?) -> Unit,
    onMuscle: (MuscleGroup?) -> Unit,
    onTryAgain: () -> Unit,
    onExercise: (String) -> Unit,
    modifier: Modifier,
    heading: @Composable () -> Unit,
) {
    // In the picker a bar with a button covers the space at the bottom.
    val bottom = if (chosen == null) WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding() else 0.dp
    LazyColumn(
        modifier =
            modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                ),
        contentPadding = PaddingValues(bottom = bottom + Spacing.xxl),
    ) {
        item(key = "heading") { Column { heading() } }
        when (val content = state.content) {
            LibraryContent.Loading -> {}

            LibraryContent.Failed -> {
                item(key = "failed") {
                    Notice(
                        text = stringResource(R.string.library_failed),
                        button = stringResource(R.string.try_again),
                        onClick = onTryAgain,
                    )
                }
            }

            is LibraryContent.Ready -> {
                item(key = "equipment") { EquipmentTiles(content.equipmentChoices, state.equipment, onEquipment) }
                item(key = "muscles") { MuscleChips(state.muscle, onMuscle) }
                if (content.sections.isEmpty()) {
                    item(key = "nothing") {
                        val muscle = state.muscle?.let { stringResource(it.label).lowercase() }.orEmpty()
                        Notice(
                            text = stringResource(R.string.library_nothing, muscle),
                            button = stringResource(R.string.library_show_all_muscles),
                            onClick = { onMuscle(null) },
                        )
                    }
                }
                content.sections.forEach { section(it, chosen, loadFigure, onExercise) }
            }
        }
    }
}

@Composable
private fun EquipmentTiles(
    choices: List<EquipmentGroup>,
    selected: EquipmentGroup?,
    onSelect: (EquipmentGroup?) -> Unit,
) = Row(
    modifier =
        Modifier
            .padding(top = Spacing.l)
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .padding(horizontal = Spacing.screenEdge),
    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    EquipmentTile(stringResource(R.string.library_all), R.drawable.ic_equipment_all, selected == null) {
        onSelect(null)
    }
    choices.forEach { group ->
        EquipmentTile(stringResource(group.label), group.icon, selected == group) { onSelect(group) }
    }
}

@Composable
private fun EquipmentTile(
    text: String,
    @DrawableRes icon: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = ZorliftTheme.colors
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.semantics { role = Role.RadioButton },
        shape = RoundedCornerShape(Radius.card),
        color = if (selected) colors.acc else colors.card,
        contentColor = if (selected) colors.on else colors.ink,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(
                        min = 84.dp,
                    ).heightIn(min = 78.dp)
                    .padding(horizontal = Spacing.m, vertical = Spacing.s),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically),
        ) {
            Icon(painterResource(icon), contentDescription = null, Modifier.size(28.dp))
            Text(text, style = ZorliftType.label, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun MuscleChips(
    selected: MuscleGroup?,
    onSelect: (MuscleGroup?) -> Unit,
) = Row(
    modifier =
        Modifier
            .padding(top = Spacing.xs)
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .padding(horizontal = Spacing.screenEdge),
    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    ZorliftChip(stringResource(R.string.library_all_muscles), selected == null, onClick = { onSelect(null) })
    MuscleGroup.entries.forEach { muscle ->
        ZorliftChip(stringResource(muscle.label), selected == muscle, onClick = { onSelect(muscle) })
    }
}

private fun LazyListScope.section(
    section: ExerciseSection,
    chosen: Set<String>?,
    loadFigure: suspend (String) -> Figure,
    onExercise: (String) -> Unit,
) {
    item(key = section.equipment.name, contentType = "heading") { SectionHeading(section) }
    itemsIndexed(section.exercises, key = { _, it -> it.id }, contentType = { _, _ -> "exercise" }) { index, exercise ->
        val isFirst = index == 0
        val isLast = index == section.exercises.lastIndex
        val top = if (isFirst) Radius.cardLarge else 0.dp
        val bottom = if (isLast) Radius.cardLarge else 0.dp
        Surface(
            onClick = { onExercise(exercise.id) },
            shape = RoundedCornerShape(top, top, bottom, bottom),
            color = ZorliftTheme.colors.card,
            modifier =
                Modifier
                    .padding(horizontal = Spacing.screenEdge)
                    .semantics {
                        role = if (chosen == null) Role.Button else Role.Checkbox
                        if (chosen != null) toggleableState = ToggleableState(exercise.id in chosen)
                    },
        ) {
            Column(Modifier.padding(horizontal = Spacing.xl)) {
                ExerciseRow(exercise, isChosen = chosen?.contains(exercise.id), loadFigure)
                if (!isLast) HorizontalDivider(color = ZorliftTheme.colors.line)
            }
        }
    }
}

@Composable
private fun SectionHeading(section: ExerciseSection) =
    Row(
        modifier =
            Modifier
                .padding(horizontal = Spacing.screenEdge)
                .padding(top = 16.dp, bottom = Spacing.xs)
                .semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(36.dp).background(ZorliftTheme.colors.food, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(section.equipment.icon), contentDescription = null, Modifier.size(18.dp))
        }
        // Large text puts the count below, because a narrow name would break in the middle of a word.
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(section.equipment.label), style = ZorliftType.section)
            val count = section.exercises.size
            Text(pluralStringResource(R.plurals.library_count, count, count), color = ZorliftTheme.colors.mut)
        }
    }

@Composable
private fun ExerciseRow(
    exercise: Exercise,
    /** Null when there is nothing to choose. */
    isChosen: Boolean?,
    loadFigure: suspend (String) -> Figure,
) = Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
    horizontalArrangement = Arrangement.spacedBy(Spacing.l),
    verticalAlignment = Alignment.CenterVertically,
) {
    exercise.demoId?.let { Thumbnail(it, loadFigure) }
    Column(Modifier.weight(1f)) {
        Text(exercise.name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
        Text(exercise.muscleNames(), color = ZorliftTheme.colors.mut)
    }
    if (isChosen == null) {
        Icon(painterResource(R.drawable.ic_forward), contentDescription = null, tint = ZorliftTheme.colors.mut)
    } else {
        ChoiceRing(isChosen)
    }
}

@Composable
internal fun ChoiceRing(
    isChosen: Boolean,
    size: Dp = 30.dp,
) {
    val colors = ZorliftTheme.colors
    val look =
        if (isChosen) {
            Modifier.background(
                colors.acc,
                CircleShape,
            )
        } else {
            Modifier.border(2.dp, colors.mut, CircleShape)
        }
    Box(Modifier.size(size).then(look), contentAlignment = Alignment.Center) {
        if (isChosen) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = colors.on)
    }
}

/** Starts with a capital letter. An exercise the user made knows only the group. */
@Composable
fun Exercise.muscleNames(): String =
    if (muscles.isEmpty()) {
        stringResource(
            muscleGroup.label,
        )
    } else {
        muscles.joinToString().replaceFirstChar(Char::uppercase)
    }

@Composable
private fun Thumbnail(
    demoId: String,
    loadFigure: suspend (String) -> Figure,
) {
    val figure by produceState<Figure?>(initialValue = null, demoId) { value = loadFigure(demoId) }
    Box(Modifier.size(60.dp).clip(RoundedCornerShape(20.dp)).background(ZorliftTheme.colors.water)) {
        figure?.let {
            // The second position shows the exercise best. A hold has only the moving drawing.
            FigureCanvas(
                drawing = it.stills.lastOrNull()?.drawing ?: it.moving,
                box = it.thumbnailBox,
                isSpoken = false,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun Notice(
    text: String,
    button: String,
    onClick: () -> Unit,
) = ZorliftCard(Modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge).padding(top = 16.dp)) {
    Text(text, style = ZorliftType.section, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    QuietButton(button, onClick, Modifier.padding(top = Spacing.l).align(Alignment.CenterHorizontally))
}
