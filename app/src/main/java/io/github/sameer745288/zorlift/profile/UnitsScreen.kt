package io.github.sameer745288.zorlift.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.body.NotSaved
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.settings.LengthUnit
import io.github.sameer745288.zorlift.domain.settings.Units
import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import io.github.sameer745288.zorlift.numberAndUnit
import io.github.sameer745288.zorlift.short
import io.github.sameer745288.zorlift.symbol
import java.math.BigDecimal

@Composable
fun UnitsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: UnitsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        Column(
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.screenEdge, end = Spacing.screenEdge, bottom = Spacing.xxl),
        ) {
            BackButton(onBack)
            Text(
                text = stringResource(R.string.units_title),
                style = ZorliftType.title,
                modifier = Modifier.semantics { heading() },
            )
            if (current.saveFailed) NotSaved(Modifier.padding(top = Spacing.l))
            Choices(current.units, viewModel::change)
            ZorliftCard(
                color = ZorliftTheme.colors.water,
                modifier = Modifier.fillMaxWidth().padding(top = 28.dp),
            ) { Text(stringResource(R.string.units_nothing_changes)) }
        }
    }
}

@Composable
private fun Choices(
    units: Units,
    onChange: (Units) -> Unit,
) {
    Choice(
        title = stringResource(R.string.units_weights),
        options = WeightUnit.entries,
        selected = units.weights,
        name = { it.name() },
        onSelect = { onChange(units.copy(weights = it)) },
    )
    Choice(
        title = stringResource(R.string.units_plates),
        options = WeightUnit.entries,
        selected = units.plates,
        name = { it.name() },
        onSelect = { onChange(units.copy(plates = it)) },
    )
    val bar = BigDecimal.valueOf(units.plates.bar.toLong(), 2).short()
    Text(
        text = stringResource(R.string.units_plates_text, numberAndUnit(bar, units.plates.symbol())),
        color = ZorliftTheme.colors.mut,
        modifier = Modifier.padding(top = Spacing.s),
    )
    Choice(
        title = stringResource(R.string.units_lengths),
        options = LengthUnit.entries,
        selected = units.lengths,
        name = {
            stringResource(if (it == LengthUnit.CENTIMETRES) R.string.units_centimetres else R.string.units_inches)
        },
        onSelect = { onChange(units.copy(lengths = it)) },
    )
}

@Composable
private fun <T> Choice(
    title: String,
    options: List<T>,
    selected: T,
    name: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    Text(
        text = title,
        style = ZorliftType.section,
        modifier = Modifier.padding(top = 28.dp, bottom = Spacing.m).semantics { heading() },
    )
    FlowRow(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        options.forEach { ZorliftChip(name(it), selected = it == selected, onClick = { onSelect(it) }) }
    }
}

@Composable
private fun WeightUnit.name(): String =
    stringResource(if (this == WeightUnit.KILOGRAMS) R.string.units_kilograms else R.string.units_pounds)
