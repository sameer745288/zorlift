package io.github.sameer745288.zorlift.workout

import android.Manifest
import android.annotation.SuppressLint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PlainButton
import io.github.sameer745288.zorlift.designsystem.QuestionSheet
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import kotlinx.coroutines.delay

/** Comes once, during the first rest, because then it is clear what it is about. */
@SuppressLint("InlinedApi")
@Composable
fun LockScreenQuestion(
    isResting: Boolean,
    onAnswer: (isYes: Boolean) -> Unit,
) {
    // Its answer counts too when the rest ends before the user has given it.
    val askAndroid = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), onAnswer)
    if (isResting) {
        Question(
            onYes = { askAndroid.launch(Manifest.permission.POST_NOTIFICATIONS) },
            onNo = { onAnswer(false) },
        )
    }
}

@Composable
private fun Question(
    onYes: () -> Unit,
    onNo: () -> Unit,
) {
    // The user sees the countdown first, and a double tap on "Log set" answers nothing.
    var isOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(2 * DOUBLE_TAP_MS)
        isOpen = true
    }
    if (!isOpen) return
    QuestionSheet(
        title = stringResource(R.string.rest_ask_title),
        text = stringResource(R.string.rest_ask_text),
        onDismiss = onNo,
    ) {
        Text(
            text = stringResource(R.string.ask_reminders_android),
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(bottom = Spacing.s),
        )
        StrongButton(
            text = stringResource(R.string.rest_ask_yes),
            onClick = onYes,
            large = true,
            modifier = Modifier.fillMaxWidth(),
        )
        PlainButton(
            text = stringResource(R.string.ask_reminders_no),
            onClick = onNo,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
