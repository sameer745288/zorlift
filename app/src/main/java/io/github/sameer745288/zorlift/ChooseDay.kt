package io.github.sameer745288.zorlift

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Only [days] can be chosen. The calendar counts in UTC days, and so does [LocalDate.toEpochDay]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChooseDay(
    date: LocalDate,
    days: ClosedRange<LocalDate>,
    onDate: (LocalDate) -> Unit,
    onClose: () -> Unit,
) {
    val years = days.start.year..days.endInclusive.year
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = years,
            selectableDates =
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis.toUtcDate() in days

                    override fun isSelectableYear(year: Int) = year in years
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
