package io.github.sameer745288.zorlift.reminders

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.LocalUnits
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PageHeading
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.reminders.DinnerTime
import io.github.sameer745288.zorlift.domain.reminders.MINUTES_BEFORE
import io.github.sameer745288.zorlift.domain.reminders.WaterTime
import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import io.github.sameer745288.zorlift.history.currentLocale
import io.github.sameer745288.zorlift.history.format
import io.github.sameer745288.zorlift.numberAndUnit
import io.github.sameer745288.zorlift.symbol
import io.github.sameer745288.zorlift.workout.clock
import java.time.LocalDate

/** Examples of the messages about training, with the same words as the real ones. */
@Composable
fun TrainingMessagesScreen(
    onBack: () -> Unit,
    onOthers: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RemindersViewModel = hiltViewModel(),
) = Messages(stringResource(R.string.messages_training), onBack, modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val choices = state?.choices ?: return@Messages
    val hidesNumbers = choices.hidesNumbers
    val exercise = stringResource(R.string.example_exercise)
    val unit = LocalUnits.current.weights
    val weight = numberAndUnit(if (unit == WeightUnit.KILOGRAMS) "72.5" else "160", unit.symbol())

    val size =
        stringResource(
            R.string.reminder_workout_size,
            pluralStringResource(R.plurals.library_count, 5, 5),
            pluralStringResource(R.plurals.minutes, 55, 55),
        )
    val first =
        if (hidesNumbers) {
            stringResource(R.string.reminder_first, exercise)
        } else {
            stringResource(R.string.reminder_first_at, exercise, weight)
        }
    val time = choices.workoutTime.text(LocalContext.current)
    Message(
        time = stringResource(R.string.messages_before, MINUTES_BEFORE.toInt()),
        title = stringResource(R.string.reminder_workout_at, stringResource(R.string.example_routine), time),
        text = "$size $first",
        R.string.reminder_start,
        R.string.reminder_in_an_hour,
        R.string.reminder_not_today,
    )

    val next = stringResource(R.string.rest_lock_next_of, exercise, 4, 4)
    Message(
        time = stringResource(R.string.messages_resting),
        title = stringResource(R.string.rest_lock_title),
        text = if (hidesNumbers) "$next." else stringResource(R.string.rest_lock_at, next, weight),
        R.string.rest_skip,
        R.string.rest_lock_add,
        countdown = clock(112),
    )

    val last = pluralStringResource(R.plurals.rest_over_last_time, 6, 6)
    Message(
        time = stringResource(R.string.messages_rest_over),
        title = stringResource(R.string.rest_over_title, 4),
        text = if (hidesNumbers) exercise else "$last ${stringResource(R.string.rest_aim, "8")}",
        R.string.rest_over_open,
    )

    val sets = pluralStringResource(R.plurals.sets, 48, 48)
    Message(
        time = stringResource(R.string.reminders_look_back_text),
        title = pluralStringResource(R.plurals.reminder_look_back, 3, 3),
        text =
            stringResource(
                R.string.reminder_look_back_text,
                sets,
                stringResource(R.string.reminder_look_back_insights),
            ),
        R.string.reminder_open_insights,
    )
    Text(
        text = stringResource(R.string.messages_never),
        color = ZorliftTheme.colors.mut,
        modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = Spacing.l),
    )
    QuietButton(
        text = stringResource(R.string.messages_food),
        onClick = onOthers,
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.l),
    )
}

/** Examples of the messages about food, the weigh-in and backups. */
@Composable
fun FoodMessagesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RemindersViewModel = hiltViewModel(),
) = Messages(stringResource(R.string.messages_food), onBack, modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val choices = state?.choices ?: return@Messages
    val context = LocalContext.current
    Message(
        time = stringResource(R.string.messages_evening_before),
        title = stringResource(R.string.reminder_soak, stringResource(R.string.example_beans)),
        text =
            stringResource(
                R.string.reminder_soak_for,
                stringResource(R.string.grams, "60"),
                stringResource(R.string.example_recipe),
            ),
        R.string.reminder_done,
        R.string.reminder_in_an_hour,
    )
    Message(
        time = stringResource(R.string.messages_no_dinner, DinnerTime.text(context)),
        title = stringResource(R.string.reminder_dinner),
        text = stringResource(R.string.reminder_dinner_planned, stringResource(R.string.example_dinner)),
        R.string.planned_ate_all,
        R.string.reminder_something_else,
    )
    Message(
        time = stringResource(R.string.messages_water, WaterTime.text(context)),
        title = stringResource(R.string.reminder_water),
        text =
            if (choices.hidesNumbers) {
                stringResource(R.string.reminder_water_text)
            } else {
                stringResource(
                    R.string.reminder_water_numbers,
                    stringResource(R.string.litres, "0.5"),
                    stringResource(R.string.litres, "2.5"),
                )
            },
        R.string.reminder_add_glass,
    )
    Message(
        time = stringResource(R.string.reminders_weigh_in_text),
        title = stringResource(R.string.reminder_weigh_in),
        text = stringResource(R.string.reminder_weigh_in_text),
        R.string.reminder_add_weight,
    )
    val lastBackup = LocalDate.of(2026, 12, 20).format("dMMMM", currentLocale())
    Message(
        time = stringResource(R.string.reminders_backup_text),
        title = stringResource(R.string.reminder_backup),
        text = stringResource(R.string.reminder_backup_last, lastBackup),
        R.string.reminder_back_up,
    )
}

@Composable
private fun Messages(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) = Surface(modifier.fillMaxSize()) {
    Column(
        Modifier
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenEdge)
            .padding(bottom = Spacing.xxl),
    ) {
        BackButton(onBack)
        PageHeading(title)
        Text(
            text = stringResource(R.string.messages_examples),
            style = ZorliftType.sub,
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = 6.dp),
        )
        content()
    }
}

/** Looks like a notification. Its buttons are only a picture. */
@Composable
private fun Message(
    time: String,
    title: String,
    text: String,
    vararg buttons: Int,
    countdown: String? = null,
) = Column(Modifier.semantics(mergeDescendants = true) {}) {
    Text(
        text = time,
        color = ZorliftTheme.colors.mut,
        modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = Spacing.l, bottom = Spacing.s),
    )
    Surface(
        shape = RoundedCornerShape(Radius.cardLarge),
        color = ZorliftTheme.colors.card,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.l)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(28.dp).background(ZorliftTheme.colors.acc, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_notification),
                        contentDescription = null,
                        tint = ZorliftTheme.colors.on,
                        modifier = Modifier.size(18.dp),
                    )
                }
                val app = stringResource(R.string.app_name)
                Text(
                    text = countdown?.let { stringResource(R.string.messages_countdown, app, it) } ?: app,
                    color = ZorliftTheme.colors.mut,
                )
            }
            Text(
                text = title,
                style = ZorliftType.sub,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = Spacing.s),
            )
            Text(text)
            FlowRow(
                modifier = Modifier.padding(top = Spacing.l),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                buttons.forEach {
                    Text(stringResource(it), color = ZorliftTheme.colors.hi, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
