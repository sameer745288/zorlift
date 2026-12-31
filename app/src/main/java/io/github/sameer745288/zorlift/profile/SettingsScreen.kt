package io.github.sameer745288.zorlift.profile

import android.content.ActivityNotFoundException
import android.icu.text.ListFormatter
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.LinkRow
import io.github.sameer745288.zorlift.LocalUnits
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.SwitchRow
import io.github.sameer745288.zorlift.body.NotSaved
import io.github.sameer745288.zorlift.designsystem.CardButton
import io.github.sameer745288.zorlift.designsystem.PageHeading
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.QuestionSheet
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.domain.backup.BackupCounts
import io.github.sameer745288.zorlift.domain.settings.Look
import io.github.sameer745288.zorlift.domain.settings.LookAndFeel
import io.github.sameer745288.zorlift.domain.settings.WeightUnit
import io.github.sameer745288.zorlift.symbol
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(
    /** A backup that was chosen elsewhere. */
    source: String?,
    onBack: () -> Unit,
    onRestore: (source: String) -> Unit,
    onUnits: () -> Unit,
    onLicences: () -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // No type of its own, because Android would add a second ending to the name.
    val picker =
        rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { uri ->
            if (uri != null) viewModel.backUp(uri.toString())
        }
    val opener =
        rememberLauncherForActivityResult(OpenDocument()) { uri ->
            if (uri != null) viewModel.chooseBackup(uri.toString())
        }
    val backUp = {
        try {
            picker.launch(viewModel.fileName())
        } catch (_: ActivityNotFoundException) {
            viewModel.noPlaceToSave()
        }
    }
    val sheetPicker = { sheet: Spreadsheet, launcher: ActivityResultLauncher<String> ->
        try {
            launcher.launch(viewModel.fileName(sheet))
        } catch (_: ActivityNotFoundException) {
            viewModel.noPlaceToExport()
        }
    }
    val workoutsPicker =
        rememberLauncherForActivityResult(CreateDocument("text/csv")) { uri ->
            if (uri != null) viewModel.export(Spreadsheet.WORKOUTS, uri.toString())
        }
    val bodyPicker =
        rememberLauncherForActivityResult(CreateDocument("text/csv")) { uri ->
            if (uri != null) viewModel.export(Spreadsheet.BODY, uri.toString())
        }
    var isSourceUsed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(source) {
        if (source != null && !isSourceUsed) viewModel.chooseBackup(source)
        isSourceUsed = true
    }
    val currentOnRestore by rememberUpdatedState(onRestore)
    LaunchedEffect(viewModel) { viewModel.restores.collect { currentOnRestore(it) } }
    val currentOnDeleted by rememberUpdatedState(onDeleted)
    LaunchedEffect(viewModel) { viewModel.deleted.collect { currentOnDeleted() } }
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        Column(
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.screenEdge, end = Spacing.screenEdge, bottom = Spacing.xxl),
        ) {
            BackButton(onBack)
            PageHeading(stringResource(R.string.settings_title))
            val lookAndFeel = current.lookAndFeel
            LookChips(lookAndFeel.look, onSelect = { viewModel.change(lookAndFeel.copy(look = it)) })
            TrainingCard(lookAndFeel, onUnits, viewModel::change)
            if (current.lookNotSaved) NotSaved(Modifier.padding(top = Spacing.m))
            BackupCard(
                state = current,
                onBackUp = backUp,
                onRestore = {
                    try {
                        opener.launch(BackupTypes)
                    } catch (_: ActivityNotFoundException) {
                        viewModel.noPlaceToSave()
                    }
                },
            )
            ExportCard(
                onWorkouts = { sheetPicker(Spreadsheet.WORKOUTS, workoutsPicker) },
                onBody = { sheetPicker(Spreadsheet.BODY, bodyPicker) },
            )
            ExportOutcome(current.export)
            LinkCard {
                LinkRow(
                    icon = null,
                    title = stringResource(R.string.settings_licences),
                    text = stringResource(R.string.settings_licences_text),
                    onClick = onLicences,
                )
            }
            LinkCard {
                LinkRow(
                    icon = null,
                    title = stringResource(R.string.settings_delete),
                    text = stringResource(R.string.settings_delete_text),
                    onClick = viewModel::askToDelete,
                )
            }
            Text(
                text = stringResource(R.string.settings_version, current.version),
                color = ZorliftTheme.colors.mut,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.xl),
            )
            Text(
                text = stringResource(R.string.settings_made_by),
                color = ZorliftTheme.colors.mut,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        current.replace?.let { ReplaceQuestion(it, current, backUp, viewModel) }
        current.delete?.let {
            if (it.isLastQuestion) {
                LastQuestion(
                    it,
                    current,
                    viewModel,
                )
            } else {
                DeleteQuestion(it, current, backUp, viewModel)
            }
        }
    }
}

@Composable
private fun ReplaceQuestion(
    replace: Replace,
    state: SettingsState,
    onBackUp: () -> Unit,
    viewModel: SettingsViewModel,
) {
    val isSaving = state.progress == BackupProgress.Saving
    QuestionSheet(
        title = stringResource(R.string.replace_title),
        text =
            stringResource(
                R.string.replace_text,
                countsText(replace.onPhone),
                shortDate(replace.createdAt, state.today),
                countsText(replace.inBackup),
            ),
        onDismiss = viewModel::keepEverything,
    ) {
        BackupOutcome(state.progress)
        StrongButton(
            text = stringResource(if (isSaving) R.string.backup_saving else R.string.replace_back_up_first),
            onClick = onBackUp,
            enabled = !isSaving,
            large = true,
            modifier = Modifier.fillMaxWidth(),
        )
        QuietButton(
            text = stringResource(R.string.replace_confirm),
            onClick = viewModel::replaceEverything,
            enabled = !isSaving,
            large = true,
            modifier = Modifier.fillMaxWidth(),
        )
        PlainButton(stringResource(R.string.cancel), viewModel::keepEverything, Modifier.fillMaxWidth())
    }
}

@Composable
private fun DeleteQuestion(
    delete: Delete,
    state: SettingsState,
    onBackUp: () -> Unit,
    viewModel: SettingsViewModel,
) {
    val isSaving = state.progress == BackupProgress.Saving
    val onPhone = stringResource(R.string.delete_on_phone, countsText(delete.onPhone))
    val lastBackup = state.lastBackup
    val copy =
        if (lastBackup == null) {
            stringResource(R.string.delete_no_copy)
        } else {
            stringResource(R.string.delete_last_backup, shortDate(lastBackup, state.today))
        }
    QuestionSheet(
        title = stringResource(R.string.delete_title),
        text = "$onPhone $copy",
        onDismiss = viewModel::keepEverything,
    ) {
        BackupOutcome(state.progress)
        StrongButton(
            text = stringResource(if (isSaving) R.string.backup_saving else R.string.delete_back_up_first),
            onClick = onBackUp,
            enabled = !isSaving,
            large = true,
            modifier = Modifier.fillMaxWidth(),
        )
        QuietButton(
            text = stringResource(R.string.delete_without_backup),
            onClick = viewModel::goOnDeleting,
            enabled = !isSaving,
            large = true,
            modifier = Modifier.fillMaxWidth(),
        )
        PlainButton(stringResource(R.string.delete_keep), viewModel::keepEverything, Modifier.fillMaxWidth())
    }
}

@Composable
private fun LastQuestion(
    delete: Delete,
    state: SettingsState,
    viewModel: SettingsViewModel,
) = QuestionSheet(
    title = stringResource(R.string.delete_sure),
    text = stringResource(R.string.delete_sure_text),
    onDismiss = viewModel::keepEverything,
) {
    if (delete.hasFailed) {
        Result(stringResource(R.string.delete_failed), isProblem = true, Modifier)
    } else {
        // Says that the backup is there, when the user made one just now.
        BackupOutcome(state.progress)
    }
    StrongButton(
        text = stringResource(R.string.delete_keep),
        onClick = viewModel::keepEverything,
        enabled = !delete.isDeleting,
        large = true,
        modifier = Modifier.fillMaxWidth(),
    )
    QuietButton(
        text = stringResource(if (delete.isDeleting) R.string.delete_running else R.string.delete_confirm),
        onClick = viewModel::deleteEverything,
        enabled = !delete.isDeleting,
        large = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ExportCard(
    onWorkouts: () -> Unit,
    onBody: () -> Unit,
) = LinkCard {
    LinkRow(
        icon = null,
        title = stringResource(R.string.settings_export_workouts),
        text = stringResource(R.string.settings_export_workouts_text),
        onClick = onWorkouts,
    )
    HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
    LinkRow(
        icon = null,
        title = stringResource(R.string.settings_export_body),
        text = stringResource(R.string.settings_export_body_text),
        onClick = onBody,
    )
}

@Composable
private fun LinkCard(content: @Composable ColumnScope.() -> Unit) =
    Surface(
        shape = RoundedCornerShape(Radius.cardLarge),
        color = ZorliftTheme.colors.card,
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.xl),
    ) { Column(Modifier.padding(vertical = 6.dp), content = content) }

@Composable
private fun LookChips(
    selected: Look,
    onSelect: (Look) -> Unit,
) {
    Text(
        text = stringResource(R.string.settings_look),
        style = ZorliftType.section,
        modifier = Modifier.padding(top = Spacing.xl, bottom = Spacing.m).semantics { heading() },
    )
    FlowRow(
        modifier = Modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Look.entries.forEach { look ->
            val name =
                when (look) {
                    Look.LIGHT -> R.string.settings_light
                    Look.DARK -> R.string.settings_dark
                    Look.MATCH_PHONE -> R.string.settings_match_phone
                }
            ZorliftChip(stringResource(name), selected = look == selected, onClick = { onSelect(look) })
        }
    }
}

@Composable
private fun TrainingCard(
    lookAndFeel: LookAndFeel,
    onUnits: () -> Unit,
    onChange: (LookAndFeel) -> Unit,
) = Surface(
    shape = RoundedCornerShape(Radius.cardLarge),
    color = ZorliftTheme.colors.card,
    modifier = Modifier.padding(top = Spacing.xl),
) {
    Column(Modifier.padding(vertical = 6.dp)) {
        UnitsRow(onUnits)
        HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
        SwitchRow(
            title = stringResource(R.string.settings_vibrate),
            text = stringResource(R.string.settings_vibrate_text),
            isOn = lookAndFeel.vibratesAfterRest,
            onChange = { onChange(lookAndFeel.copy(vibratesAfterRest = it)) },
        )
        HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
        SwitchRow(
            title = stringResource(R.string.settings_larger_numbers),
            text = stringResource(R.string.settings_larger_numbers_text),
            isOn = lookAndFeel.largerNumbers,
            onChange = { onChange(lookAndFeel.copy(largerNumbers = it)) },
        )
    }
}

@Composable
private fun UnitsRow(onClick: () -> Unit) {
    val units = LocalUnits.current
    val title =
        if (units.weights == WeightUnit.KILOGRAMS) R.string.settings_kilograms else R.string.settings_pounds
    val plates = if (units.plates == units.weights) R.string.settings_plates_too else R.string.settings_plates
    FlowRow(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = Spacing.xl, vertical = Spacing.s),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(stringResource(title), style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
            Text(stringResource(plates, units.plates.symbol()), color = ZorliftTheme.colors.mut)
        }
        Text(stringResource(R.string.settings_change), color = ZorliftTheme.colors.mut)
    }
}

@Composable
private fun BackupCard(
    state: SettingsState,
    onBackUp: () -> Unit,
    onRestore: () -> Unit,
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
            // Below each other in large text, or the words break in the middle.
            val isLarge = isTight()
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.l),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                val width = if (isLarge) Modifier.fillMaxWidth() else Modifier.weight(1f)
                StrongButton(
                    text = stringResource(if (isSaving) R.string.backup_saving else R.string.backup_now),
                    onClick = onBackUp,
                    enabled = !isSaving,
                    modifier = width,
                )
                CardButton(
                    text = stringResource(R.string.restore),
                    onClick = onRestore,
                    enabled = !isSaving,
                    modifier = width,
                )
            }
        }
    }
    // The question shows it while it is open.
    if (state.replace == null && state.delete == null) BackupOutcome(state.progress, Modifier.padding(top = Spacing.m))
}

@Composable
private fun BackupOutcome(
    progress: BackupProgress,
    modifier: Modifier = Modifier,
) {
    when (progress) {
        is BackupProgress.Saved -> {
            Result(stringResource(R.string.backup_saved, countsText(progress.backup)), isProblem = false, modifier)
        }

        BackupProgress.NotSaved -> {
            Result(stringResource(R.string.backup_failed), isProblem = true, modifier)
        }

        BackupProgress.None, BackupProgress.Saving -> {}
    }
}

@Composable
private fun ExportOutcome(export: ExportProgress) {
    val modifier = Modifier.padding(top = Spacing.m)
    when (export) {
        is ExportProgress.Saved -> {
            val lines =
                when (export.sheet) {
                    Spreadsheet.WORKOUTS -> R.plurals.export_sets
                    Spreadsheet.BODY -> R.plurals.export_measurements
                }
            val text =
                if (export.lines == 0) {
                    stringResource(R.string.export_empty)
                } else {
                    stringResource(R.string.backup_saved, pluralStringResource(lines, export.lines, export.lines))
                }
            Result(text, isProblem = false, modifier)
        }

        ExportProgress.NotSaved -> {
            Result(stringResource(R.string.export_failed), isProblem = true, modifier)
        }

        ExportProgress.None, ExportProgress.Saving -> {}
    }
}

@Composable
private fun Result(
    text: String,
    isProblem: Boolean,
    modifier: Modifier,
) = ZorliftCard(
    color = if (isProblem) ZorliftTheme.colors.food else ZorliftTheme.colors.card,
    modifier =
        modifier.fillMaxWidth().semantics {
            liveRegion = if (isProblem) LiveRegionMode.Assertive else LiveRegionMode.Polite
        },
) { Text(text) }

/** For example "14 workouts, 3 routines, and 6 weigh-ins". Leaves out what is not there. */
@Composable
private fun countsText(counts: BackupCounts): String {
    val parts =
        listOf(
            R.plurals.backup_workouts to counts.workouts,
            R.plurals.backup_routines to counts.routines,
            R.plurals.backup_weigh_ins to counts.weighIns,
        ).filter { (_, count) -> count > 0 }.map { (name, count) -> pluralStringResource(name, count, count) }
    if (parts.isEmpty()) return stringResource(R.string.backup_nothing)
    return ListFormatter.getInstance(LocalConfiguration.current.locales[0]).format(parts)
}

/** For example "Last backup 20 December". */
@Composable
internal fun lastBackupText(
    date: LocalDate?,
    today: LocalDate,
): String {
    if (date == null) return stringResource(R.string.backup_never)
    return stringResource(R.string.backup_last, shortDate(date, today))
}

/** For example "20 December". The year only shows when it is another one. */
@Composable
internal fun shortDate(
    date: LocalDate,
    today: LocalDate,
): String {
    val locale = LocalConfiguration.current.locales[0]
    val parts = if (date.year == today.year) "dMMMM" else "dMMMMyyyy"
    val pattern = DateFormat.getBestDateTimePattern(locale, parts)
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}
