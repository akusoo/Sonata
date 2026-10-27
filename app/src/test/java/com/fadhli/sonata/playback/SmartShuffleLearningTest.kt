package com.fadhli.sonata.playback

import android.net.Uri
import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import org.junit.Test

/**
 * `learnTransitions` (i67-b, decision 1): consecutive LISTENED plays A -> B, where B started at most 30 minutes after
 * A's start plus A's listened time. Counted per (genre group of A, genre group of B) and per (primary artist of A,
 * primary artist of B). Pure: plays and tracks in, counts out. No Android types beyond the Track fixture's Uri mock.
 *
 * Listened versus skipped follows `ListenRules` (listenedMs >= min(30 s, duration / 2)): a play of 60 s on a 3 min track
 * is listened, a play of 5 s is skipped.
 */
class SmartShuffleLearningTest {

    private companion object {
        const val T0 = 1_000_000_000L
        const val MIN = 60_000L
        const val LISTENED_MS = 60_000L
        const val SKIPPED_MS = 5_000L
        const val TRACK_MS = 180_000L
    }

    private fun track(
        id: Long,
        artist: String = "Artist $id",
        genre: String? = "Rock",
    ) = Track(
        id = id,
        title = "Track $id",
        artist = artist,
        artistId = 1L,
        album = "Album $id",
        albumId = id,
        durationMs = TRACK_MS,
        trackNumber = null,
        dateAddedSeconds = 0L,
        contentUri = mockk<Uri>(relaxed = true),
        albumArtUri = mockk<Uri>(relaxed = true),
        genre = genre,
    )

    private fun play(
        trackId: Long,
        startedAt: Long,
        listenedMs: Long = LISTENED_MS,
        durationMs: Long? = TRACK_MS,
        source: String = "QUEUE",
    ) = ListenEntity(
        trackId = trackId,
        startedAt = startedAt,
        listenedMs = listenedMs,
        durationMs = durationMs,
        source = source,
    )

    private fun learn(plays: List<ListenEntity>, vararg tracks: Track): LearnedTransitions =
        learnTransitions(plays, tracks.associateBy { it.id })

    private val rock = GenreKey.Family(SmartShuffleFamily.ROCK)
    private val pop = GenreKey.Family(SmartShuffleFamily.POP)
    private val jazz = GenreKey.Family(SmartShuffleFamily.JAZZ_BLUES)

    // ---- what counts as a transition

    @Test
    fun `two listened plays a few minutes apart are one transition, oldest to newest`() {
        // Newest first, the way ListenRepository hands them over. The pair is A (older, rock) -> B (newer, pop).
        val plays = listOf(play(2L, T0 + 5 * MIN), play(1L, T0))

        val learned = learn(plays, track(1L, genre = "Rock"), track(2L, genre = "K-Pop"))

        assertThat(learned.genrePairs).containsExactly(rock to pop, 1)
        assertThat(learned.genrePairs).doesNotContainKey(pop to rock)
    }

    @Test
    fun `the order the plays arrive in does not change the result`() {
        val tracks = arrayOf(track(1L, genre = "Rock"), track(2L, genre = "K-Pop"), track(3L, genre = "Jazz"))
        val oldestFirst = listOf(play(1L, T0), play(2L, T0 + 5 * MIN), play(3L, T0 + 10 * MIN))

        assertThat(learn(oldestFirst.reversed(), *tracks)).isEqualTo(learn(oldestFirst, *tracks))
    }

    @Test
    fun `a gap of exactly thirty minutes after the listened end still counts`() {
        // A listened for one minute from T0; B starts 30 minutes after that listened end.
        val plays = listOf(play(1L, T0), play(2L, T0 + LISTENED_MS + 30 * MIN))

        val learned = learn(plays, track(1L, genre = "Rock"), track(2L, genre = "K-Pop"))

        assertThat(learned.genrePairs).containsExactly(rock to pop, 1)
    }

    @Test
    fun `a gap of thirty minutes and one millisecond does not count`() {
        val plays = listOf(play(1L, T0), play(2L, T0 + LISTENED_MS + 30 * MIN + 1))

        val learned = learn(plays, track(1L, genre = "Rock"), track(2L, genre = "K-Pop"))

        assertThat(learned.genrePairs).isEmpty()
    }

    @Test
    fun `the gap is measured from the listened end of A, not from its start`() {
        // A listened for ten minutes (a 20 minute track). B starts 40 minutes after A's start, which is 30 minutes
        // after A's listened end: it counts.
        val a = play(1L, T0, listenedMs = 10 * MIN, durationMs = 20 * MIN)
        val b = play(2L, T0 + 40 * MIN)

        val learned = learn(listOf(b, a), track(1L, genre = "Rock"), track(2L, genre = "K-Pop"))

        assertThat(learned.genrePairs).containsExactly(rock to pop, 1)
    }

    @Test
    fun `a short listen of A leaves more than thirty minutes of gap and does not count`() {
        // A listened for one minute; B starts 39 minutes after A's start (38 minutes after A's listened end).
        val plays = listOf(play(1L, T0), play(2L, T0 + 39 * MIN))

        val learned = learn(plays, track(1L, genre = "Rock"), track(2L, genre = "K-Pop"))

        assertThat(learned.genrePairs).isEmpty()
    }

    @Test
    fun `a skipped play never forms a transition on its own`() {
        // A is listened, S is skipped (5 s). Nothing else plays, so no pair exists.
        val plays = listOf(play(1L, T0), play(2L, T0 + 2 * MIN, listenedMs = SKIPPED_MS))

        val learned = learn(plays, track(1L, genre = "Rock"), track(2L, genre = "K-Pop"))

        assertThat(learned.genrePairs).isEmpty()
        assertThat(learned.artistPairs).isEmpty()
    }

    @Test
    fun `a skipped play between two listened plays does not break the pair, because only listened plays are paired`() {
        // Decision reading of "consecutive listened plays": the skip is filtered out first, so A -> B still counts.
        val plays = listOf(
            play(1L, T0),
            play(3L, T0 + 2 * MIN, listenedMs = SKIPPED_MS, source = "SMART_SHUFFLE"),
            play(2L, T0 + 4 * MIN),
        )

        val learned = learn(plays, track(1L, genre = "Rock"), track(2L, genre = "K-Pop"), track(3L, genre = "Jazz"))

        assertThat(learned.genrePairs).containsExactly(rock to pop, 1)
    }

    @Test
    fun `plays from every source count, USER, SMART_SHUFFLE and QUEUE alike`() {
        val plays = listOf(
            play(1L, T0, source = "USER"),
            play(2L, T0 + 4 * MIN, source = "SMART_SHUFFLE"),
            play(3L, T0 + 8 * MIN, source = "QUEUE"),
        )

        val learned = learn(plays, track(1L, genre = "Rock"), track(2L, genre = "K-Pop"), track(3L, genre = "Jazz"))

        assertThat(learned.genrePairs.values.sum()).isEqualTo(2)
        assertThat(learned.genrePairs).containsExactly(rock to pop, 1, pop to jazz, 1)
    }

    @Test
    fun `repeated transitions add up`() {
        // Four rock plays in a row: three rock -> rock transitions.
        val plays = (0L..3L).map { play(it + 1, T0 + it * 4 * MIN) }.reversed()

        val learned = learn(plays, *Array(4) { track(it + 1L, genre = "Rock") })

        assertThat(learned.genrePairs).containsExactly(rock to rock, 3)
    }

    @Test
    fun `a track no longer in the library does not form a pair`() {
        // Decision: its genre and artist are unknown, so the pair is dropped rather than keyed as "no genre".
        val plays = listOf(play(1L, T0), play(2L, T0 + 2 * MIN))

        val learned = learn(plays, track(1L, genre = "Rock"))

        assertThat(learned.genrePairs).isEmpty()
        assertThat(learned.artistPairs).isEmpty()
    }

    @Test
    fun `no listened plays learn nothing`() {
        assertThat(learn(emptyList())).isEqualTo(LearnedTransitions.EMPTY)
    }

    // ---- keys

    @Test
    fun `OTHER genres are keyed by their normalized name, not as a family`() {
        // Gamelan and Qawwali are both OTHER. The name is trimmed and lowercased, so "  GAMELAN " is the same key.
        val plays = listOf(play(3L, T0 + 8 * MIN), play(2L, T0 + 4 * MIN), play(1L, T0))

        val learned = learn(
            plays,
            track(1L, genre = "Gamelan"),
            track(2L, genre = "Qawwali"),
            track(3L, genre = "  GAMELAN "),
        )

        assertThat(learned.genrePairs).containsExactly(
            GenreKey.Named("gamelan") to GenreKey.Named("qawwali"), 1,
            GenreKey.Named("qawwali") to GenreKey.Named("gamelan"), 1,
        )
    }

    @Test
    fun `a track with no genre, null or blank, is keyed as None`() {
        val plays = listOf(play(3L, T0 + 8 * MIN), play(2L, T0 + 4 * MIN), play(1L, T0))

        val learned = learn(
            plays,
            track(1L, genre = "Rock"),
            track(2L, genre = null),
            track(3L, genre = "   "),
        )

        assertThat(learned.genrePairs).containsExactly(
            rock to GenreKey.None, 1,
            GenreKey.None to GenreKey.None, 1,
        )
    }

    @Test
    fun `primary-artist pairs are counted, trimmed and lowercased`() {
        val plays = listOf(play(2L, T0 + 4 * MIN), play(1L, T0))

        val learned = learn(
            plays,
            track(1L, artist = " Band A ", genre = "Rock"),
            track(2L, artist = "Band B", genre = "Rock"),
        )

        assertThat(learned.artistPairs).containsExactly("band a" to "band b", 1)
    }
}
