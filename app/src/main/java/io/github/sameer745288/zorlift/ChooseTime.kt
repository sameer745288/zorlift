package io.github.sameer745288.zorlift

import android.text.format.DateFormat
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TimePickerDialogDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import java.time.LocalTime

/** Android's own clock, with 12 or 24 hours as on the rest of the phone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChooseTime(
    title: String,
    time: LocalTime,
    onTime: (LocalTime) -> Unit,
    onClose: () -> Unit,
) {
    val state = rememberTimePickerState(time.hour, time.minute, DateFormat.is24HourFormat(LocalContext.current))
    val colors = ZorliftTheme.colors
    TimePickerDialog(
        onDismissRequest = onClose,
        title = { Text(title, style = ZorliftType.section, modifier = Modifier.padding(bottom = Spacing.l)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onTime(LocalTime.of(state.hour, state.minute))
                    onClose()
                },
            ) { Text(stringResource(R.string.body_choose_day), color = colors.hi) }
        },
        dismissButton = {
            TextButton(onClick = onClose) { Text(stringResource(R.string.cancel), color = colors.hi) }
        },
    ) {
        // A phone on its side has no room for the clock.
        if (LocalWindowInfo.current.containerDpSize.height < TimePickerDialogDefaults.MinHeightForTimePicker) {
            TimeInput(state)
        } else {
            TimePicker(state)
        }
    }
}
