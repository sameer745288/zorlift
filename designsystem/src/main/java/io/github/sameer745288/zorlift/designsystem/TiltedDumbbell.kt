package io.github.sameer745288.zorlift.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp

/** Decoration for a lime area, which looks the same in light and dark. */
@Composable
fun TiltedDumbbell(modifier: Modifier = Modifier) =
    Canvas(modifier.size(230.dp)) {
        scale(size.width / 230, pivot = Offset.Zero) {
            rotate(degrees = -32f, pivot = Offset(115f, 115f)) {
                part(LightColors.ink, x = 10f, y = 106f, width = 210f, height = 18f)
                part(Color.White, x = 28f, y = 76f, width = 22f, height = 78f)
                part(LightColors.hi, x = 54f, y = 52f, width = 32f, height = 126f)
                part(LightColors.hi, x = 144f, y = 52f, width = 32f, height = 126f)
                part(Color.White, x = 180f, y = 76f, width = 22f, height = 78f)
            }
        }
    }

private fun DrawScope.part(
    color: Color,
    x: Float,
    y: Float,
    width: Float,
    height: Float,
) = drawRoundRect(color, Offset(x, y), Size(width, height), CornerRadius(minOf(width, height) / 2))
