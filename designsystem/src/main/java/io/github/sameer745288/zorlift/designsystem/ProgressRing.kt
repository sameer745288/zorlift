package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp

/** Fills clockwise from the top. [fraction] goes from 0 to 1. The content says the same in words. */
@Composable
fun ProgressRing(
    fraction: Float,
    size: Dp,
    stroke: Dp,
    color: Color,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit = {},
) = Box(modifier.size(size), contentAlignment = Alignment.Center) {
    val track = ZorliftTheme.colors.surf
    Canvas(Modifier.fillMaxSize()) {
        ring(1f, stroke, track)
        if (fraction > 0) ring(fraction.coerceAtMost(1f), stroke, color)
    }
    content()
}

private fun DrawScope.ring(
    fraction: Float,
    stroke: Dp,
    color: Color,
) {
    val width = stroke.toPx()
    drawArc(
        color = color,
        startAngle = -90f,
        sweepAngle = 360f * fraction,
        useCenter = false,
        topLeft = Offset(width / 2, width / 2),
        size = Size(size.width - width, size.height - width),
        style = Stroke(width, cap = StrokeCap.Round),
    )
}
