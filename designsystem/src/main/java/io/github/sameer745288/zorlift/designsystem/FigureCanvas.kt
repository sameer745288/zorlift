package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics

/** Repeats the movement for as long as it can be seen. */
@Composable
fun MovingFigure(
    figure: Figure,
    slow: Boolean,
    modifier: Modifier = Modifier,
) {
    var time by remember(figure) { mutableFloatStateOf(0f) }
    var isVisible by remember { mutableStateOf(false) }
    val loop by rememberUpdatedState(figure.loopSeconds * if (slow) 2 else 1)

    LaunchedEffect(figure, isVisible) {
        if (!isVisible) return@LaunchedEffect
        var before = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                time = (time + (now - before) / 1e9f / loop) % 1f
                before = now
            }
        }
    }
    FigureCanvas(figure.moving, modifier.onVisibilityChanged { isVisible = it }) { time }
}

/** The drawing at one moment, from 0 to 1. [box] is the part that is shown. */
@Composable
fun FigureCanvas(
    drawing: FigureDrawing,
    modifier: Modifier = Modifier,
    box: Rect = drawing.box,
    /** False when the text beside it already says what this is. */
    isSpoken: Boolean = true,
    time: () -> Float = { 0f },
) {
    val colors = ZorliftTheme.colors
    val path = remember { Path() }
    val spoken =
        if (isSpoken) {
            Modifier.semantics {
                contentDescription = drawing.label
                role = Role.Image
            }
        } else {
            Modifier
        }
    Canvas(modifier.then(spoken)) {
        val scale = minOf(size.width / box.width, size.height / box.height)
        clipRect {
            withTransform({
                translate(
                    left = (size.width - box.width * scale) / 2 - box.left * scale,
                    top = (size.height - box.height * scale) / 2 - box.top * scale,
                )
                scale(scale, scale, pivot = Offset.Zero)
            }) {
                val now = time()
                drawing.layers.forEach { draw(it, now, colors, path) }
            }
        }
    }
}

private fun DrawScope.draw(
    layer: FigureLayer,
    time: Float,
    colors: ZorliftColors,
    reused: Path,
) {
    when (layer) {
        is FigureLayer.Group -> {
            val offset = layer.offset?.at(time)
            withTransform({
                if (offset != null) translate(offset[0], offset[1])
                rotate(layer.degrees, pivot = Offset.Zero)
            }) {
                layer.children.forEach { draw(it, time, colors, reused) }
            }
        }

        is FigureLayer.Lines -> {
            val points = layer.points.at(time)
            reused.rewind()
            reused.moveTo(points[0], points[1])
            for (i in 2 until points.size step 2) reused.lineTo(points[i], points[i + 1])
            paint(reused, layer.paint, colors)
        }

        is FigureLayer.Shape -> {
            paint(layer.path, layer.paint, colors)
        }
    }
}

private fun DrawScope.paint(
    path: Path,
    paint: FigurePaint,
    colors: ZorliftColors,
) {
    paint.fill?.let { drawPath(path, it.of(colors), style = Fill) }
    paint.stroke?.let {
        drawPath(path, it.of(colors), style = Stroke(paint.strokeWidth, cap = paint.cap, join = paint.join))
    }
}
