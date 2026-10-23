package com.fadhli.sonata.ui.nowplaying

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.fadhli.sonata.playback.PlaybackUiState
import com.fadhli.sonata.playback.QueueItem
import com.fadhli.sonata.playback.RepeatMode
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The old art leaving, and the new art arriving (3c-13 item 4). */
internal const val ART_SLIDE_OUT_MS = 140
internal const val ART_SLIDE_IN_MS = 300

/** How long a committed swipe waits for the track to change before the art gives up and springs back. */
private const val SKIP_WAIT_MS = 500L

/** Fraction of the exit distance after which the art counts as already gone. */
private const val GONE_FRACTION = 0.98f

/**
 * Horizontal slide of the Now Playing art tile: it follows a drag, leaves in the drag direction on a committed
 * swipe, and on every track change (swipe, buttons, auto-advance) the old art leaves and the new one arrives from
 * the opposite side. One offset, [offsetPx], read in `graphicsLayer` (draw phase), so nothing recomposes per frame.
 *
 * The art shown is [displayed], which lags the playing track during the exit so the old art can finish leaving.
 * While a slide runs ([locked]) new drags are ignored; the transport buttons still work.
 */
@Stable
internal class ArtSlideState(
    initial: QueueItem?,
    initialIndex: Int,
    private val scope: CoroutineScope,
    /** The id of the track playing right now, read fresh each time (never captured from an old composition). */
    private val currentTrackId: () -> Long?,
) {
    var offsetPx by mutableFloatStateOf(0f)
        private set

    var displayed: QueueItem? by mutableStateOf(initial)
        private set

    /** Distance that takes the tile fully off screen; set from the layout width. */
    var distancePx: Float = 1000f

    private var locked = false
    private var dragging = false
    private var dragBase = 0f
    private var settleJob: Job? = null
    private var lastIndex = initialIndex

    /** The drag so far ([totalPx], negative = left): the tile follows the finger one to one. */
    fun drag(totalPx: Float) {
        if (locked) return
        if (!dragging) {
            // A new drag takes over wherever the art is (a spring back may still be running).
            dragging = true
            dragBase = offsetPx
            settleJob?.cancel()
        }
        offsetPx = dragBase + totalPx
    }

    /**
     * The finger lifted with [action] (from [swipeAction], so the threshold stays the one rule). Below the
     * threshold the tile springs back; past it the tile keeps going in the drag direction while the skip (already
     * fired) changes the track. If no track change follows within [SKIP_WAIT_MS] (end of the queue), it returns.
     */
    fun release(action: SwipeAction) {
        if (locked) return
        dragging = false
        settleJob?.cancel()
        if (action == SwipeAction.NONE) {
            if (offsetPx != 0f) settleJob = scope.launch { animateOffset(0f, SPRING_BACK) }
            return
        }
        val idAtRelease = currentTrackId()
        val out = if (action == SwipeAction.SKIP_NEXT) -distancePx else distancePx
        locked = true
        settleJob = scope.launch {
            animateOffset(out, tween(ART_SLIDE_OUT_MS, easing = FastOutLinearInEasing))
            delay(SKIP_WAIT_MS)
            if (currentTrackId() == idAtRelease) {
                animateOffset(0f, SPRING_BACK)
                locked = false
            }
        }
    }

    /** The playing track changed to [new]: slide the old art out (if it is not already gone) and the new one in. */
    suspend fun onTrack(new: QueueItem?, index: Int, queueSize: Int, repeatAll: Boolean) {
        if (displayed?.trackId == new?.trackId) {
            // Same track as shown (first run, or a fast A to B to A that cancelled the slide out part way):
            // refresh the metadata, remember the position and bring the art back to rest.
            settleJob?.cancel()
            lastIndex = index
            displayed = new
            dragging = false
            if (offsetPx != 0f) animateOffset(0f, SPRING_BACK)
            locked = false
            return
        }
        trackChanged(new, index, queueSize, repeatAll)
    }

    suspend fun trackChanged(new: QueueItem?, index: Int, queueSize: Int, repeatAll: Boolean) {
        val previousIndex = lastIndex
        lastIndex = index
        settleJob?.cancel()
        dragging = false
        val old = displayed
        if (old == null || new == null) {
            displayed = new
            offsetPx = 0f
            locked = false
            return
        }
        locked = true
        val forward = wipeDirection(previousIndex, index, queueSize, repeatAll) == WipeDirection.FORWARD
        val out = if (forward) -distancePx else distancePx
        val alreadyGone = offsetPx * out > 0f && abs(offsetPx) >= abs(out) * GONE_FRACTION
        if (!alreadyGone) animateOffset(out, tween(ART_SLIDE_OUT_MS, easing = FastOutLinearInEasing))
        displayed = new
        offsetPx = -out
        animateOffset(0f, tween(ART_SLIDE_IN_MS, easing = FastOutSlowInEasing))
        locked = false
    }

    /** No animation (system animations off): show [track] at rest. */
    fun snapTo(track: QueueItem?, index: Int) {
        settleJob?.cancel()
        dragging = false
        lastIndex = index
        displayed = track
        offsetPx = 0f
        locked = false
    }

    private suspend fun animateOffset(target: Float, spec: AnimationSpec<Float>) {
        animate(initialValue = offsetPx, targetValue = target, animationSpec = spec) { value, _ -> offsetPx = value }
    }

    private companion object {
        val SPRING_BACK = spring<Float>(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
    }
}

/**
 * Remembers an [ArtSlideState] and runs its track-change slide. [animate] false (system animations off): no
 * follow and no slide; the caller crossfades on [PlaybackUiState.currentTrack] itself.
 */
@Composable
internal fun rememberArtSlide(playback: PlaybackUiState, animate: Boolean): ArtSlideState {
    val scope = rememberCoroutineScope()
    val latest = rememberUpdatedState(playback)
    val slide = remember {
        ArtSlideState(playback.currentTrack, playback.currentMediaItemIndex, scope) { latest.value.currentTrack?.trackId }
    }
    val trackId = playback.currentTrack?.trackId
    LaunchedEffect(trackId, animate) {
        val now = latest.value
        if (!animate) {
            slide.snapTo(now.currentTrack, now.currentMediaItemIndex)
            return@LaunchedEffect
        }
        slide.onTrack(now.currentTrack, now.currentMediaItemIndex, now.queue.size, now.repeatMode == RepeatMode.ALL)
    }
    return slide
}
