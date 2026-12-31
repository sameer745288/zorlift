package io.github.sameer745288.zorlift.profile

import android.icu.text.BreakIterator
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.LinkRow
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.budget.wholeRupees
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.SmallCardButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.equipment.equipmentText
import io.github.sameer745288.zorlift.goal.aimText
import io.github.sameer745288.zorlift.goal.trainingText

@Composable
fun ProfileScreen(
    onName: () -> Unit,
    onInsights: () -> Unit,
    onRecords: () -> Unit,
    onBody: () -> Unit,
    onGoal: () -> Unit,
    onEquipment: () -> Unit,
    onBudget: () -> Unit,
    onReminders: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.screenEdge, vertical = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            state?.let {
                Header(it.name, trainingText(it.aim.goal, it.trainingDays), onName)
                Tiles(it)
            }
            Links {
                LinkRow(
                    icon = R.drawable.ic_insights,
                    title = stringResource(R.string.insights_title),
                    text = stringResource(R.string.profile_insights),
                    onClick = onInsights,
                )
                HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
                LinkRow(
                    icon = R.drawable.ic_star,
                    title = stringResource(R.string.records_title),
                    text = stringResource(R.string.profile_records),
                    onClick = onRecords,
                )
                HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
                LinkRow(
                    icon = R.drawable.ic_ruler,
                    title = stringResource(R.string.body_title),
                    text = stringResource(R.string.profile_body),
                    onClick = onBody,
                )
            }
            Links {
                LinkRow(
                    icon = R.drawable.ic_goal,
                    title = stringResource(R.string.profile_goal),
                    text = state?.let { aimText(it.aim) }.orEmpty(),
                    onClick = onGoal,
                )
                HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
                LinkRow(
                    icon = R.drawable.ic_equipment_dumbbells,
                    title = stringResource(R.string.profile_equipment),
                    text = state?.let { equipmentText(it.equipment) }.orEmpty(),
                    onClick = onEquipment,
                )
                HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
                LinkRow(
                    icon = R.drawable.ic_rupee,
                    title = stringResource(R.string.budget_title),
                    text =
                        state
                            ?.let {
                                it.rupeesAMonth?.let { rupees ->
                                    stringResource(R.string.budget_a_month, wholeRupees(rupees))
                                } ?: stringResource(R.string.budget_not_set)
                            }.orEmpty(),
                    onClick = onBudget,
                )
                HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
                LinkRow(
                    icon = R.drawable.ic_clock,
                    title = stringResource(R.string.reminders_title),
                    text = stringResource(R.string.profile_reminders),
                    onClick = onReminders,
                )
                HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
                LinkRow(
                    icon = R.drawable.ic_settings,
                    title = stringResource(R.string.profile_settings),
                    text = state?.let { lastBackupText(it.lastBackup, it.today) }.orEmpty(),
                    onClick = onSettings,
                )
            }
        }
    }
}

@Composable
private fun Links(content: @Composable ColumnScope.() -> Unit) =
    Surface(
        shape = RoundedCornerShape(Radius.cardLarge),
        color = ZorliftTheme.colors.card,
        modifier = Modifier.fillMaxWidth(),
    ) { Column(Modifier.padding(vertical = 6.dp), content = content) }

@Composable
private fun Header(
    name: String?,
    /** What the user trains for and how often. */
    training: String?,
    onName: () -> Unit,
) {
    if (name == null) {
        Column {
            Text(
                text = stringResource(R.string.profile_title),
                style = ZorliftType.title,
                modifier = Modifier.semantics { heading() },
            )
            Training(training)
            Spacer(Modifier.height(Spacing.l))
            SmallCardButton(stringResource(R.string.home_add_name), onClick = onName)
        }
        return
    }
    val change = stringResource(R.string.profile_change_name)
    Row(
        modifier =
            Modifier
                .clip(RoundedCornerShape(Radius.cardLarge))
                .clickable(onClickLabel = change, role = Role.Button, onClick = onName)
                .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(74.dp).background(ZorliftTheme.colors.acc, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = name.firstLetter(),
                style = ZorliftType.title,
                color = ZorliftTheme.colors.on,
                modifier = Modifier.clearAndSetSemantics {},
            )
        }
        Column(Modifier.weight(1f)) {
            Text(name, style = ZorliftType.title, modifier = Modifier.semantics { heading() })
            Training(training)
        }
    }
}

@Composable
private fun Training(text: String?) {
    if (text != null) Text(text, color = ZorliftTheme.colors.mut, modifier = Modifier.padding(top = 4.dp))
}

/** A letter can take more than one character, for example in Hindi or in an emoji. */
private fun String.firstLetter(): String {
    val letters = BreakIterator.getCharacterInstance().also { it.setText(this) }
    return substring(0, letters.next().coerceAtLeast(0)).uppercase()
}
