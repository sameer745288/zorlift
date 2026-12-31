package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign

private val LocalPageName = staticCompositionLocalOf<MutableState<String?>?> { null }

/** Holds one page. TalkBack says its name when it opens, and only then goes on to its first button. */
@Composable
fun Page(content: @Composable () -> Unit) {
    // Saved, because the title may be scrolled away when the user comes back from the next page.
    val name = rememberSaveable { mutableStateOf<String?>(null) }
    CompositionLocalProvider(LocalPageName provides name) {
        Box(Modifier.semantics { name.value?.let { paneTitle = it } }, propagateMinConstraints = true) { content() }
    }
}

/** Names the [Page] around it. The name stays when the title is scrolled away. */
@Composable
fun PageName(name: String) {
    val page = LocalPageName.current
    LaunchedEffect(name) { page?.value = name }
}

/** The title of a page, which is also its name. */
@Composable
fun PageHeading(
    text: String,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
) {
    PageName(text)
    Text(text, modifier.semantics { heading() }, style = ZorliftType.title, textAlign = textAlign)
}
