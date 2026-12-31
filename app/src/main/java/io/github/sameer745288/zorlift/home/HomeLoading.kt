package io.github.sameer745288.zorlift.home

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.PageName
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import kotlinx.coroutines.delay

/** Long enough that a phone at its usual speed never shows the placeholders. */
private const val SLOW_MS = 400L

/** The shape of Home while its data is slow to come. */
@Composable
fun HomeLoading(modifier: Modifier = Modifier) {
    var isSlow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SLOW_MS)
        isSlow = true
    }
    if (!isSlow) return

    val colors = ZorliftTheme.colors
    val words = stringResource(R.string.home_loading)
    PageName(words)
    val strength =
        rememberInfiniteTransition(label = "loading").animateFloat(
            initialValue = 1f,
            targetValue = 0.55f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 900), RepeatMode.Reverse),
            label = "strength",
        )
    Column(
        modifier =
            modifier
                .safeDrawingPadding()
                .padding(horizontal = Spacing.screenEdge, vertical = Spacing.xxl)
                .semantics { contentDescription = words }
                .graphicsLayer { alpha = strength.value },
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Bar(176.dp, 30.dp, colors.surf)
            Bar(258.dp, 16.dp, colors.surf)
        }
        Column(
            Modifier
                .fillMaxWidth()
                .height(236.dp)
                .background(colors.acc.copy(alpha = 0.55f), RoundedCornerShape(36.dp))
                .padding(Spacing.xxl),
        ) {
            Bar(52.dp, 16.dp, colors.card)
            Spacer(Modifier.height(12.dp))
            Bar(168.dp, 40.dp, colors.card)
            Spacer(Modifier.height(14.dp))
            Bar(124.dp, 16.dp, colors.card)
            Spacer(Modifier.weight(1f))
            Bar(172.dp, 54.dp, colors.card)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            repeat(7) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    Bar(40.dp, 40.dp, colors.surf)
                    Bar(26.dp, 11.dp, colors.surf)
                }
            }
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(colors.card, RoundedCornerShape(Radius.cardLarge))
                    .padding(Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Bar(104.dp, 16.dp, colors.surf)
            Bar(196.dp, 14.dp, colors.surf)
        }
    }
}

@Composable
private fun Bar(
    width: Dp,
    height: Dp,
    color: Color,
) = Box(Modifier.size(width, height).background(color, CircleShape))
