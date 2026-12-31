package io.github.sameer745288.zorlift.progress

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PageHeading
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.spoken
import io.github.sameer745288.zorlift.history.currentLocale
import io.github.sameer745288.zorlift.history.format
import io.github.sameer745288.zorlift.profile.shortDate
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun RecordsScreen(
    onBack: () -> Unit,
    onExercise: (id: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecordsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        LazyColumn(
            modifier =
                Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                ),
            contentPadding =
                PaddingValues(
                    start = Spacing.screenEdge,
                    end = Spacing.screenEdge,
                    bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding() + Spacing.xxl,
                ),
        ) {
            item(key = "heading") {
                BackButton(onBack)
                PageHeading(stringResource(R.string.records_title))
            }
            state?.let { state ->
                item(key = "records") {
                    if (state.best.isEmpty()) {
                        NoRecords()
                    } else {
                        Text(
                            text = stringResource(R.string.records_count, state.count),
                            style = ZorliftType.sub,
                            color = ZorliftTheme.colors.mut,
                            modifier = Modifier.padding(top = 6.dp, bottom = Spacing.xl),
                        )
                        BestLifts(state, onExercise)
                    }
                }
                item(key = "milestones") { MilestoneBadges(state.milestones, Modifier.padding(top = 26.dp)) }
            }
        }
    }
}

@Composable
private fun NoRecords() =
    ZorliftCard(Modifier.fillMaxWidth().padding(top = Spacing.xl)) {
        Text(stringResource(R.string.records_nothing), style = ZorliftType.card)
        Text(
            text = stringResource(R.string.records_nothing_text),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = 4.dp),
        )
    }

@Composable
private fun BestLifts(
    state: RecordsState,
    onExercise: (String) -> Unit,
) = Surface(shape = RoundedCornerShape(Radius.cardLarge), color = ZorliftTheme.colors.card) {
    Column(Modifier.padding(vertical = 6.dp)) {
        state.best.forEachIndexed { index, record ->
            if (index > 0) {
                HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
            }
            FlowRow(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { onExercise(record.exerciseId) }
                        .padding(horizontal = Spacing.xl, vertical = Spacing.m),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.padding(end = Spacing.m)) {
                    Text(record.name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
                    Text(day(record.best.date, state.today), color = ZorliftTheme.colors.mut)
                }
                val set = record.best.set
                Text(set.inWords(), Modifier.spoken(set.spoken()), style = ZorliftType.card)
            }
        }
    }
}

/** For example "Today", "Monday" or "9 December". */
@Composable
private fun day(
    date: LocalDate,
    today: LocalDate,
): String =
    when (ChronoUnit.DAYS.between(date, today)) {
        0L -> stringResource(R.string.body_today)
        1L -> stringResource(R.string.body_yesterday)
        in 2L..6L -> date.format("EEEE", currentLocale())
        else -> shortDate(date, today)
    }
