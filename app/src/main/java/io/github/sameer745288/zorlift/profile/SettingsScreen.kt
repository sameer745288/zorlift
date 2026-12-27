package io.github.sameer745288.zorlift.profile

import android.content.ActivityNotFoundException
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.domain.backup.BackupCounts
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // No type of its own, because Android would add a second ending to the name.
    val picker =
        rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { uri ->
            if (uri != null) viewModel.backUp(uri.toString())
        }
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        Column(
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.screenEdge, end = Spacing.screenEdge, bottom = Spacing.xxl),
        ) {
            BackButton(onBack)
            Text(
                text = stringResource(R.string.settings_title),
                style = ZorliftType.title,
                modifier = Modifier.semantics { heading() },
            )
            BackupCard(
                state = current,
                onBackUp = {
                    try {
                        picker.launch(viewModel.fileName())
                    } catch (_: ActivityNotFoundException) {
                        viewModel.noPlaceToSave()
                    }
                },
            )
            Text(
                text = stringResource(R.string.settings_version, current.version),
                color = ZorliftTheme.colors.mut,
                modifier = Modifier.padding(top = Spacing.xxl),
            )
        }
    }
}

@Composable
private fun BackupCard(
    state: SettingsState,
    onBackUp: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(Radius.cardLarge),
        color = ZorliftTheme.colors.water,
        contentColor = ZorliftTheme.colors.ink,
        modifier = Modifier.padding(top = Spacing.xl),
    ) {
        Column(Modifier.padding(22.dp)) {
            Text(
                text = stringResource(R.string.backup_title),
                style = ZorliftType.section,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.backup_text), Modifier.padding(top = 6.dp))
            Text(lastBackupText(state.lastBackup, state.today), Modifier.padding(top = 6.dp))
            Text(stringResource(R.string.backup_not_locked), Modifier.padding(top = 6.dp))
            val isSaving = state.progress == BackupProgress.Saving
            StrongButton(
                text = stringResource(if (isSaving) R.string.backup_saving else R.string.backup_now),
                onClick = onBackUp,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.l),
            )
        }
    }
    when (val progress = state.progress) {
        is BackupProgress.Saved -> {
            Result(savedText(progress.backup), isProblem = false)
        }

        BackupProgress.NotSaved -> {
            Result(stringResource(R.string.backup_failed), isProblem = true)
        }

        BackupProgress.None, BackupProgress.Saving -> {}
    }
}

@Composable
private fun Result(
    text: String,
    isProblem: Boolean,
) = ZorliftCard(
    color = if (isProblem) ZorliftTheme.colors.food else ZorliftTheme.colors.card,
    modifier =
        Modifier.fillMaxWidth().padding(top = Spacing.m).semantics {
            liveRegion = if (isProblem) LiveRegionMode.Assertive else LiveRegionMode.Polite
        },
) { Text(text) }

@Composable
private fun savedText(backup: BackupCounts): String {
    val workouts = pluralStringResource(R.plurals.backup_workouts, backup.workouts, backup.workouts)
    if (backup.weighIns == 0) return stringResource(R.string.backup_saved, workouts)
    val weighIns = pluralStringResource(R.plurals.backup_weigh_ins, backup.weighIns, backup.weighIns)
    return stringResource(R.string.backup_saved_two, workouts, weighIns)
}

/** For example "Last backup 20 December". The year only shows when it is another one. */
@Composable
internal fun lastBackupText(
    date: LocalDate?,
    today: LocalDate,
): String {
    if (date == null) return stringResource(R.string.backup_never)
    val locale = LocalConfiguration.current.locales[0]
    val parts = if (date.year == today.year) "dMMMM" else "dMMMMyyyy"
    val pattern = DateFormat.getBestDateTimePattern(locale, parts)
    return stringResource(R.string.backup_last, date.format(DateTimeFormatter.ofPattern(pattern, locale)))
}
