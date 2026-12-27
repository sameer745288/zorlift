package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Asks before something that cannot be undone. The safest choice comes first in [choices].
 * With a handle it is a plain list to choose from, which can be pulled away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionSheet(
    title: String,
    text: String?,
    onDismiss: () -> Unit,
    hasHandle: Boolean = false,
    choices: @Composable ColumnScope.() -> Unit,
) = ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    shape = RoundedCornerShape(topStart = Radius.tabBarTop, topEnd = Radius.tabBarTop),
    containerColor = ZorliftTheme.colors.bg,
    contentColor = ZorliftTheme.colors.ink,
    dragHandle = if (hasHandle) ({ BottomSheetDefaults.DragHandle(color = ZorliftTheme.colors.mut) }) else null,
) {
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenEdge)
            .padding(top = if (hasHandle) 0.dp else Spacing.xxl, bottom = Spacing.m),
    ) {
        Text(title, style = ZorliftType.heading, modifier = Modifier.semantics { heading() })
        text?.let { Text(it, color = ZorliftTheme.colors.mut, modifier = Modifier.padding(top = Spacing.s)) }
        Column(
            modifier = Modifier.padding(top = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
            content = choices,
        )
    }
}
