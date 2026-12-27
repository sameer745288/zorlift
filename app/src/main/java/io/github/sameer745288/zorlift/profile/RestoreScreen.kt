package io.github.sameer745288.zorlift.profile

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.ProgressRing
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.backup.BackupCounts

/** Any file, because Android does not know what a `.zorlift` file is. */
internal val BackupTypes = arrayOf("*/*")

@Composable
fun RestoreScreen(
    source: String,
    onClose: () -> Unit,
    onOtherFile: (source: String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RestoreViewModel =
        hiltViewModel<RestoreViewModel, RestoreViewModel.Factory>(creationCallback = { it.create(source) }),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val cancel = { if (viewModel.cancel()) onClose() }
    Surface(modifier.fillMaxSize()) {
        when (val current = state) {
            RestoreState.Opening -> {}

            is RestoreState.Restoring -> {
                BackHandler(onBack = cancel)
                Restoring(current, onCancel = cancel)
            }

            is RestoreState.Restored -> {
                BackHandler(onBack = onDone)
                Restored(current.counts, onDone)
            }

            is RestoreState.NotRestored -> {
                NotRestored(current.problem, onOtherFile, onClose)
            }
        }
    }
}

@Composable
private fun Restoring(
    state: RestoreState.Restoring,
    onCancel: () -> Unit,
) = Page(
    buttons = {
        if (state.canCancel) PlainButton(stringResource(R.string.cancel), onCancel, Modifier.fillMaxWidth())
    },
) {
    val percent = state.progress.percent
    ProgressRing(percent / 100f, size = 220.dp, stroke = 24.dp, color = ZorliftTheme.colors.acc) {
        Text(stringResource(R.string.restore_percent, percent), style = ZorliftType.setNumber)
    }
    Title(stringResource(R.string.restore_running))
    Explanation(stringResource(R.string.restore_running_text, shortDate(state.createdAt, state.today)))
    Counts(state.total, done = state.progress.done)
}

@Composable
private fun Restored(
    counts: BackupCounts,
    onDone: () -> Unit,
) = Page(
    buttons = { StrongButton(stringResource(R.string.restore_go_on), onDone, Modifier.fillMaxWidth(), large = true) },
) {
    ProgressRing(1f, size = 220.dp, stroke = 24.dp, color = ZorliftTheme.colors.acc) {
        Icon(
            painter = painterResource(R.drawable.ic_check),
            contentDescription = null,
            tint = ZorliftTheme.colors.hi,
            modifier = Modifier.size(100.dp),
        )
    }
    Title(stringResource(R.string.restore_done))
    Explanation(stringResource(R.string.restore_done_text))
    Counts(counts, done = counts)
}

@Composable
private fun NotRestored(
    problem: RestoreProblem,
    onOtherFile: (source: String) -> Unit,
    onClose: () -> Unit,
) {
    val picker =
        rememberLauncherForActivityResult(OpenDocument()) { uri -> if (uri != null) onOtherFile(uri.toString()) }
    Page(
        buttons = {
            StrongButton(
                text = stringResource(R.string.restore_other_file),
                onClick = {
                    try {
                        picker.launch(BackupTypes)
                    } catch (_: ActivityNotFoundException) {
                        // This phone has nothing to choose a file with, so there is no other file.
                        onClose()
                    }
                },
                large = true,
                modifier = Modifier.fillMaxWidth(),
            )
            PlainButton(stringResource(R.string.restore_back), onClose, Modifier.fillMaxWidth())
        },
    ) {
        Box(
            modifier = Modifier.size(130.dp).background(ZorliftTheme.colors.water, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_download), contentDescription = null, modifier = Modifier.size(62.dp))
        }
        val (title, text) =
            when (problem) {
                RestoreProblem.NOT_A_BACKUP -> R.string.restore_other to R.string.restore_other_text
                RestoreProblem.DAMAGED -> R.string.restore_damaged to R.string.restore_damaged_text
                RestoreProblem.TOO_NEW -> R.string.restore_new to R.string.restore_new_text
                RestoreProblem.CANNOT_OPEN -> R.string.restore_closed to R.string.restore_closed_text
                RestoreProblem.NOT_SAVED -> R.string.restore_full to R.string.restore_full_text
            }
        Title(stringResource(title))
        Explanation(stringResource(text))
    }
}

/** The content sits in the middle and scrolls when it has to. */
@Composable
private fun Page(
    buttons: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) = Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = Spacing.screenEdge)) {
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(vertical = Spacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
    Column(
        modifier = Modifier.padding(vertical = Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
        content = buttons,
    )
}

@Composable
private fun Title(text: String) =
    Text(
        text = text,
        style = ZorliftType.heading,
        textAlign = TextAlign.Center,
        modifier =
            Modifier.padding(top = 32.dp).semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
    )

@Composable
private fun Explanation(text: String) =
    Text(
        text = text,
        color = ZorliftTheme.colors.mut,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = Spacing.s).widthIn(max = 320.dp),
    )

/** Leaves out what the backup does not have. */
@Composable
private fun Counts(
    total: BackupCounts,
    done: BackupCounts,
) {
    val rows =
        listOf(
            Triple(R.string.restore_workouts, done.workouts, total.workouts),
            Triple(R.string.restore_routines, done.routines, total.routines),
            Triple(R.string.restore_weigh_ins, done.weighIns, total.weighIns),
        ).filter { it.third > 0 }
    if (rows.isEmpty()) return
    Surface(
        shape = RoundedCornerShape(Radius.cardLarge),
        color = ZorliftTheme.colors.card,
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.xxl),
    ) {
        Column(Modifier.padding(horizontal = Spacing.xl, vertical = 6.dp)) {
            rows.forEachIndexed { index, (name, count, all) ->
                if (index > 0) HorizontalDivider(color = ZorliftTheme.colors.line)
                CountRow(stringResource(name), count, all)
            }
        }
    }
}

@Composable
private fun CountRow(
    name: String,
    done: Int,
    total: Int,
) = Row(
    modifier = Modifier.heightIn(min = 56.dp).semantics(mergeDescendants = true) {},
    horizontalArrangement = Arrangement.spacedBy(Spacing.m),
    verticalAlignment = Alignment.CenterVertically,
) {
    val isDone = done == total
    Text(name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
    Text(
        text = if (isDone) total.toString() else stringResource(R.string.restore_count, done, total),
        color = ZorliftTheme.colors.mut,
    )
    if (isDone) {
        Box(
            modifier = Modifier.size(26.dp).background(ZorliftTheme.colors.acc, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = ZorliftTheme.colors.on) }
    } else {
        ProgressRing(done.toFloat() / total, size = 26.dp, stroke = 4.dp, color = ZorliftTheme.colors.hi)
    }
}
