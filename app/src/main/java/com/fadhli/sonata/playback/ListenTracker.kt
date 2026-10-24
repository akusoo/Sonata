package com.fadhli.sonata.playback

import com.fadhli.sonata.data.listen.ListenSource

/**
 * The transition-time source rule: a [ListenSource.USER] tag (the track the user tapped) only counts for a
 * transition that is not AUTO or REPEAT, so a repeat-all loop back to a tapped track is QUEUE. A
 * [ListenSource.SMART_SHUFFLE] tag counts for any reason. No tag is QUEUE.
 */
fun resolveListenSource(tag: ListenSource?, transitionReasonIsAutoOrRepeat: Boolean): ListenSource =
    when (tag) {
        ListenSource.SMART_SHUFFLE -> ListenSource.SMART_SHUFFLE
        ListenSource.USER -> if (transitionReasonIsAutoOrRepeat) ListenSource.QUEUE else ListenSource.USER
        ListenSource.QUEUE, null -> ListenSource.QUEUE
    }

/**
 * Pure play-instance tracker that `PlaybackService` feeds from its player. No Android or Media3 types.
 *
 * A play instance starts when a media item becomes current. Playing time accumulates from the monotonic
 * clock only while playing (pauses add nothing; a seek is not an input, so it neither adds nor resets
 * time). A row is only reported once the instance has more than 0 ms of playing time: [Sink.onStart]
 * fires on the first flush after time accrues, with `startedAt` = the wall clock at the moment the
 * instance first began playing. [Sink.onProgress] then carries the instance's total listened ms.
 *
 * Flushes happen on pause, on the next item becoming current, on [onTick], and on [onRelease]. Not thread
 * safe: call from one thread (the service's main looper).
 */
class ListenTracker(
    private val elapsedRealtimeMs: () -> Long,
    private val wallClockMs: () -> Long,
    private val sink: Sink,
) {

    interface Sink {
        /** Once per instance, at its first flush with playing time. */
        fun onStart(trackId: Long, startedAt: Long, durationMs: Long?, source: ListenSource)

        /** Total listened ms (and the best-known duration) of the instance last started. */
        fun onProgress(listenedMs: Long, durationMs: Long?)
    }

    private class Instance(
        val trackId: Long,
        var durationMs: Long?,
        val source: ListenSource,
    ) {
        var accumulatedMs = 0L
        var playedAtWall: Long? = null
        var started = false
        var lastReportedMs = -1L
        var lastReportedDurationMs: Long? = null
    }

    private var current: Instance? = null
    private var playing = false
    private var segmentStartedAt = 0L

    /** Null [trackId] (an item without a MediaStore id) is never reported; the previous instance is still flushed. */
    fun onItemBecameCurrent(trackId: Long?, durationMs: Long?, source: ListenSource) {
        flush()
        current = trackId?.let { Instance(it, durationMs, source) }
        if (playing) {
            segmentStartedAt = elapsedRealtimeMs()
            markPlaying()
        }
    }

    fun onDurationKnown(durationMs: Long?) {
        current?.durationMs = durationMs
    }

    fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying == playing) return
        if (isPlaying) {
            playing = true
            segmentStartedAt = elapsedRealtimeMs()
            markPlaying()
        } else {
            closeSegment()
            playing = false
            flush()
        }
    }

    /** Periodic flush while playing (the service ticks every 30 s) and when the listened threshold is crossed. */
    fun onTick() {
        flush()
    }

    fun onRelease() {
        flush()
        current = null
    }

    /** Listened ms of the current instance so far, including the open playing segment. */
    fun currentListenedMs(): Long = current?.let { totalMs(it) } ?: 0L

    private fun markPlaying() {
        current?.let { if (it.playedAtWall == null) it.playedAtWall = wallClockMs() }
    }

    private fun closeSegment() {
        if (!playing) return
        val now = elapsedRealtimeMs()
        current?.let { it.accumulatedMs += now - segmentStartedAt }
        segmentStartedAt = now
    }

    private fun totalMs(instance: Instance): Long =
        instance.accumulatedMs + if (playing) elapsedRealtimeMs() - segmentStartedAt else 0L

    private fun flush() {
        val instance = current ?: return
        closeSegment()
        val listened = instance.accumulatedMs
        if (listened <= 0L) return
        if (!instance.started) {
            instance.started = true
            sink.onStart(instance.trackId, instance.playedAtWall ?: wallClockMs(), instance.durationMs, instance.source)
        }
        if (listened == instance.lastReportedMs && instance.durationMs == instance.lastReportedDurationMs) return
        instance.lastReportedMs = listened
        instance.lastReportedDurationMs = instance.durationMs
        sink.onProgress(listened, instance.durationMs)
    }
}
