package io.github.sameer745288.zorlift.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.NameField
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.routine.EditorPage

@Composable
fun NameScreen(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NameViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        LaunchedEffect(current.isDone) { if (current.isDone) onClose() }
        var name by rememberSaveable { mutableStateOf(current.saved) }
        EditorPage(
            onBack = onClose,
            action = {},
            button = {
                if (current.saveFailed) {
                    ZorliftCard(
                        color = ZorliftTheme.colors.food,
                        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Assertive },
                    ) { Text(stringResource(R.string.past_not_saved)) }
                }
                StrongButton(
                    text = stringResource(R.string.name_continue),
                    onClick = { viewModel.save(name) },
                    large = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (current.saved.isEmpty()) {
                    PlainButton(stringResource(R.string.name_skip), onClose, Modifier.fillMaxWidth())
                }
            },
        ) {
            Text(
                text = stringResource(R.string.name_title),
                style = ZorliftType.title,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.name_text),
                color = ZorliftTheme.colors.mut,
                modifier = Modifier.padding(top = 6.dp),
            )
            Column(Modifier.padding(top = 32.dp)) {
                NameField(
                    label = stringResource(R.string.name_label),
                    name = name,
                    onName = { name = it },
                    startsTyping = true,
                )
            }
        }
    }
}
