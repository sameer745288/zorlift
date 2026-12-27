package io.github.sameer745288.zorlift.body

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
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
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.SmallMainButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.UndoBar
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.body.MeasurementChange
import io.github.sameer745288.zorlift.domain.body.MeasurementKind
import io.github.sameer745288.zorlift.domain.body.WeightTrend
import io.github.sameer745288.zorlift.history.currentLocale
import io.github.sameer745288.zorlift.history.format
import io.github.sameer745288.zorlift.lengthNumber
import io.github.sameer745288.zorlift.lengthText
import io.github.sameer745288.zorlift.profile.shortDate
import io.github.sameer745288.zorlift.weightNumber
import io.github.sameer745288.zorlift.weightText
import java.time.LocalDate
import kotlin.math.abs

@Composable
fun BodyScreen(
    /** Opens the form at once. */
    startsAdding: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BodyViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var hasStarted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (startsAdding && !hasStarted) viewModel.add()
        hasStarted = true
    }
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        val adding = current.adding
        if (adding == null) {
            Body(current, viewModel, onBack)
        } else {
            AddEntry(adding, current.today, current.saveFailed, viewModel)
        }
    }
}

@Composable
private fun Body(
    state: BodyState,
    viewModel: BodyViewModel,
    onBack: () -> Unit,
) = Box(Modifier.fillMaxSize().safeDrawingPadding()) {
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            // Room for the undo bar below the last row.
            .padding(start = Spacing.screenEdge, end = Spacing.screenEdge, bottom = 96.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackButton(onBack)
            SmallMainButton(stringResource(R.string.body_add), viewModel::add)
        }
        Text(
            text = stringResource(R.string.body_title),
            style = ZorliftType.title,
            modifier = Modifier.semantics { heading() },
        )
        if (state.saveFailed) NotSaved(Modifier.padding(top = Spacing.l))
        WeightCard(state.weight, state.today)
        Measurements(state.measurements, state.today)
    }
    state.deleted?.let { deleted ->
        UndoBar(
            text = stringResource(R.string.body_deleted, kindName(deleted.kind), shortDate(deleted.date, state.today)),
            undo = stringResource(R.string.undo),
            onUndo = viewModel::undo,
            onGone = viewModel::forgetDeleted,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = Spacing.m),
        )
    }
}

@Composable
private fun WeightCard(
    weight: WeightTrend?,
    today: LocalDate,
) = Surface(
    shape = RoundedCornerShape(Radius.cardLarge),
    color = ZorliftTheme.colors.food,
    contentColor = ZorliftTheme.colors.ink,
    modifier = Modifier.fillMaxWidth().padding(top = Spacing.l),
) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
        if (weight == null) {
            Text(stringResource(R.string.body_no_weight), style = ZorliftType.card)
            Text(stringResource(R.string.body_no_weight_text), Modifier.padding(top = 4.dp))
        } else {
            Text(weightText(weight.grams, decimals = 1), style = ZorliftType.bigNumber)
            Text(weight.explanation(today), Modifier.padding(top = 4.dp))
            if (weight.points.size > 1) WeightChart(weight, today, Modifier.padding(top = Spacing.m))
        }
    }
}

/** Such as "7-day average, up 0.6 since 28 November". */
@Composable
internal fun WeightTrend.explanation(
    today: LocalDate,
    /** Leaves out that it is an average, and shortens the month. */
    isShort: Boolean = false,
): String {
    weighedOn?.let { return stringResource(R.string.body_weighed_on, shortDate(it, today)) }
    val change = change ?: return stringResource(R.string.body_average)
    val first = points.first().date
    val date = if (isShort) first.format("dMMM", currentLocale()) else shortDate(first, today)
    val since = stringResource(R.string.body_since_date, date)
    val difference = changeText(change, weightNumber(abs(change), decimals = 1))
    return if (isShort) "$difference $since" else stringResource(R.string.body_average_change, difference, since)
}

@Composable
private fun Measurements(
    changes: List<MeasurementChange>,
    today: LocalDate,
) = Column(Modifier.padding(top = Spacing.xxl), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
    // One date for all of them, or else each says its own.
    val since = changes.map { it.since }.distinct().singleOrNull()
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.body_measurements),
            style = ZorliftType.section,
            modifier = Modifier.semantics { heading() },
        )
        if (since != null) {
            Text(stringResource(R.string.body_since, shortDate(since, today)), color = ZorliftTheme.colors.mut)
        }
    }
    Surface(
        shape = RoundedCornerShape(Radius.cardLarge),
        color = ZorliftTheme.colors.card,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = Spacing.xl, vertical = 6.dp)) {
            if (changes.isEmpty()) {
                Text(
                    text = stringResource(R.string.body_nothing_measured),
                    color = ZorliftTheme.colors.mut,
                    modifier = Modifier.padding(vertical = Spacing.m),
                )
            }
            changes.forEachIndexed { index, change ->
                if (index > 0) HorizontalDivider(color = ZorliftTheme.colors.line)
                MeasurementRow(change, since = if (since == null) shortDate(change.since, today) else null)
            }
        }
    }
}

@Composable
private fun MeasurementRow(
    change: MeasurementChange,
    since: String?,
) = FlowRow(
    modifier =
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = Spacing.s)
            .semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalArrangement = Arrangement.Center,
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    val value = lengthText(change.value)
    val difference = change.change?.let { changeText(it, lengthNumber(abs(it))) }
    val sinceText = since?.let { stringResource(R.string.body_since_date, it) }
    Text(kindName(change.kind), fontWeight = FontWeight.SemiBold)
    Text(
        buildAnnotatedString {
            append(value)
            if (difference != null) {
                withStyle(SpanStyle(color = ZorliftTheme.colors.mut)) {
                    append(", ")
                    append(listOfNotNull(difference, sinceText).joinToString(" "))
                }
            }
        },
    )
}

/** Neutral words. Nobody but the user knows which way is good. */
@Composable
private fun changeText(
    change: Int,
    amount: String,
): String =
    when {
        change > 0 -> stringResource(R.string.body_up, amount)
        change < 0 -> stringResource(R.string.body_down, amount)
        else -> stringResource(R.string.body_no_change)
    }

@Composable
internal fun NotSaved(modifier: Modifier = Modifier) =
    ZorliftCard(
        color = ZorliftTheme.colors.food,
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
    ) { Text(stringResource(R.string.past_not_saved)) }

@get:StringRes
internal val MeasurementKind.label: Int
    get() =
        when (this) {
            MeasurementKind.WEIGHT -> R.string.body_weight
            MeasurementKind.CHEST -> R.string.body_chest
            MeasurementKind.WAIST -> R.string.body_waist
            MeasurementKind.UPPER_ARM -> R.string.body_upper_arm
            MeasurementKind.THIGH -> R.string.body_thigh
        }

@Composable
internal fun kindName(kind: MeasurementKind): String = stringResource(kind.label)
