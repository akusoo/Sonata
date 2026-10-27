package com.fadhli.sonata.playback

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.smartshuffle.SmartShuffleSignals
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import kotlin.random.Random
import org.junit.Test

/** The pure rules behind smart shuffle. The listener/controller wiring needs a real MediaController and is not covered here. */
class SmartShuffleTest {

    private fun track(id: Long) = Track(
        id = id,
        title = "Track $id",
        artist = "Artist",
        artistId = 1L,
        album = "Album",
        albumId = 1L,
        durationMs = 180_000L,
        trackNumber = null,
        dateAddedSeconds = 0L,
        contentUri = mockk<Uri>(relaxed = true),
        albumArtUri = mockk<Uri>(relaxed = true),
    )

    private fun library(size: Int) = (1..size).map { track(it.toLong()) }

    /**
     * The picker's old shape, adapted to i67-a's signature: no history, no reference track, no follow track.
     * These tests cover the no-signal path, which is today's plain random pick.
     */
    private fun pick(library: List<Track>, alreadyQueued: Set<Long>, count: Int, random: Random): List<Track> =
        pickSmartShuffleTracks(
            library = library,
            signals = SmartShuffleSignals(),
            alreadyQueued = alreadyQueued,
            playing = null,
            lastQueued = null,
            count = count,
            now = 0L,
            random = random,
        )

    // ---- pickSmartShuffleTracks

    @Test
    fun `a big library gives exactly the requested count`() {
        val picked = pick(library(100), emptySet(), 20, Random(1))
        assertThat(picked).hasSize(20)
    }

    @Test
    fun `picks are distinct`() {
        val picked = pick(library(100), emptySet(), 20, Random(2))
        assertThat(picked.map { it.id }.toSet()).hasSize(20)
    }

    @Test
    fun `already queued tracks are never picked`() {
        val queued = (1L..30L).toSet()
        repeat(20) { seed ->
            val picked = pick(library(50), queued, 20, Random(seed))
            assertThat(picked.map { it.id }.toSet().intersect(queued)).isEmpty()
        }
    }

    @Test
    fun `the current track is excluded when it is in the queued set`() {
        val picked = pick(library(21), setOf(7L), 20, Random(3))
        assertThat(picked.map { it.id }).doesNotContain(7L)
        assertThat(picked).hasSize(20)
    }

    @Test
    fun `a small library uses what is there without repeating`() {
        val picked = pick(library(8), setOf(1L), 20, Random(4))
        assertThat(picked.map { it.id }).containsExactly(2L, 3L, 4L, 5L, 6L, 7L, 8L)
        assertThat(picked.map { it.id }.toSet()).hasSize(picked.size)
    }

    @Test
    fun `nothing left returns empty without crashing`() {
        assertThat(pick(library(5), (1L..5L).toSet(), 20, Random(5))).isEmpty()
        assertThat(pick(emptyList(), emptySet(), 20, Random(5))).isEmpty()
    }

    @Test
    fun `a zero or negative count returns empty`() {
        assertThat(pick(library(10), emptySet(), 0, Random(6))).isEmpty()
        assertThat(pick(library(10), emptySet(), -3, Random(6))).isEmpty()
    }

    @Test
    fun `the same seed gives the same picks and different seeds differ`() {
        val a = pick(library(100), emptySet(), 20, Random(7)).map { it.id }
        val b = pick(library(100), emptySet(), 20, Random(7)).map { it.id }
        val c = pick(library(100), emptySet(), 20, Random(8)).map { it.id }
        assertThat(a).isEqualTo(b)
        assertThat(a).isNotEqualTo(c)
    }

    @Test
    fun `the picks are in random order not library order`() {
        val picked = pick(library(100), emptySet(), 20, Random(9)).map { it.id }
        assertThat(picked).isNotEqualTo(picked.sorted())
    }

    @Test
    fun `the library list is not mutated`() {
        val lib = library(30)
        val before = lib.toList()
        pick(lib, emptySet(), 20, Random(10))
        assertThat(lib).isEqualTo(before)
    }

    // ---- smartShuffleTopUpCount

    @Test
    fun `an empty up next needs the full target`() {
        assertThat(smartShuffleTopUpCount(0)).isEqualTo(20)
    }

    @Test
    fun `a partly drained up next needs the difference`() {
        assertThat(smartShuffleTopUpCount(19)).isEqualTo(1)
        assertThat(smartShuffleTopUpCount(12)).isEqualTo(8)
    }

    @Test
    fun `a full or over-full up next needs nothing`() {
        assertThat(smartShuffleTopUpCount(20)).isEqualTo(0)
        assertThat(smartShuffleTopUpCount(35)).isEqualTo(0)
    }

    @Test
    fun `a custom target is honoured`() {
        assertThat(smartShuffleTopUpCount(2, target = 5)).isEqualTo(3)
    }

    @Test
    fun `the target is 20`() {
        assertThat(SMART_SHUFFLE_TARGET).isEqualTo(20)
    }

    // ---- isUpNextEmpty

    @Test
    fun `the last item current means up next is empty`() {
        assertThat(isUpNextEmpty(currentIndex = 0, queueSize = 1)).isTrue()
        assertThat(isUpNextEmpty(currentIndex = 4, queueSize = 5)).isTrue()
    }

    @Test
    fun `an item after the current one means up next is not empty`() {
        assertThat(isUpNextEmpty(currentIndex = 0, queueSize = 2)).isFalse()
        assertThat(isUpNextEmpty(currentIndex = 2, queueSize = 5)).isFalse()
    }

    @Test
    fun `no current item or an empty queue is not an empty up next`() {
        assertThat(isUpNextEmpty(currentIndex = -1, queueSize = 3)).isFalse()
        assertThat(isUpNextEmpty(currentIndex = 0, queueSize = 0)).isFalse()
        assertThat(isUpNextEmpty(currentIndex = 5, queueSize = 3)).isFalse()
    }
}
