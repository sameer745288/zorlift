package io.github.sameer745288.zorlift.body

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.LocalUnits
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.NumberStepper
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StepperLabels
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.body.BodyEntry
import io.github.sameer745288.zorlift.domain.body.MeasurementKind
import io.github.sameer745288.zorlift.lengthNumber
import io.github.sameer745288.zorlift.parseNumber
import io.github.sameer745288.zorlift.profile.shortDate
import io.github.sameer745288.zorlift.routine.EditorPage
import io.github.sameer745288.zorlift.symbol
import io.github.sameer745288.zorlift.weightNumber
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
internal fun AddEntry(
    state: Adding,
    today: LocalDate,
    saveFailed: Boolean,
    viewModel: BodyViewModel,
) {
    BackHandler(onBack = viewModel::stopAdding)
    EditorPage(
        onBack = viewModel::stopAdding,
        action = {},
        button = {
            if (saveFailed) NotSaved()
            MainButton(
                text = stringResource(if (state.canSave) R.string.body_save else R.string.body_needs_number),
                onClick = viewModel::save,
                enabled = state.canSave,
                large = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (state.sameDay != null) {
                PlainButton(stringResource(R.string.body_delete), viewModel::delete, Modifier.fillMaxWidth())
            }
        },
    ) {
        Text(
            text = stringResource(R.string.body_add),
            style = ZorliftType.title,
            modifier = Modifier.semantics { heading() },
        )
        Kinds(state.draft.kind, viewModel::changeKind)
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            Number(state, viewModel)
            Text(hint(state, today), color = ZorliftTheme.colors.mut, textAlign = TextAlign.Center)
        }
        Days(state.draft.date, today, viewModel::changeDate)
    }
}

@Composable
private fun Kinds(
    selected: MeasurementKind,
    onSelect: (MeasurementKind) -> Unit,
) = FlowRow(
    modifier = Modifier.padding(top = Spacing.l).selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    verticalArrangement = Arrangement.spacedBy(Spacing.s),
) {
    MeasurementKind.entries.forEach { kind ->
        ZorliftChip(kindName(kind), selected = kind == selected, onClick = { onSelect(kind) })
    }
}

@Composable
private fun Number(
    state: Adding,
    viewModel: BodyViewModel,
) {
    val isWeight = state.draft.kind == MeasurementKind.WEIGHT
    val units = LocalUnits.current
    NumberStepper(
        value = format(state.draft.kind, state.value ?: 0),
        unit = if (isWeight) units.weights.symbol() else units.lengths.symbol(),
        labels =
            StepperLabels(
                decrease = stringResource(R.string.body_less),
                increase = stringResource(R.string.body_more),
                type = stringResource(R.string.body_type),
            ),
        onDecrease = { viewModel.step(up = false, units) },
        onIncrease = { viewModel.step(up = true, units) },
        onTyped = { text ->
            parseNumber(text)?.let {
                viewModel.changeValue(if (isWeight) units.weights.grams(it) else units.lengths.millimetres(it))
            }
        },
        keyboardType = KeyboardType.Decimal,
        style = ZorliftType.soloNumber,
    )
}

@Composable
private fun hint(
    state: Adding,
    today: LocalDate,
): String {
    val kind = state.draft.kind
    val before = state.before
    return when {
        state.sameDay != null -> stringResource(R.string.body_replaces, state.sameDay.format())
        before != null -> stringResource(R.string.body_last_time, before.format(), shortDate(before.date, today))
        else -> stringResource(R.string.body_first, kindName(kind).lowercase())
    }
}

@Composable
private fun BodyEntry.format() = format(kind, value)

@Composable
private fun format(
    kind: MeasurementKind,
    value: Int,
) = if (kind == MeasurementKind.WEIGHT) weightNumber(value) else lengthNumber(value)

@Composable
private fun Days(
    date: LocalDate,
    today: LocalDate,
    onDate: (LocalDate) -> Unit,
) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
    var isChoosing by rememberSaveable { mutableStateOf(false) }
    val yesterday = today.minusDays(1)
    val isOther = date < yesterday
    Text(
        text = stringResource(R.string.body_when),
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.semantics { heading() },
    )
    FlowRow(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        ZorliftChip(stringResource(R.string.body_today), selected = date == today, onClick = { onDate(today) })
        ZorliftChip(
            text = stringResource(R.string.body_yesterday),
            selected = date == yesterday,
            onClick = { onDate(yesterday) },
        )
        ZorliftChip(
            text = if (isOther) shortDate(date, today) else stringResource(R.string.body_another_day),
            selected = isOther,
            onClick = { isChoosing = true },
        )
    }
    if (isChoosing) ChooseDay(date, today, onDate, onClose = { isChoosing = false })
}

/** The calendar counts in UTC days, and so does [LocalDate.toEpochDay]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChooseDay(
    date: LocalDate,
    today: LocalDate,
    onDate: (LocalDate) -> Unit,
    onClose: () -> Unit,
) {
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = today.year - 10..today.year,
            selectableDates =
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis.toUtcDate() <= today

                    override fun isSelectableYear(year: Int) = year <= today.year
                },
        )
    DatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { onDate(it.toUtcDate()) }
                    onClose()
                },
            ) { Text(stringResource(R.string.body_choose_day), color = ZorliftTheme.colors.hi) }
        },
        dismissButton = {
            TextButton(onClick = onClose) { Text(stringResource(R.string.cancel), color = ZorliftTheme.colors.hi) }
        },
    ) { DatePicker(state) }
}

private fun Long.toUtcDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
