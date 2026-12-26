package io.github.sameer745288.zorlift

import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
fun BackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Puts the arrow itself, not its larger touch area, on the edge of the text.
    IconButton(onClick = onClick, modifier = modifier.offset(x = (-14).dp)) {
        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
    }
}
