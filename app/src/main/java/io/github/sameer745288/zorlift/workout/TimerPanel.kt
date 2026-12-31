package io.github.sameer745288.zorlift.workout

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.spoken

/** The big clock. The lime behind it stands as high as [seconds] is of [totalSeconds]. */
@Composable
internal fun TimerPanel(
    title: String,
    /** Read out whenever it changes. */
    spoken: String,
    seconds: Int,
    spokenSeconds: String,
    totalSeconds: Int,
    modifier: Modifier = Modifier,
) {
    val colors = ZorliftTheme.colors
    val level by animateFloatAsState(
        targetValue = (seconds.toFloat() / totalSeconds).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 1_000, easing = LinearEasing),
        label = "level",
    )
    Box(modifier) {
        BigClock(title, spoken, seconds, spokenSeconds, totalSeconds, text = colors.ink, quiet = colors.mut)
        // The same words again in the colour that is readable on lime, shown only as far as the lime reaches.
        Box(
            Modifier
                .fillMaxSize()
                .clipToLevel { level }
                .background(colors.acc)
                .clearAndSetSemantics {},
        ) {
            BigClock(title, spoken, seconds, spokenSeconds, totalSeconds, text = colors.on, quiet = colors.on)
        }
    }
}

private fun Modifier.clipToLevel(level: () -> Float) =
    drawWithContent {
        val top = size.height * (1 - level())
        val round = CornerRadius(44.dp.toPx())
        val shape =
            RoundRect(0f, top, size.width, size.height, topLeftCornerRadius = round, topRightCornerRadius = round)
        if (top < size.height) clipPath(Path().apply { addRoundRect(shape) }) { this@drawWithContent.drawContent() }
    }

@Composable
private fun BigClock(
    title: String,
    spoken: String,
    seconds: Int,
    spokenSeconds: String,
    totalSeconds: Int,
    text: Color,
    quiet: Color,
) = Column(
    Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
        .padding(horizontal = Spacing.screenEdge),
) {
    Text(
        text = title,
        style = ZorliftType.section,
        color = text,
        modifier =
            Modifier.padding(top = Spacing.xxl).semantics {
                heading()
                contentDescription = spoken
                liveRegion = LiveRegionMode.Polite
            },
    )
    Spacer(Modifier.weight(1f))
    BasicText(
        text = clock(seconds),
        modifier = Modifier.spoken(spokenSeconds),
        style = ZorliftType.timer.copy(color = text),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 40.sp, maxFontSize = ZorliftType.timer.fontSize),
    )
    Text(
        text = stringResource(R.string.rest_of, clock(totalSeconds)),
        style = ZorliftType.sub,
        color = quiet,
        modifier = Modifier.spoken(stringResource(R.string.rest_of, spokenDuration(totalSeconds))),
    )
    Spacer(Modifier.weight(2f))
}
