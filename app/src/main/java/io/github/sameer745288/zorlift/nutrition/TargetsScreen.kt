package io.github.sameer745288.zorlift.nutrition

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.routine.EditorPage

@Composable
fun TargetsScreen(
    onClose: () -> Unit,
    onGoal: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TargetsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        LaunchedEffect(current.isDone) { if (current.isDone) onClose() }
        val page = current.draft.page
        val onBack = { if (!viewModel.back()) onClose() }
        BackHandler(enabled = page != TargetsPage.QUESTIONS, onBack = onBack)
        // Every page starts at its top.
        key(page) {
            when (page) {
                TargetsPage.QUESTIONS -> TargetQuestions(current, viewModel, onBack)
                TargetsPage.RESULT -> TargetResult(current, viewModel, onBack, onGoal)
                TargetsPage.OWN -> OwnTargets(current, viewModel, onBack)
                TargetsPage.TOO_YOUNG -> TooYoung(current, viewModel, onBack)
            }
        }
    }
}

@Composable
private fun TooYoung(
    state: TargetsState,
    viewModel: TargetsViewModel,
    onBack: () -> Unit,
) = EditorPage(
    onBack = onBack,
    action = {},
    button = {
        if (state.saveFailed) SaveFailed()
        StrongButton(
            text = stringResource(R.string.targets_go_without),
            onClick = viewModel::goWithoutTargets,
            large = true,
            modifier = Modifier.fillMaxWidth(),
        )
        PlainButton(stringResource(R.string.targets_change_age), onBack, Modifier.fillMaxWidth())
    },
) {
    PageTitle(stringResource(R.string.targets_too_young))
    PageText(stringResource(R.string.targets_too_young_text))
    ZorliftCard(color = ZorliftTheme.colors.water, modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
        Text(stringResource(R.string.targets_logging_works), style = ZorliftType.section)
        Text(stringResource(R.string.nutrition_nothing_text), modifier = Modifier.padding(top = 4.dp))
    }
}
