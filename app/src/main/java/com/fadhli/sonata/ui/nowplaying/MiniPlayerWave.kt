package com.fadhli.sonata.ui.nowplaying

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import com.fadhli.sonata.ui.common.rememberAnimationsEnabled
import com.fadhli.sonata.ui.theme.SonataShock
import kotlin.math.PI

private const val WAVE_CYCLE_MS = 900
private const val WIPE_OUT_MS = 300
private const val WIPE_IN_MS = 320
private const val WIPE_OVERLAP_MS = 60
private const val CROSSFADE_MS = 200

/**
 * The mini player's EQ: five bars whose peak ripples left to right while a track plays (one shared phase driven
 * linearly over 0.9s, a per-bar offset, see [waveBarFraction]) and rests at the phase-0 silhouette (middle bar
 * highest) when paused or when system animations are off. The middle bar is the accent (a decorative fill, so
 * [SonataShock]); the others use [baseColor].
 *
 * A separate composable from the shared `EqualizerBars`, so Now Playing's and the list rows' 3-bar bounce is
 * untouched.
 *
 * Track change: keyed on [trackId], the old wave exits and the new one enters (skip next: exits right, enters
 * from the left; skip previous: mirrored), about 300ms out and 320ms in with a 60ms overlap. Which way is decided
 * from the queue position ([queueIndex], see [wipeDirection]), not from what caused the change, so a button, a
 * swipe, a smart-shuffle top-up or a tap in a list all wipe. With system animations off it is a short crossfade.
 *
 * Purely decorative, hidden from accessibility.
 */
@Composable
internal fun MiniPlayerWave(
    trackId: Long,
    queueIndex: Int,
    queueSize: Int,
    repeatAll: Boolean,
    isPlaying: Boolean,
    height: Dp,
    baseColor: Color,
    modifier: Modifier = Modifier,
) {
    val animationsOn = rememberAnimationsEnabled()
    // The queue position seen by the previous composition. The direction is decided once per track id (remember
    // keyed on it), while the holder still has the OLD position; it is updated after composition.
    val lastIndex = remember { intArrayOf(queueIndex) }
    val direction = remember(trackId) { wipeDirection(lastIndex[0], queueIndex, queueSize, repeatAll) }
    SideEffect { lastIndex[0] = queueIndex }

    AnimatedContent(
        targetState = trackId,
        modifier = modifier,
        transitionSpec = {
            if (!animationsOn) {
                fadeIn(tween(CROSSFADE_MS)) togetherWith fadeOut(tween(CROSSFADE_MS))
            } else {
                // Forward: the new wave enters from the left and the old one leaves to the right.
                val enterFrom = if (direction == WipeDirection.FORWARD) -1 else 1
                val enterDelay = WIPE_OUT_MS - WIPE_OVERLAP_MS
                (
                    slideInHorizontally(tween(WIPE_IN_MS, enterDelay, FastOutSlowInEasing)) { enterFrom * it } +
                        fadeIn(tween(WIPE_IN_MS, enterDelay, FastOutSlowInEasing))
                    ) togetherWith (
                    slideOutHorizontally(tween(WIPE_OUT_MS, easing = FastOutLinearInEasing)) { -enterFrom * it } +
                        fadeOut(tween(WIPE_OUT_MS, easing = FastOutLinearInEasing))
                    )
            }
        },
        label = "miniPlayerWave",
    ) {
        WaveBars(animate = isPlaying && animationsOn, height = height, baseColor = baseColor)
    }
}

@Composable
private fun WaveBars(animate: Boolean, height: Dp, baseColor: Color) {
    val phase = if (animate) {
        rememberInfiniteTransition(label = "wave").animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(WAVE_CYCLE_MS, easing = LinearEasing)),
            label = "wavePhase",
        )
    } else {
        null
    }
    // A bar is height / 5; five bars and four half-bar gaps make the width 7 bars.
    Canvas(
        modifier = Modifier
            .size(width = height * 1.4f, height = height)
            .clearAndSetSemantics {},
    ) {
        val barWidth = size.width / 7f
        val gap = barWidth / 2f
        // Read inside the draw block: animating redraws only and never recomposes.
        val currentPhase = phase?.value ?: 0f
        for (index in 0 until WAVE_BAR_COUNT) {
            val barHeight = size.height * waveBarFraction(currentPhase, index)
            drawRect(
                color = if (index == WAVE_BAR_COUNT / 2) SonataShock else baseColor,
                topLeft = Offset(index * (barWidth + gap), size.height - barHeight),
                size = Size(barWidth, barHeight),
            )
        }
    }
}
