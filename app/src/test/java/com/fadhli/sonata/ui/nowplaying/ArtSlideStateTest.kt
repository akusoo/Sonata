package com.fadhli.sonata.ui.nowplaying

import androidx.compose.runtime.MonotonicFrameClock
import com.fadhli.sonata.playback.QueueItem
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Test

/** The Now Playing art slide (3c-13 item 4) under virtual time, with a frame clock that ticks every 16ms. */
@OptIn(ExperimentalCoroutinesApi::class)
class ArtSlideStateTest {

    private val a = QueueItem(1, "A", "x", "alb", null)
    private val b = QueueItem(2, "B", "x", "alb", null)
    private val c = QueueItem(3, "C", "x", "alb", null)

    private class Harness(val testScope: TestScope) {
        var playingId: Long? = 1L
        val clock = object : MonotonicFrameClock {
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                delay(16)
                return onFrame(testScope.currentTime * 1_000_000)
            }
        }
        val slide = ArtSlideState(
            initial = QueueItem(1, "A", "x", "alb", null),
            initialIndex = 1,
            scope = CoroutineScope(testScope.backgroundScope.coroutineContext + clock),
            currentTrackId = { playingId },
        ).also { it.distancePx = 1000f }
    }

    private fun TestScope.harness() = Harness(this)

    @Test
    fun `release below the threshold springs back to rest`() = runTest {
        val h = harness()
        h.slide.drag(-30f)
        assertThat(h.slide.offsetPx).isWithin(1e-3f).of(-30f)
        h.slide.release(SwipeAction.NONE)
        advanceTimeBy(3000)
        assertThat(h.slide.offsetPx).isWithin(0.5f).of(0f)
        assertThat(h.slide.displayed).isEqualTo(a)
    }

    @Test
    fun `release past the threshold carries the art off screen in the drag direction`() = runTest {
        val h = harness()
        h.slide.drag(-100f)
        h.slide.release(SwipeAction.SKIP_NEXT)
        advanceTimeBy(ART_SLIDE_OUT_MS + 40L)
        assertThat(h.slide.offsetPx).isWithin(1f).of(-1000f)
    }

    @Test
    fun `the new track slides in from the opposite side after a committed swipe`() = runTest {
        val h = harness()
        h.slide.drag(-100f)
        h.slide.release(SwipeAction.SKIP_NEXT)
        advanceTimeBy(ART_SLIDE_OUT_MS + 40L)
        h.playingId = 2L
        val job = launch(h.clock) { h.slide.onTrack(b, index = 2, queueSize = 3, repeatAll = false) }
        advanceTimeBy(32)
        assertThat(h.slide.displayed).isEqualTo(b)
        assertThat(h.slide.offsetPx).isGreaterThan(0f)
        job.join()
        assertThat(h.slide.offsetPx).isWithin(0.5f).of(0f)
    }

    @Test
    fun `no track change within the wait springs the art back and unlocks it`() = runTest {
        val h = harness()
        h.slide.drag(-100f)
        h.slide.release(SwipeAction.SKIP_NEXT)
        advanceTimeBy(3000)
        assertThat(h.slide.offsetPx).isWithin(0.5f).of(0f)
        h.slide.drag(-10f)
        assertThat(h.slide.offsetPx).isWithin(1e-3f).of(-10f)
    }

    @Test
    fun `a track change during the exit continues from where the art is`() = runTest {
        val h = harness()
        h.slide.drag(-100f)
        h.slide.release(SwipeAction.SKIP_NEXT)
        advanceTimeBy(48)
        h.playingId = 2L
        val job = launch(h.clock) { h.slide.onTrack(b, index = 2, queueSize = 3, repeatAll = false) }
        job.join()
        assertThat(h.slide.displayed).isEqualTo(b)
        assertThat(h.slide.offsetPx).isWithin(0.5f).of(0f)
    }

    @Test
    fun `a fast A to B to A leaves the art at rest, unlocked, with the position remembered`() = runTest {
        val h = harness()
        val toB = launch(h.clock) { h.slide.onTrack(b, index = 0, queueSize = 3, repeatAll = false) }
        advanceTimeBy(70)
        toB.cancel()
        assertThat(h.slide.offsetPx).isNotEqualTo(0f)
        h.playingId = 1L
        val backToA = launch(h.clock) { h.slide.onTrack(a, index = 1, queueSize = 3, repeatAll = false) }
        backToA.join()
        assertThat(h.slide.offsetPx).isWithin(0.5f).of(0f)
        assertThat(h.slide.displayed).isEqualTo(a)
        // Unlocked again: a drag follows the finger.
        h.slide.drag(-10f)
        assertThat(h.slide.offsetPx).isWithin(1e-3f).of(-10f)
        h.slide.release(SwipeAction.NONE)
        advanceTimeBy(3000)
        // Position was reset to A's own (1), so 1 to 0 is backward: the old art leaves to the right.
        val toC = launch(h.clock) { h.slide.onTrack(c, index = 0, queueSize = 3, repeatAll = false) }
        advanceTimeBy(70)
        assertThat(h.slide.offsetPx).isGreaterThan(0f)
        toC.cancel()
    }

    @Test
    fun `a new drag takes over a spring back from where the art is`() = runTest {
        val h = harness()
        h.slide.drag(-50f)
        h.slide.release(SwipeAction.NONE)
        advanceTimeBy(40)
        val here = h.slide.offsetPx
        assertThat(here).isLessThan(0f)
        assertThat(here).isGreaterThan(-50f)
        h.slide.drag(-10f)
        assertThat(h.slide.offsetPx).isWithin(1e-3f).of(here - 10f)
        advanceTimeBy(300)
        assertThat(h.slide.offsetPx).isWithin(1e-3f).of(here - 10f)
    }
}
