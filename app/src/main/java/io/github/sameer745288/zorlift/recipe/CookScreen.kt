package io.github.sameer745288.zorlift.recipe

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.PageHeading
import io.github.sameer745288.zorlift.designsystem.PageName
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.asButton
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.designsystem.spoken
import io.github.sameer745288.zorlift.designsystem.spokenAtOnce
import io.github.sameer745288.zorlift.designsystem.spokenOnChange
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.nutrition.ChangeFailed
import io.github.sameer745288.zorlift.nutrition.gramsText
import io.github.sameer745288.zorlift.nutrition.kcalText
import io.github.sameer745288.zorlift.nutrition.label
import io.github.sameer745288.zorlift.nutrition.servingsText
import io.github.sameer745288.zorlift.vibrate
import io.github.sameer745288.zorlift.workout.clock
import io.github.sameer745288.zorlift.workout.spokenDuration
import io.github.sameer745288.zorlift.workout.spokenTimeLeft

@Composable
fun CookScreen(
    id: String,
    people: Int,
    /** Null when the user did not come from a meal. */
    meal: Meal?,
    onBack: () -> Unit,
    /** A serving was added to the meal. */
    onAdded: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CookViewModel =
        hiltViewModel<CookViewModel, CookViewModel.Factory>(creationCallback = { it.create(id, people, meal) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val end by viewModel.end.collectAsStateWithLifecycle()
    LaunchedEffect(end) {
        when (end) {
            CookEnd.LEFT -> {
                onBack()
            }

            CookEnd.ADDED -> {
                onAdded()
            }

            null -> {}
        }
    }
    val context = LocalContext.current
    LaunchedEffect(viewModel) { viewModel.alarms.collect { context.vibrate(500, 250, 500, 250, 800) } }
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        Column(
            Modifier
                .keepScreenOn()
                .safeDrawingPadding()
                .padding(horizontal = Spacing.screenEdge)
                .padding(top = Spacing.xs, bottom = Spacing.m),
        ) {
            if (current.isFinished) {
                BackHandler(onBack = viewModel::close)
                Heading(current, onClose = viewModel::close)
                Finished(current, onAdd = viewModel::addServing, onClose = viewModel::close)
            } else {
                Heading(current, onClose = onBack)
                Step(current, viewModel)
            }
        }
    }
}

@Composable
private fun Heading(
    state: CookState,
    onClose: () -> Unit,
) = Column {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(state.recipe.name, style = ZorliftType.section, modifier = Modifier.semantics { heading() })
            Text(servingsText(2 * state.people), color = ZorliftTheme.colors.mut)
        }
        val close = stringResource(R.string.cook_close)
        Surface(
            onClick = onClose,
            shape = CircleShape,
            color = ZorliftTheme.colors.card,
            modifier = Modifier.size(48.dp).semantics { contentDescription = close }.asButton(),
        ) { ButtonIcon(R.drawable.ic_close) }
    }
    // The words below it say the same.
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.l).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(state.recipe.steps.size) {
            val color = if (it <= state.step) ZorliftTheme.colors.hi else ZorliftTheme.colors.surf
            Box(Modifier.weight(1f).height(10.dp).background(color, CircleShape))
        }
    }
}

@Composable
private fun ColumnScope.Step(
    state: CookState,
    viewModel: CookViewModel,
) {
    PageName(state.recipe.name)
    val isLarge = isTight()
    val timers: @Composable () -> Unit = {
        Column(Modifier.padding(top = Spacing.m), Arrangement.spacedBy(Spacing.s)) {
            state.otherTimers.forEach { OtherTimer(it, onClick = { viewModel.open(it.step) }) }
            state.timer?.let { key(it.step) { Timer(it, viewModel::useTimer) } }
        }
    }
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        val step = state.recipe.steps[state.step]
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Text(
                text = stringResource(R.string.cook_step_of, state.step + 1, state.recipe.steps.size),
                style = ZorliftType.sub,
                color = ZorliftTheme.colors.mut,
                modifier = Modifier.padding(top = Spacing.xxl).spokenOnChange(),
            )
            Text(
                text = step.text,
                style = ZorliftType.title.copy(fontWeight = FontWeight.Medium, lineHeight = 1.25.em),
                modifier = Modifier.padding(top = Spacing.xs).spokenOnChange(),
            )
        }
        FlowRow(
            modifier = Modifier.padding(top = Spacing.screenEdge),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            state.recipe.ingredients.filter { it.id in step.uses }.forEach {
                val amount = ingredientText(state.recipe.gramsFor(it, state.people), it.variant)
                Text(
                    text = stringResource(R.string.cook_name_and_amount, it.food.name, amount),
                    modifier =
                        Modifier
                            .background(ZorliftTheme.colors.card, RoundedCornerShape(20.dp))
                            .padding(horizontal = Spacing.l, vertical = Spacing.s),
                )
            }
        }
        // With large text the step needs the whole screen, and the timer comes after it.
        if (isLarge) timers()
    }
    if (!isLarge) timers()
    Row(Modifier.padding(top = Spacing.l), Arrangement.spacedBy(Spacing.s)) {
        QuietButton(stringResource(R.string.back), viewModel::previous, Modifier.weight(1f).heightIn(min = 60.dp))
        val isLast = state.step == state.recipe.steps.lastIndex
        StrongButton(
            text = stringResource(if (isLast) R.string.cook_finish else R.string.cook_next),
            onClick = viewModel::next,
            large = true,
            modifier = Modifier.weight(2f),
        )
    }
    Text(
        text = stringResource(R.string.cook_screen_stays_on),
        color = ZorliftTheme.colors.mut,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.m),
    )
}

@Composable
private fun Timer(
    timer: TimerState,
    onUse: () -> Unit,
) {
    val colors = ZorliftTheme.colors
    val isOver = timer.phase == TimerState.Phase.OVER
    val ground = if (isOver) colors.food else colors.acc
    val text = if (isOver) colors.ink else colors.on
    val words: @Composable () -> Unit = {
        Column {
            Text(
                text =
                    stringResource(
                        when (timer.phase) {
                            TimerState.Phase.READY, TimerState.Phase.PAUSED -> R.string.cook_timer
                            TimerState.Phase.RUNNING -> R.string.cook_timer_running
                            TimerState.Phase.OVER -> R.string.cook_timer_over
                        },
                    ),
                color = text,
                modifier =
                    when (timer.phase) {
                        // The words of the step come first. A timer that waits is found after them.
                        TimerState.Phase.READY -> Modifier

                        TimerState.Phase.RUNNING, TimerState.Phase.PAUSED -> Modifier.spokenOnChange()

                        TimerState.Phase.OVER -> Modifier.spokenAtOnce()
                    },
            )
            val isRunning = timer.phase == TimerState.Phase.RUNNING
            val spoken = if (isRunning) spokenTimeLeft(timer.secondsLeft) else spokenDuration(timer.secondsLeft)
            Text(
                text = clock(timer.secondsLeft),
                style = ZorliftType.setNumber,
                color = text,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(top = Spacing.xs).semantics { contentDescription = spoken },
            )
        }
    }
    val button: @Composable () -> Unit = {
        Surface(
            onClick = onUse,
            shape = CircleShape,
            color = if (isOver) colors.ink else colors.on,
            contentColor = if (isOver) colors.bg else colors.acc,
            modifier = Modifier.asButton(),
        ) {
            Box(
                modifier = Modifier.heightIn(min = 54.dp).widthIn(min = 112.dp).padding(horizontal = Spacing.xxl),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text =
                        stringResource(
                            when (timer.phase) {
                                TimerState.Phase.READY -> R.string.cook_timer_start
                                TimerState.Phase.RUNNING -> R.string.cook_timer_pause
                                TimerState.Phase.PAUSED -> R.string.cook_timer_resume
                                TimerState.Phase.OVER -> R.string.cook_timer_reset
                            },
                        ),
                    style = ZorliftType.section,
                )
            }
        }
    }
    val card =
        Modifier
            .fillMaxWidth()
            .background(ground, RoundedCornerShape(Radius.hero))
            .padding(horizontal = Spacing.xxl, vertical = Spacing.screenEdge)
    if (isTight()) {
        Column(card, Arrangement.spacedBy(Spacing.m)) {
            words()
            button()
        }
    } else {
        Row(card, Arrangement.SpaceBetween, Alignment.CenterVertically) {
            words()
            button()
        }
    }
}

/** What goes on in an earlier step, such as the beans. It leads back there. */
@Composable
private fun OtherTimer(
    timer: TimerState,
    onClick: () -> Unit,
) {
    val isOver = timer.phase == TimerState.Phase.OVER
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(Radius.card),
        color = if (isOver) ZorliftTheme.colors.food else ZorliftTheme.colors.card,
        modifier = Modifier.fillMaxWidth().asButton(),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 52.dp).padding(horizontal = Spacing.xl, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val step = stringResource(R.string.cook_other_step, timer.step + 1)
            val over = stringResource(R.string.cook_timer_over)
            // Read out while the user is at another step, so it says which one is ready.
            val overThere = stringResource(R.string.cook_name_and_amount, step, over)
            Text(step, modifier = Modifier.weight(1f).then(if (isOver) Modifier.clearAndSetSemantics {} else Modifier))
            Text(
                text = if (isOver) over else clock(timer.secondsLeft),
                style = ZorliftType.section,
                modifier =
                    if (isOver) {
                        Modifier.spokenAtOnce().spoken(overThere)
                    } else {
                        Modifier.spoken(spokenTimeLeft(timer.secondsLeft))
                    },
            )
        }
    }
}

@Composable
private fun ColumnScope.Finished(
    state: CookState,
    onAdd: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DishPicture(state.recipe, 200.dp, Modifier.padding(top = Spacing.xxl))
        PageHeading(
            text = stringResource(R.string.cook_enjoy),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 26.dp),
        )
        val serving = state.recipe.serving
        if (serving.kcalTenths != null && serving.proteinMilligrams != null) {
            Text(
                text =
                    stringResource(
                        R.string.cook_one_serving,
                        kcalText(serving.kcalTenths),
                        gramsText(serving.proteinMilligrams),
                    ),
                style = ZorliftType.sub,
                color = ZorliftTheme.colors.mut,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = Spacing.s).widthIn(max = 300.dp),
            )
        }
    }
    if (state.saveFailed) ChangeFailed(Modifier.padding(bottom = Spacing.s))
    MainButton(
        text = stringResource(R.string.cook_add, stringResource(state.meal.label).lowercase()),
        onClick = onAdd,
        large = true,
        modifier = Modifier.fillMaxWidth(),
    )
    PlainButton(stringResource(R.string.cook_back_to_recipe), onClose, Modifier.fillMaxWidth())
}
