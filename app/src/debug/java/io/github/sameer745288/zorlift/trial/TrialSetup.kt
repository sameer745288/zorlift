package io.github.sameer745288.zorlift.trial

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.training.Exercise

@Composable
fun TrialSetup(
    exercises: List<Exercise>,
    onStart: (TrialPlan) -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var sets by rememberSaveable { mutableIntStateOf(4) }
    var reps by rememberSaveable { mutableIntStateOf(8) }
    var rest by rememberSaveable { mutableIntStateOf(150) }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(Spacing.screenEdge)) {
            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                Text("Logging trial", style = ZorliftType.title)
                Text("Tap the exercises in the order you will do them.", color = ZorliftTheme.colors.mut)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    exercises.forEach { exercise ->
                        val place = chosen.indexOf(exercise.id) + 1
                        ZorliftChip(
                            text = if (place > 0) "$place  ${exercise.name}" else exercise.name,
                            selected = place > 0,
                            onClick = { chosen = if (place > 0) chosen - exercise.id else chosen + exercise.id },
                        )
                    }
                }
                Choice("Sets", listOf(2, 3, 4, 5), sets, { "$it" }) { sets = it }
                Choice("Reps to aim for", listOf(5, 8, 10, 12), reps, { "$it" }) { reps = it }
                Choice("Rest", listOf(30, 60, 90, 150, 180), rest, { "%d:%02d".format(it / 60, it % 60) }) { rest = it }
            }
            MainButton(
                text = "Start workout",
                onClick = {
                    onStart(
                        TrialPlan(
                            chosen.map { id ->
                                exercises.first { it.id == id }
                            },
                            sets,
                            reps,
                            rest,
                        ),
                    )
                },
                enabled = chosen.isNotEmpty(),
                large = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Choice(
    title: String,
    options: List<Int>,
    selected: Int,
    label: (Int) -> String,
    onSelect: (Int) -> Unit,
) {
    Text(title, style = ZorliftType.section)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        options.forEach { ZorliftChip(label(it), selected = it == selected, onClick = { onSelect(it) }) }
    }
}
