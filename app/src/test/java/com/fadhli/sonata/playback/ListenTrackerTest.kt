package com.fadhli.sonata.playback

import com.fadhli.sonata.data.listen.ListenRules
import com.fadhli.sonata.data.listen.ListenSource
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The pure play-instance tracker that runs inside `PlaybackService`. No Android or Media3 types.
 *
 * Model: a "play instance" starts when a media item becomes current. Playing time accumulates from
 * the monotonic clock only while playing. A row is written (onStart) once an instance has accrued
 * real playing time, with startedAt = the wall clock at the first playing moment. A seek never reaches
 * the tracker (no input for it), so it neither adds nor resets time. A zero-length instance writes
 * nothing (PM decision 2: "more than 0 ms of playing time").
 *
 * Every test that asserts starts or progress first lets time pass and calls [ListenTracker.onTick]
 * or pauses, so the assertions hold whether the tracker reports the start at the play moment or on
 * the first flush after time has accrued.
 */
class ListenTrackerTest {

    private var elapsed = 1_000L
    // Wall clock on a different base than the monotonic clock, so startedAt cannot be confused with it.
    private var wall = WALL_BASE + 1_000L
    private val sink = RecordingSink()
    private val tracker = ListenTracker(
        elapsedRealtimeMs = { elapsed },
        wallClockMs = { wall },
        sink = sink,
    )

    private fun advance(ms: Long) {
        elapsed += ms
        wall += ms
    }

    // --- start -------------------------------------------------------------------------------

    @Test
    fun `a paused item that never played writes nothing, not even on tick or release`() {
        // Cold-start restore: the item is current but paused. Nothing is written until it plays.
        tracker.onItemBecameCurrent(trackId = 7L, durationMs = 180_000L, source = ListenSource.QUEUE)

        advance(60_000L)
        tracker.onTick()
        tracker.onRelease()

        assertThat(sink.events).isEmpty()
    }

    @Test
    fun `the instance starts once playing, with the wall clock at the first playing moment`() {
        tracker.onItemBecameCurrent(trackId = 7L, durationMs = 180_000L, source = ListenSource.QUEUE)
        val playedAt = wall
        tracker.onIsPlayingChanged(true)

        advance(2_000L)
        tracker.onTick()

        assertThat(sink.starts()).containsExactly(
            Event.Start(trackId = 7L, startedAt = playedAt, durationMs = 180_000L, source = ListenSource.QUEUE),
        )
    }

    @Test
    fun `startedAt is the play moment, not the moment the item became current`() {
        tracker.onItemBecameCurrent(trackId = 7L, durationMs = 180_000L, source = ListenSource.QUEUE)
        advance(7_000L) // paused on the item for 7 s before pressing play
        val playedAt = wall
        tracker.onIsPlayingChanged(true)

        advance(1_000L)
        tracker.onTick()

        assertThat(sink.starts().single().startedAt).isEqualTo(playedAt)
    }

    @Test
    fun `startedAt is epoch wall clock millis, not the monotonic clock`() {
        tracker.onItemBecameCurrent(trackId = 7L, durationMs = 180_000L, source = ListenSource.QUEUE)
        tracker.onIsPlayingChanged(true)
        advance(1_000L)
        tracker.onTick()

        assertThat(sink.starts().single().startedAt).isAtLeast(WALL_BASE)
    }

    @Test
    fun `a repeated playing callback does not start a second instance or double count time`() {
        tracker.onItemBecameCurrent(trackId = 7L, durationMs = 180_000L, source = ListenSource.QUEUE)
        tracker.onIsPlayingChanged(true)
        tracker.onIsPlayingChanged(true)

        advance(10_000L)
        tracker.onTick()

        assertThat(sink.starts()).hasSize(1)
        assertThat(sink.progresses().last().listenedMs).isEqualTo(10_000L)
    }

    @Test
    fun `an item that becomes current while already playing starts at once, with that moment's wall clock`() {
        tracker.onIsPlayingChanged(true)
        tracker.onItemBecameCurrent(trackId = 1L, durationMs = 200_000L, source = ListenSource.QUEUE)
        advance(3_000L)
        tracker.onItemBecameCurrent(trackId = 2L, durationMs = 90_000L, source = ListenSource.QUEUE)
        val transitionedAt = wall

        advance(1_000L)
        tracker.onTick()

        assertThat(sink.starts().map { it.trackId }).containsExactly(1L, 2L).inOrder()
        assertThat(sink.starts()[1].startedAt).isEqualTo(transitionedAt)
    }

    // --- zero-length instances ---------------------------------------------------------------

    @Test
    fun `an instance with no playing time before the next item writes nothing`() {
        // PM decision 2: only instances with more than 0 ms of playing time are written.
        tracker.onItemBecameCurrent(trackId = 1L, durationMs = 180_000L, source = ListenSource.QUEUE)
        tracker.onIsPlayingChanged(true)
        tracker.onItemBecameCurrent(trackId = 2L, durationMs = 90_000L, source = ListenSource.QUEUE)
        tracker.onRelease()

        assertThat(sink.starts().map { it.trackId }).doesNotContain(1L)
        assertThat(sink.progresses().filter { it.listenedMs == 0L }).isEmpty()
    }

    // --- pause / resume ----------------------------------------------------------------------

    @Test
    fun `pausing flushes the time so far and pauses add nothing, resume continues the count`() {
        tracker.onItemBecameCurrent(trackId = 1L, durationMs = 180_000L, source = ListenSource.QUEUE)
        tracker.onIsPlayingChanged(true)
        advance(10_000L)
        tracker.onIsPlayingChanged(false)
        assertThat(sink.progresses().last().listenedMs).isEqualTo(10_000L)

        advance(60_000L) // paused for a minute
        tracker.onTick()
        assertThat(sink.progresses().last().listenedMs).isEqualTo(10_000L)

        tracker.onIsPlayingChanged(true)
        advance(5_000L)
        tracker.onTick()
        assertThat(sink.progresses().last().listenedMs).isEqualTo(15_000L)
    }

    // --- seek --------------------------------------------------------------------------------

    @Test
    fun `a seek within the item neither adds nor resets listened time`() {
        // A seek is not a tracker input: the service must not forward a position discontinuity
        // to onItemBecameCurrent. So nothing here changes the count, and no new instance starts.
        tracker.onItemBecameCurrent(trackId = 1L, durationMs = 180_000L, source = ListenSource.QUEUE)
        tracker.onIsPlayingChanged(true)
        advance(10_000L)

        advance(5_000L)
        tracker.onTick()

        assertThat(sink.starts()).hasSize(1)
        assertThat(sink.progresses().last().listenedMs).isEqualTo(15_000L)
    }

    // --- transitions -------------------------------------------------------------------------

    @Test
    fun `a transition reports the old instance's final listened ms before the next instance starts`() {
        tracker.onItemBecameCurrent(trackId = 1L, durationMs = 200_000L, source = ListenSource.QUEUE)
        tracker.onIsPlayingChanged(true)
        advance(12_000L)

        tracker.onItemBecameCurrent(trackId = 2L, durationMs = 90_000L, source = ListenSource.QUEUE)
        val transitionedAt = wall
        advance(4_000L)
        tracker.onTick()

        assertThat(sink.events).containsExactly(
            Event.Start(trackId = 1L, startedAt = WALL_BASE + 1_000L, durationMs = 200_000L, source = ListenSource.QUEUE),
            Event.Progress(listenedMs = 12_000L, durationMs = 200_000L),
            Event.Start(trackId = 2L, startedAt = transitionedAt, durationMs = 90_000L, source = ListenSource.QUEUE),
            Event.Progress(listenedMs = 4_000L, durationMs = 90_000L),
        ).inOrder()
    }

    @Test
    fun `after a transition only the new instance accrues time`() {
        tracker.onItemBecameCurrent(trackId = 1L, durationMs = 200_000L, source = ListenSource.QUEUE)
        tracker.onIsPlayingChanged(true)
        advance(12_000L)
        tracker.onItemBecameCurrent(trackId = 2L, durationMs = 90_000L, source = ListenSource.QUEUE)

        advance(3_000L)
        tracker.onTick()

        assertThat(sink.progresses().last().listenedMs).isEqualTo(3_000L)
        assertThat(sink.progresses().last().durationMs).isEqualTo(90_000L)
    }

    @Test
    fun `repeat-one looping starts a new instance for the same track`() {
        tracker.onItemBecameCurrent(trackId = 1L, durationMs = 180_000L, source = ListenSource.QUEUE)
        tracker.onIsPlayingChanged(true)
        advance(10_000L)

        // The service reports the loop back to the same item as a new current item (REPEAT, so QUEUE).
        tracker.onItemBecameCurrent(trackId = 1L, durationMs = 180_000L, source = ListenSource.QUEUE)
        val loopedAt = wall
        advance(3_000L)
        tracker.onTick()

        val starts = sink.starts()
        assertThat(starts.map { it.trackId }).containsExactly(1L, 1L).inOrder()
        assertThat(starts[1].startedAt).isEqualTo(loopedAt)
        assertThat(sink.progresses().last().listenedMs).isEqualTo(3_000L)
    }

    @Test
    fun `returning to a track after another starts a new instance each time`() {
        tracker.onItemBecameCurrent(trackId = 1L, durationMs = 180_000L, source = ListenSource.QUEUE)
        tracker.onIsPlayingChanged(true)
        advance(5_000L)
        tracker.onItemBecameCurrent(trackId = 2L, durationMs = 180_000L, source = ListenSource.QUEUE)
        advance(5_000L)
        tracker.onItemBecameCurrent(trackId = 1L, durationMs = 180_000L, source = ListenSource.QUEUE)
        advance(5_000L)
        tracker.onRelease()

        assertThat(sink.starts().map { it.trackId }).containsExactly(1L, 2L, 1L).inOrder()
    }

    @Test
    fun `a null track id is never reported, and the previous instance is still flushed`() {
        tracker.onItemBecameCurrent(trackId = 1L, durationMs = 180_000L, source = ListenSource.QUEUE)
        tracker.onIsPlayingChanged(true)
        advance(5_000L)

        tracker.onItemBecameCurrent(trackId = null, durationMs = null, source = ListenSource.QUEUE)
        advance(20_000L)
        tracker.onIsPlayingChanged(false)
        tracker.onIsPlayingChanged(true)
        advance(20_000L)
        tracker.onTick()
        tracker.onRelease()

        assertThat(sink.events).containsExactly(
            Event.Start(trackId = 1L, startedAt = WALL_BASE + 1_000L, durationMs = 180_000L, source = ListenSource.QUEUE),
            Event.Progress(listenedMs = 5_000L, durationMs = 180_000L),
        ).inOrder()
    }

    // --- duration ----------------------------------------------------------------------------

    @Test
    fun `a duration learned after the start is used by later progress`() {
        tracker.onItemBecameCurrent(trackId = 1L, durationMs = null, source = ListenSource.QUEUE)
        tracker.onIsPlayingChanged(true)
        advance(25_000L)
        tracker.onTick()
        assertThat(sink.starts().single().durationMs).isNull()

        tracker.onDurationKnown(40_000L)
        tracker.onTick()

        assertThat(sink.progresses().last()).isEqualTo(Event.Progress(listenedMs = 25_000L, durationMs = 40_000L))
    }

    // --- threshold ---------------------------------------------------------------------------

    @Test
    fun `a tick past the listened threshold reports a value ListenRules counts as listened`() {
        tracker.onItemBecameCurrent(trackId = 1L, durationMs = null, source = ListenSource.QUEUE)
        tracker.onIsPlayingChanged(true)
        advance(ListenRules.LISTENED_CAP_MS)
        tracker.onTick()

        val reported = sink.progresses().last()
        assertThat(reported.listenedMs).isEqualTo(ListenRules.LISTENED_CAP_MS)
        assertThat(ListenRules.isListened(reported.listenedMs, reported.durationMs)).isTrue()
    }

    // --- sources -----------------------------------------------------------------------------

    @Test
    fun `each source passes through unchanged to the start`() {
        ListenSource.entries.forEachIndexed { index, source ->
            tracker.onItemBecameCurrent(trackId = index + 1L, durationMs = 180_000L, source = source)
            tracker.onIsPlayingChanged(true)
            advance(1_000L)
            tracker.onTick()
        }

        assertThat(sink.starts().map { it.source }).isEqualTo(ListenSource.entries.toList())
    }

    // --- release -----------------------------------------------------------------------------

    @Test
    fun `release flushes the current instance's listened time`() {
        tracker.onItemBecameCurrent(trackId = 1L, durationMs = 180_000L, source = ListenSource.USER)
        tracker.onIsPlayingChanged(true)
        advance(8_000L)

        tracker.onRelease()

        assertThat(sink.events.last()).isEqualTo(Event.Progress(listenedMs = 8_000L, durationMs = 180_000L))
        assertThat(sink.starts()).hasSize(1)
    }

    // --- test doubles ------------------------------------------------------------------------

    private sealed interface Event {
        data class Start(
            val trackId: Long,
            val startedAt: Long,
            val durationMs: Long?,
            val source: ListenSource,
        ) : Event

        data class Progress(val listenedMs: Long, val durationMs: Long?) : Event
    }

    /** Records every sink call in order, so a test can assert ordering as well as values. */
    private class RecordingSink : ListenTracker.Sink {
        val events = mutableListOf<Event>()

        override fun onStart(trackId: Long, startedAt: Long, durationMs: Long?, source: ListenSource) {
            events += Event.Start(trackId, startedAt, durationMs, source)
        }

        override fun onProgress(listenedMs: Long, durationMs: Long?) {
            events += Event.Progress(listenedMs, durationMs)
        }

        fun starts(): List<Event.Start> = events.filterIsInstance<Event.Start>()

        fun progresses(): List<Event.Progress> = events.filterIsInstance<Event.Progress>()
    }

    private companion object {
        const val WALL_BASE = 1_700_000_000_000L
    }
}
