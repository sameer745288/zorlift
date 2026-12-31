package io.github.sameer745288.zorlift.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.CardButton
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.OnLimeButton
import io.github.sameer745288.zorlift.designsystem.PageHeading
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Sizes
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.spoken
import io.github.sameer745288.zorlift.history.currentLocale
import io.github.sameer745288.zorlift.history.format
import io.github.sameer745288.zorlift.planner.PlannerRow.Kind
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

@Composable
fun PlannerScreen(
    onMakePlan: () -> Unit,
    onEditPlan: (planId: String) -> Unit,
    onAllPlans: () -> Unit,
    onMeals: () -> Unit,
    onAskAboutReminders: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlannerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val asksAboutReminders by viewModel.asksAboutReminders.collectAsStateWithLifecycle()
    var hasAsked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(asksAboutReminders) {
        if (asksAboutReminders && !hasAsked) {
            hasAsked = true
            onAskAboutReminders()
        }
    }
    Surface(modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    // Outside the scrolling part, so that nothing slides under the clock.
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    ).verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(horizontal = Spacing.screenEdge, vertical = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            when (val current = state) {
                null -> {}

                PlannerState.NoPlan -> {
                    Title(stringResource(R.string.planner_title))
                    NoPlan(onMakePlan, onReadyPlans = onAllPlans, onMeals)
                }

                is PlannerState.Week -> {
                    Header(
                        title = stringResource(R.string.history_this_week),
                        text =
                            if (current.startsOn == null) {
                                pluralStringResource(
                                    R.plurals.planner_done,
                                    current.total,
                                    current.done,
                                    current.total,
                                )
                            } else {
                                stringResource(R.string.planner_starts, current.startsOn.dayText(current.today))
                            },
                        showsMonth = false,
                        onShowMonth = viewModel::showMonth,
                    )
                    Week(current, viewModel)
                    current.next?.let {
                        Text(
                            text = stringResource(R.string.planner_next, it.name, it.startsOn.dayText(current.today)),
                            color = ZorliftTheme.colors.mut,
                        )
                    }
                    PlanButtons(onMeals, onEdit = { onEditPlan(current.planId) }, onAll = onAllPlans)
                }

                is PlannerState.Month -> {
                    Header(
                        title = current.today.format(DateTimeFormatter.ofPattern("LLLL", currentLocale())),
                        text = pluralStringResource(R.plurals.planner_month_done, current.done, current.done),
                        showsMonth = true,
                        onShowMonth = viewModel::showMonth,
                    )
                    MonthCalendar(current)
                    if (current.comingUp.isNotEmpty()) ComingUp(current.comingUp)
                }
            }
        }
    }
}

@Composable
private fun Title(text: String) = PageHeading(text)

@Composable
private fun Header(
    title: String,
    text: String,
    showsMonth: Boolean,
    onShowMonth: (Boolean) -> Unit,
) = Column {
    // Large text and long months push the switch to its own line.
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Title(title)
        Row(
            Modifier
                .background(ZorliftTheme.colors.surf, CircleShape)
                .padding(horizontal = 4.dp)
                .selectableGroup(),
        ) {
            ViewChoice(stringResource(R.string.planner_week), isChosen = !showsMonth) { onShowMonth(false) }
            ViewChoice(stringResource(R.string.planner_month), isChosen = showsMonth) { onShowMonth(true) }
        }
    }
    Text(
        text = text,
        style = ZorliftType.sub,
        color = ZorliftTheme.colors.mut,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun ViewChoice(
    text: String,
    isChosen: Boolean,
    onChoose: () -> Unit,
) {
    val colors = ZorliftTheme.colors
    Box(
        modifier =
            Modifier
                .selectable(isChosen, role = Role.Tab, onClick = onChoose)
                // The whole height can be tapped, also the edge around the pill.
                .padding(vertical = 4.dp)
                .heightIn(min = Sizes.chip)
                .background(if (isChosen) colors.ink else Color.Transparent, CircleShape)
                .padding(horizontal = Spacing.l),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontWeight = FontWeight.SemiBold, color = if (isChosen) colors.bg else colors.ink)
    }
}

@Composable
private fun NoPlan(
    onMake: () -> Unit,
    onReadyPlans: () -> Unit,
    onMeals: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = ZorliftTheme.colors.acc,
        contentColor = ZorliftTheme.colors.on,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = Spacing.xxl, vertical = 22.dp)) {
            Text(stringResource(R.string.planner_none), style = ZorliftType.title)
            Text(
                text = stringResource(R.string.planner_none_text),
                style = ZorliftType.sub,
                modifier = Modifier.padding(top = Spacing.xs, bottom = Spacing.l),
            )
            OnLimeButton(stringResource(R.string.planner_make), onMake, Modifier.fillMaxWidth())
        }
    }
    QuietButton(stringResource(R.string.plans_start_ready), onReadyPlans, Modifier.fillMaxWidth())
    QuietButton(stringResource(R.string.meals_title), onMeals, Modifier.fillMaxWidth())
    Text(stringResource(R.string.planner_none_home), color = ZorliftTheme.colors.mut)
}

@Composable
private fun Week(
    state: PlannerState.Week,
    viewModel: PlannerViewModel,
) {
    if (state.saveFailed) {
        ZorliftCard(
            color = ZorliftTheme.colors.food,
            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
        ) { Text(stringResource(R.string.change_failed)) }
    }
    state.lastChange?.let { Changed(it, viewModel::undo) }
    state.missed?.let { Missed(it, state.today, onLetGo = viewModel::letGo, onMove = viewModel::move) }
    Surface(shape = RoundedCornerShape(Radius.cardLarge), color = ZorliftTheme.colors.card) {
        Column(Modifier.padding(horizontal = Spacing.xl, vertical = 4.dp)) {
            state.rows.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider(color = ZorliftTheme.colors.line)
                DayRow(row, isToday = row.date == state.today)
            }
        }
    }
}

/** Side by side, or below each other when large text needs the width. */
@Composable
private fun PlanButtons(
    onMeals: () -> Unit,
    onEdit: () -> Unit,
    onAll: () -> Unit,
) {
    val meals = stringResource(R.string.planner_meals)
    val edit = stringResource(R.string.planner_edit)
    val all = stringResource(R.string.plans_all)
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            MainButton(meals, onMeals, Modifier.fillMaxWidth())
            QuietButton(edit, onEdit, Modifier.fillMaxWidth())
            QuietButton(all, onAll, Modifier.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            MainButton(meals, onMeals, Modifier.weight(1f))
            QuietButton(edit, onEdit, Modifier.weight(1f))
            QuietButton(all, onAll, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Changed(
    change: LastChange,
    onUndo: () -> Unit,
) = ZorliftCard(Modifier.fillMaxWidth()) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text =
                if (change.newDate == null) {
                    stringResource(R.string.planner_let_go_done, change.name)
                } else {
                    stringResource(R.string.planner_moved, change.name, change.newDate.dayName(TextStyle.FULL))
                },
            style = ZorliftType.sub,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        QuietButton(stringResource(R.string.undo), onUndo)
    }
}

/** Not doing a workout is never a failure, so this only asks what to do with it. */
@Composable
private fun Missed(
    missed: MissedWorkout,
    today: LocalDate,
    onLetGo: () -> Unit,
    onMove: () -> Unit,
) = ZorliftCard(Modifier.fillMaxWidth(), color = ZorliftTheme.colors.food) {
    Text(
        text = stringResource(R.string.planner_missed, missed.name),
        style = ZorliftType.card,
        modifier = Modifier.semantics { heading() },
    )
    Text(
        text =
            stringResource(
                if (missed.freeDay ==
                    null
                ) {
                    R.string.planner_missed_full
                } else {
                    R.string.planner_missed_text
                },
            ),
        modifier = Modifier.padding(top = 4.dp, bottom = Spacing.m),
    )
    val letGo = stringResource(R.string.planner_let_go)
    val move =
        missed.freeDay?.let {
            if (it == today) {
                stringResource(R.string.planner_move_today)
            } else {
                stringResource(R.string.planner_move, it.dayName(TextStyle.FULL))
            }
        }
    // Large text needs the width for each button.
    if (LocalDensity.current.fontScale > 1.3f || move == null) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            StrongButton(letGo, onLetGo, Modifier.fillMaxWidth())
            move?.let { CardButton(it, onMove, Modifier.fillMaxWidth()) }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
            StrongButton(letGo, onLetGo, Modifier.weight(1f))
            CardButton(move, onMove, Modifier.weight(1f))
        }
    }
}

@Composable
private fun DayRow(
    row: PlannerRow,
    isToday: Boolean,
) {
    val colors = ZorliftTheme.colors
    val isLarge = LocalDensity.current.fontScale > 1.3f
    val status = row.status()
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(vertical = Spacing.xs)
                .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val isDone = row.kind == Kind.DONE
        val look =
            when {
                isDone -> Modifier.background(colors.acc, CircleShape)
                isToday -> Modifier.border(2.5.dp, colors.hi, CircleShape)
                else -> Modifier.background(colors.surf, CircleShape)
            }
        Box(Modifier.size(if (isLarge) 56.dp else 44.dp).then(look), contentAlignment = Alignment.Center) {
            val number = row.date.dayOfMonth.toString()
            // The ring around it says that only to those who see it.
            val spoken = if (isToday) "${stringResource(R.string.planner_today)}, $number" else null
            Text(
                text = number,
                modifier = Modifier.spoken(spoken),
                fontWeight = FontWeight.SemiBold,
                color = if (isDone) colors.on else colors.ink,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(row.title(), style = ZorliftType.sub, color = if (row.name == null) colors.mut else colors.ink)
            if (isLarge && status != null) Text(status, color = colors.mut)
        }
        if (!isLarge && status != null) Text(status, color = colors.mut)
    }
}

/** For example "Push B, Thu". */
@Composable
private fun PlannerRow.title() =
    buildAnnotatedString {
        val name = name
        if (name != null) {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(name) }
        } else {
            append(
                stringResource(
                    when (kind) {
                        Kind.BEFORE_PLAN -> R.string.planner_before
                        Kind.AFTER_PLAN -> R.string.planner_after
                        else -> R.string.planner_rest
                    },
                ),
            )
        }
        append(", ")
        append(date.dayName(TextStyle.SHORT))
    }

@Composable
private fun PlannerRow.status(): String? =
    when (kind) {
        Kind.DONE -> {
            val on = doneOn
            if (on != null) {
                stringResource(R.string.planner_done_on, on.dayName(TextStyle.SHORT))
            } else {
                minutes?.let { stringResource(R.string.planner_minutes, it) }
            }
        }

        Kind.NOT_DONE -> {
            stringResource(R.string.planner_not_done)
        }

        Kind.LET_GO -> {
            stringResource(R.string.planner_was_let_go)
        }

        Kind.TODAY -> {
            stringResource(R.string.planner_today)
        }

        Kind.COMING, Kind.REST, Kind.BEFORE_PLAN, Kind.AFTER_PLAN -> {
            null
        }
    }

/** For example "Monday", or "Monday, 4 January" when it is a week or more away. */
@Composable
internal fun LocalDate.dayText(today: LocalDate): String =
    if (this < today.plusWeeks(1)) dayName(TextStyle.FULL) else format("EEEEdMMMM", currentLocale())

/** For example "Thursday" or "Thu". */
@Composable
internal fun LocalDate.dayName(style: TextStyle): String =
    dayOfWeek.getDisplayName(style, LocalConfiguration.current.locales[0])
