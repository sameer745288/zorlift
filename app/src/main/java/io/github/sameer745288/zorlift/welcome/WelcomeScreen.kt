package io.github.sameer745288.zorlift.welcome

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import io.github.sameer745288.zorlift.DarkStatusBarIcons
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PageName
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.TiltedDumbbell
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.profile.BackupTypes

/** Only on a phone without any training. */
@Composable
fun WelcomeScreen(
    onStart: () -> Unit,
    onBackup: (source: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WelcomeViewModel = hiltViewModel(),
) {
    val opener =
        rememberLauncherForActivityResult(OpenDocument()) { uri -> if (uri != null) onBackup(uri.toString()) }
    var cannotOpen by rememberSaveable { mutableStateOf(false) }
    DarkStatusBarIcons()
    Surface(modifier.fillMaxSize()) {
        Column(Modifier.navigationBarsPadding()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Drawing()
                Column(Modifier.padding(horizontal = Spacing.screenEdge)) {
                    val title = stringResource(R.string.welcome_title)
                    PageName(title)
                    Text(
                        text = title,
                        style = ZorliftType.bigNumber,
                        modifier = Modifier.padding(top = 36.dp).semantics { heading() },
                    )
                    Text(
                        text = stringResource(R.string.welcome_text),
                        style = ZorliftType.sub,
                        color = ZorliftTheme.colors.mut,
                        modifier = Modifier.padding(top = Spacing.m),
                    )
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = Spacing.screenEdge, vertical = Spacing.m),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                if (cannotOpen) {
                    ZorliftCard(Modifier.fillMaxWidth(), color = ZorliftTheme.colors.food) {
                        Text(stringResource(R.string.welcome_no_files))
                    }
                }
                StrongButton(
                    text = stringResource(R.string.welcome_start),
                    onClick = {
                        viewModel.start()
                        onStart()
                    },
                    large = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                PlainButton(
                    text = stringResource(R.string.welcome_backup),
                    onClick = {
                        try {
                            opener.launch(BackupTypes)
                        } catch (_: ActivityNotFoundException) {
                            cannotOpen = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Reaches behind the clock of the phone. Smaller in large text, so that the words stay on the screen. */
@Composable
private fun Drawing() {
    val isLarge = isTight()
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(if (isLarge) 200.dp else 372.dp)
                .background(ZorliftTheme.colors.acc, RoundedCornerShape(bottomStart = 48.dp, bottomEnd = 48.dp)),
        contentAlignment = Alignment.Center,
    ) { TiltedDumbbell(Modifier.offset(x = (-14).dp).size(if (isLarge) 170.dp else 310.dp)) }
}
