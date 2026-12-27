package io.github.sameer745288.zorlift.licences

import android.content.res.Resources
import androidx.annotation.RawRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.LinkRow
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun LicencesScreen(
    onBack: () -> Unit,
    onWork: (Work) -> Unit,
    modifier: Modifier = Modifier,
) = Page(
    title = stringResource(R.string.licences_title),
    text = stringResource(R.string.licences_text),
    onBack = onBack,
    modifier = modifier,
) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Work.entries.forEachIndexed { index, work ->
            if (index > 0) {
                HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
            }
            LinkRow(
                icon = null,
                title = stringResource(work.title),
                text = "${stringResource(work.about)} ${stringResource(work.licence.title)}",
                onClick = { onWork(work) },
            )
        }
    }
}

@Composable
fun LicenceScreen(
    work: Work,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val paragraphs by produceState(emptyList<String>(), work) {
        value =
            withContext(Dispatchers.IO) {
                listOfNotNull(work.notice, work.licence.text).flatMap { paragraphs(resources.read(it)) }
            }
    }
    Page(
        title = stringResource(work.title),
        text = stringResource(work.licence.title),
        onBack = onBack,
        modifier = modifier,
    ) {
        Column(Modifier.padding(Spacing.xl), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            paragraphs.forEach { Text(it) }
        }
    }
}

private fun Resources.read(
    @RawRes text: Int,
) = openRawResource(text).use { it.readBytes().decodeToString() }

@Composable
private fun Page(
    title: String,
    text: String,
    onBack: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit,
) = Surface(modifier.fillMaxSize()) {
    Column(
        Modifier
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = Spacing.screenEdge, end = Spacing.screenEdge, bottom = Spacing.xxl),
    ) {
        BackButton(onBack)
        Text(title, style = ZorliftType.title, modifier = Modifier.semantics { heading() })
        Text(
            text = text,
            style = ZorliftType.sub,
            color = ZorliftTheme.colors.mut,
            modifier = Modifier.padding(top = Spacing.xs),
        )
        Surface(
            shape = RoundedCornerShape(Radius.cardLarge),
            color = ZorliftTheme.colors.card,
            modifier = Modifier.fillMaxWidth().padding(top = Spacing.xl),
            content = content,
        )
    }
}
