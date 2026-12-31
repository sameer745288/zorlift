package io.github.sameer745288.zorlift.home

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.LinkRow
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.body.WeightLine
import io.github.sameer745288.zorlift.body.explanation
import io.github.sameer745288.zorlift.designsystem.OnLimeButton
import io.github.sameer745288.zorlift.designsystem.PageHeading
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.TiltedDumbbell
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.asButton
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.designsystem.spoken
import io.github.sameer745288.zorlift.domain.body.WeightTrend
import io.github.sameer745288.zorlift.domain.training.LiftRecord
import io.github.sameer745288.zorlift.domain.training.estimatedMinutes
import io.github.sameer745288.zorlift.numberInWords
import io.github.sameer745288.zorlift.planner.dayText
import io.github.sameer745288.zorlift.progress.inWords
import io.github.sameer745288.zorlift.progress.spoken
import io.github.sameer745288.zorlift.weightText
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import io.github.sameer745288.zorlift.designsystem.R as DesignR

@Composable
fun HomeScreen(
    onWorkout: () -> Unit,
    onAskAboutOpen: (wasClosed: Boolean) -> Unit,
    onNewRoutine: () -> Unit,
    onEmptyWorkout: () -> Unit,
    onChooseWorkout: () -> Unit,
    onAddWeight: () -> Unit,
    onBody: () -> Unit,
    onName: () -> Unit,
    onRecords: () -> Unit,
    onEquipment: () -> Unit,
    onBudget: () -> Unit,
    onAddFood: () -> Unit,
    onFood: () -> Unit,
    onWater: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                HomeEvent.Started -> onWorkout()
                is HomeEvent.AskAboutOpen -> onAskAboutOpen(event.wasClosed)
            }
        }
    }
    Surface(modifier.fillMaxSize()) {
        val current = state
        if (current == null) {
            HomeLoading()
            return@Surface
        }
        Column(
            modifier =
                Modifier
                    // Outside the scrolling part, so that nothing slides under the clock.
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    ).verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(horizontal = Spacing.screenEdge, vertical = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            Greeting(current)
            if (current.startFailed) {
                ZorliftCard(Modifier.fillMaxWidth(), color = ZorliftTheme.colors.food) {
                    Text(stringResource(R.string.workout_not_started))
                }
            }
            NowCard(current, onContinue = onWorkout, onStart = viewModel::start, onNewRoutine = onNewRoutine)
            if (current.now == Now.MakeRoutine) {
                QuietButton(stringResource(R.string.workout_empty), onEmptyWorkout, Modifier.fillMaxWidth())
            }
            if ((current.now as? Now.Rest)?.isDoneForToday == false) {
                QuietButton(stringResource(R.string.home_train_anyway), onChooseWorkout, Modifier.fillMaxWidth())
            }
            if (current.isFirstDay) {
                SetUp(
                    onAddWeight = onAddWeight.takeIf { current.weight == null },
                    onBudget = onBudget.takeIf { current.asksForBudget },
                    onAddFood = onAddFood.takeIf { current.asksForMeal },
                    onEquipment = onEquipment.takeIf { !current.knowsEquipment },
                    onName = onName.takeIf { current.name == null },
                )
                current.eating?.takeIf { it.hasStarted }?.let { EatingCards(it, onFood, onWater, viewModel) }
            } else {
                Week(current.week, current.today)
                current.eating?.let { EatingCards(it, onFood, onWater, viewModel) }
                Bodyweight(current.weight, current.today, onAddWeight, onBody)
                current.latestRecord?.let { LatestRecord(it, onRecords) }
            }
        }
    }
}

@Composable
private fun Greeting(state: HomeState) =
    Column {
        PageHeading(
            text =
                when {
                    state.isFirstDay && state.name == null -> stringResource(R.string.home_welcome)
                    state.isFirstDay -> stringResource(R.string.home_welcome_name, state.name.orEmpty())
                    state.name == null -> stringResource(R.string.home_hello)
                    else -> stringResource(R.string.home_hello_name, state.name)
                },
        )
        Text(
            text =
                when {
                    state.isFirstDay -> {
                        stringResource(if (state.hasPlan) R.string.home_plan_ready else R.string.home_ready)
                    }

                    state.workoutsThisWeek == 0 -> {
                        stringResource(R.string.home_new_week)
                    }

                    else -> {
                        val count = state.workoutsThisWeek
                        pluralStringResource(R.plurals.home_this_week, count, numberInWords(count, isAtStart = true))
                    }
                },
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = 4.dp),
        )
    }

/** The lime card with the one thing to do now. */
@Composable
private fun NowCard(
    state: HomeState,
    onContinue: () -> Unit,
    onStart: (routineId: String) -> Unit,
    onNewRoutine: () -> Unit,
) {
    val first = stringResource(R.string.home_first_workout)
    when (val now = state.now) {
        is Now.Continue -> {
            Hero(
                label = stringResource(R.string.workout_not_finished),
                title = now.name,
                text = pluralStringResource(R.plurals.sets_logged, now.loggedSets, now.loggedSets),
                button = stringResource(R.string.workout_continue),
                onClick = onContinue,
            )
        }

        is Now.Start -> {
            val routine = now.routine
            Hero(
                label =
                    when {
                        state.isFirstDay -> first
                        now.plannedFor != null -> stringResource(R.string.planner_today)
                        else -> stringResource(R.string.workout_up_next)
                    },
                title = routine.name,
                text =
                    listOfNotNull(
                        pluralStringResource(R.plurals.library_count, routine.exercises, routine.exercises),
                        now.plannedFor?.takeIf { it != state.today }?.let { plannedText(it, state.today) },
                        if (state.isFirstDay) {
                            stringResource(R.string.home_start_light)
                        } else {
                            stringResource(R.string.home_about_minutes, estimatedMinutes(routine.sets))
                        },
                    ).joinToString("\n"),
                button = stringResource(R.string.home_start),
                onClick = { onStart(routine.id) },
            )
        }

        is Now.Rest -> {
            Rest(now, state.today)
        }

        Now.MakeRoutine -> {
            Hero(
                label = if (state.isFirstDay) first else stringResource(R.string.workout_up_next),
                title = stringResource(R.string.home_make_routine),
                text = stringResource(R.string.home_make_routine_text),
                button = stringResource(R.string.workout_new_routine),
                onClick = onNewRoutine,
                hasDumbbell = false,
            )
        }
    }
}

@Composable
private fun plannedText(
    date: LocalDate,
    today: LocalDate,
): String =
    if (date == today.plusDays(1)) {
        stringResource(R.string.home_planned_tomorrow)
    } else {
        stringResource(R.string.home_planned_for, date.dayText(today))
    }

/** Blue instead of lime, because there is nothing to do. */
@Composable
private fun Rest(
    now: Now.Rest,
    today: LocalDate,
) = Surface(
    shape = RoundedCornerShape(32.dp),
    color = ZorliftTheme.colors.water,
    modifier = Modifier.fillMaxWidth(),
) {
    Column(Modifier.padding(horizontal = Spacing.xxl, vertical = 22.dp)) {
        Text(stringResource(R.string.planner_today))
        Text(
            text = stringResource(if (now.isDoneForToday) R.string.home_done_today else R.string.home_rest_day),
            style = ZorliftType.bigNumber,
        )
        now.next?.let {
            Text(
                text =
                    if (it.date == today.plusDays(1)) {
                        stringResource(R.string.home_next_tomorrow, it.routine.name)
                    } else {
                        stringResource(R.string.home_next_on, it.routine.name, it.date.dayText(today))
                    },
                style = ZorliftType.sub,
                modifier = Modifier.padding(top = Spacing.xs),
            )
        }
    }
}

@Composable
private fun Hero(
    label: String,
    title: String,
    text: String,
    button: String,
    onClick: () -> Unit,
    hasDumbbell: Boolean = true,
) = Surface(
    shape = RoundedCornerShape(32.dp),
    color = ZorliftTheme.colors.acc,
    contentColor = ZorliftTheme.colors.on,
    modifier = Modifier.fillMaxWidth(),
) {
    Box {
        // Large text needs the room.
        if (hasDumbbell && !isTight()) {
            TiltedDumbbell(Modifier.align(Alignment.CenterEnd).offset(x = 58.dp, y = 18.dp).size(210.dp))
        }
        Column(Modifier.padding(horizontal = Spacing.xxl, vertical = 22.dp)) {
            Text(label)
            Text(title, style = ZorliftType.bigNumber)
            Text(text, modifier = Modifier.padding(top = Spacing.xs, bottom = Spacing.l))
            OnLimeButton(button, onClick, Modifier.widthIn(min = 160.dp))
        }
    }
}

private class Step(
    @DrawableRes val icon: Int,
    @StringRes val title: Int,
    @StringRes val text: Int,
    val onClick: () -> Unit,
)

/** Null leaves a step out, because it is done. */
@Composable
private fun SetUp(
    onAddWeight: (() -> Unit)?,
    onBudget: (() -> Unit)?,
    onAddFood: (() -> Unit)?,
    onEquipment: (() -> Unit)?,
    onName: (() -> Unit)?,
) {
    val steps =
        listOfNotNull(
            onAddWeight?.let { Step(R.drawable.ic_ruler, R.string.home_add_weight, R.string.home_add_weight_text, it) },
            onBudget?.let { Step(R.drawable.ic_rupee, R.string.home_budget, R.string.home_budget_text, it) },
            onAddFood?.let {
                Step(DesignR.drawable.ic_tab_nutrition, R.string.home_first_meal, R.string.home_first_meal_text, it)
            },
            onEquipment?.let {
                Step(R.drawable.ic_equipment_dumbbells, R.string.home_equipment, R.string.equipment_why, it)
            },
            onName?.let {
                Step(
                    DesignR.drawable.ic_tab_profile,
                    R.string.home_add_name,
                    R.string.home_add_name_text,
                    it,
                )
            },
        )
    if (steps.isEmpty()) return
    Column(Modifier.padding(top = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(
            text = stringResource(R.string.home_set_up),
            style = ZorliftType.section,
            modifier = Modifier.semantics { heading() },
        )
        Surface(shape = RoundedCornerShape(Radius.cardLarge), color = ZorliftTheme.colors.card) {
            Column(Modifier.padding(vertical = 6.dp)) {
                steps.forEachIndexed { index, step ->
                    if (index > 0) {
                        HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
                    }
                    LinkRow(step.icon, stringResource(step.title), stringResource(step.text), step.onClick)
                }
            }
        }
    }
}

@Composable
private fun Week(
    week: List<Day>,
    today: LocalDate,
) {
    val locale = LocalConfiguration.current.locales[0]
    val done = week.filter { it.isDone }.joinToString { it.date.dayOfWeek.getDisplayName(TextStyle.FULL, locale) }
    val spoken =
        if (done.isEmpty()) {
            stringResource(
                R.string.home_week_empty,
            )
        } else {
            stringResource(R.string.home_week, done)
        }
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) { week.forEach { DayMark(it, isToday = it.date == today, locale = locale) } }
}

@Composable
private fun DayMark(
    day: Day,
    isToday: Boolean,
    locale: Locale,
) = Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val colors = ZorliftTheme.colors
    val fill =
        when {
            day.isDone -> colors.acc
            isToday -> Color.Transparent
            else -> colors.surf
        }
    Box(
        modifier =
            Modifier
                .size(38.dp)
                .background(fill, CircleShape)
                .then(if (isToday && !day.isDone) Modifier.border(2.5.dp, colors.hi, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) { if (day.isDone) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = colors.on) }
    val isLarge = isTight()
    Text(
        // Seven short names do not fit next to each other in large text.
        text = day.date.dayOfWeek.getDisplayName(if (isLarge) TextStyle.NARROW else TextStyle.SHORT, locale),
        style = ZorliftType.label,
        color = if (isToday) colors.ink else colors.mut,
        fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
    )
}

@Composable
private fun Bodyweight(
    weight: WeightTrend?,
    today: LocalDate,
    onAdd: () -> Unit,
    onOpen: () -> Unit,
) = Surface(
    onClick = if (weight == null) onAdd else onOpen,
    shape = RoundedCornerShape(Radius.cardLarge),
    color = ZorliftTheme.colors.card,
    modifier = Modifier.fillMaxWidth().asButton(),
) {
    Row(
        modifier = Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.l),
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.home_bodyweight), style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
            Text(
                text =
                    if (weight == null) {
                        stringResource(R.string.home_add_weight)
                    } else {
                        val average = weightText(weight.grams, decimals = 1)
                        stringResource(R.string.home_weight, average, weight.explanation(today, isShort = true))
                    },
                color = ZorliftTheme.colors.mut,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (weight != null && weight.points.size > 1) {
            WeightLine(weight, Modifier.size(width = 92.dp, height = 40.dp))
        } else {
            Icon(painterResource(R.drawable.ic_forward), contentDescription = null, tint = ZorliftTheme.colors.mut)
        }
    }
}

@Composable
private fun LatestRecord(
    record: LiftRecord,
    onClick: () -> Unit,
) = FlowRow(
    modifier =
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    Text(stringResource(R.string.home_latest_record), color = ZorliftTheme.colors.mut)
    Text(
        text = stringResource(R.string.home_record, record.name, record.best.set.inWords()),
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.spoken(stringResource(R.string.home_record, record.name, record.best.set.spoken())),
    )
}
