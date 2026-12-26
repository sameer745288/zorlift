package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.Composable

/** A small menu next to the thing that was touched. */
@Composable
fun ZorliftMenu(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) = DropdownMenu(
    expanded = isOpen,
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(Radius.card),
    containerColor = ZorliftTheme.colors.card,
    content = content,
)
