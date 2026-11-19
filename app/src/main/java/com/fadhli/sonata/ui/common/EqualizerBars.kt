package com.fadhli.sonata.ui.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors

private const val CYCLE_MS = 900
private const val LOW = 0.3f
private const val MID = 0.45f
private val BAR_START_OFFSETS_MS = listOf(0, 150, 300)

/**
 * Three-bar "now playing" indicator. Each bar loops 30% -> 100% -> 45% -> 30%
 * of [height] over 0.9s with ease-in-out, staggered 0.15s apart. The middle
 * bar is the accent (a decorative fill, so the shock accent rather than the
 * contrast-safe `primary`); the outer two use [baseColor].
 *
 * The animation only exists while [isPlaying] (and system animations are on):
 * when paused the animated composable leaves composition, so the transition
 * is disposed rather than left running invisibly, and the bars rest flat.
 *
 * Purely decorative, so it is hidden from accessibility; play/pause state is
 * already announced by the transport controls.
 *
 * @param baseColor the color for the outer bars (default is ink/onBackground)
 */
@Composable
fun EqualizerBars(
    isPlaying: Boolean,
    height: Dp,
    modifier: Modifier = Modifier,
    baseColor: Color = MaterialTheme.colorScheme.onBackground,
) {
    val animate = isPlaying && rememberAnimationsEnabled()
    if (animate) {
        AnimatedBars(height = height, modifier = modifier, baseColor = baseColor)
    } else {
        // Flat and low when paused; mid-height when playing with animations off.
        val resting = if (isPlaying) 0.6f else LOW
        Bars(height = height, modifier = modifier, baseColor = baseColor) { resting }
    }
}

@Composable
private fun AnimatedBars(height: Dp, modifier: Modifier, baseColor: Color) {
    val transition = rememberInfiniteTransition(label = "equalizer")
    val fractions = BAR_START_OFFSETS_MS.mapIndexed { index, offsetMs ->
        transition.animateFloat(
            initialValue = LOW,
            targetValue = LOW,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = CYCLE_MS
                    LOW at 0 using FastOutSlowInEasing
                    1f at 300 using FastOutSlowInEasing
                    MID at 600 using FastOutSlowInEasing
                    LOW at CYCLE_MS using FastOutSlowInEasing
                },
                initialStartOffset = StartOffset(offsetMs),
            ),
            label = "equalizerBar$index",
        )
    }
    // Each fraction is read inside the draw block, so animating redraws only
    // and never recomposes.
    Bars(height = height, modifier = modifier, baseColor = baseColor) { index -> fractions[index].value }
}

@Composable
private fun Bars(
    height: Dp,
    modifier: Modifier,
    baseColor: Color,
    fractionOf: (barIndex: Int) -> Float,
) {
    val colors = listOf(baseColor, LocalSonataExtraColors.current.shock, baseColor)
    // Width = 3 bars + 2 half-bar gaps = 4 bar-widths; a bar is height / 5.
    Canvas(
        modifier = modifier
            .size(width = height * 0.8f, height = height)
            .clearAndSetSemantics {},
    ) {
        val barWidth = size.width / 4f
        val gap = barWidth / 2f
        colors.forEachIndexed { index, color ->
            val barHeight = size.height * fractionOf(index)
            drawRect(
                color = color,
                topLeft = Offset(index * (barWidth + gap), size.height - barHeight),
                size = Size(barWidth, barHeight),
            )
        }
    }
}
