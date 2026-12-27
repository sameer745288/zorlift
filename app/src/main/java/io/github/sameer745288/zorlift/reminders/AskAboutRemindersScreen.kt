package io.github.sameer745288.zorlift.reminders

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.routine.Question

/** Comes once, after the first plan, because only then is there something to remind of. */
@Composable
fun AskAboutRemindersScreen(
    onYes: () -> Unit,
    onNo: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AskAboutRemindersViewModel = hiltViewModel(),
) {
    val answer by viewModel.answer.collectAsStateWithLifecycle()
    LaunchedEffect(answer) {
        when (answer) {
            true -> {
                onYes()
            }

            false -> {
                onNo()
            }

            null -> {}
        }
    }
    BackHandler { viewModel.answer(isYes = false) }
    val askAndroid =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), viewModel::answer)
    val androidAsks = !viewModel.isAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    Surface(modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().padding(horizontal = Spacing.screenEdge, vertical = Spacing.xxl)) {
            Question(androidAsks, Modifier.weight(1f).verticalScroll(rememberScrollState()))
            StrongButton(
                text = stringResource(R.string.ask_reminders_yes),
                onClick = {
                    if (androidAsks) {
                        askAndroid.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.answer(isYes = true)
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.m),
            )
            PlainButton(
                text = stringResource(R.string.ask_reminders_no),
                onClick = { viewModel.answer(isYes = false) },
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.s),
            )
        }
    }
}

@Composable
private fun Question(
    androidAsks: Boolean,
    modifier: Modifier = Modifier,
) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Box(
        modifier =
            Modifier
                .padding(top = 48.dp, bottom = 32.dp)
                .size(164.dp)
                .background(ZorliftTheme.colors.acc, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bell),
            contentDescription = null,
            tint = ZorliftTheme.colors.on,
            modifier = Modifier.size(84.dp),
        )
    }
    Text(
        text = stringResource(R.string.ask_reminders_title),
        style = ZorliftType.title,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
    )
    Text(
        text = stringResource(R.string.ask_reminders_text),
        style = ZorliftType.sub,
        color = ZorliftTheme.colors.mut,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = Spacing.m).widthIn(max = 330.dp),
    )
    Surface(
        shape = RoundedCornerShape(Radius.cardLarge),
        color = ZorliftTheme.colors.card,
        modifier = Modifier.fillMaxWidth().padding(top = 28.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = Spacing.screenEdge, vertical = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Promise(stringResource(R.string.ask_reminders_two))
            Promise(stringResource(R.string.ask_reminders_quiet))
            Promise(stringResource(R.string.ask_reminders_kind))
        }
    }
    if (androidAsks) {
        Text(
            text = stringResource(R.string.ask_reminders_android),
            color = ZorliftTheme.colors.mut,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.l),
        )
    }
}

@Composable
private fun Promise(text: String) =
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(22.dp).background(ZorliftTheme.colors.acc, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = ZorliftTheme.colors.on,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(text, style = ZorliftType.sub)
    }
