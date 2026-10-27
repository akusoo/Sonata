package com.fadhli.sonata.playback

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.smartshuffle.ListenStat
import com.fadhli.sonata.data.smartshuffle.SkippedSuggestion
import com.fadhli.sonata.data.smartshuffle.SmartShuffleSignals
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.mockk
import kotlin.random.Random
import org.junit.Test

/**
 * The skip penalties of the weighted pick (i67-b, decision 2), driven through [pickSmartShuffleTracks]:
 *
 *  - Persistent, per track: each SKIPPED smart-shuffle suggestion in the last 60 days halves the track's weight
 *    (floor 0.125); a later LISTENED play of the track (any source) clears it; older skips are ignored.
 *  - Session only, per artist and per exact genre: during the current session each skipped suggestion multiplies the
 *    weight of candidates sharing an artist by 0.5 (floor 0.25) and sharing the exact genre by 0.75 (floor 0.5). A
 *    session starts at [sessionStartedAt]; a skip from before it does not count.
 *
 * Shares are over seeded single-track picks with a tolerance, so each run is the same.
 */
class SmartShuffleSkipPickTest {

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val MIN = 60L * 1000
        const val HOUR = 60 * MIN
        const val DAY = 24 * HOUR
        const val SAMPLES = 3000
        const val TOLERANCE = 0.03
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
        durationMs = 180_000L,
        trackNumber = null,
        dateAddedSeconds = 0L,
        contentUri = mockk<Uri>(relaxed = true),
        albumArtUri = mockk<Uri>(relaxed = true),
        genre = genre,
    )

    private val rockReference = track(id = 9_000L, artist = "Reference", genre = "Rock")

    /** A skipped smart-shuffle suggestion of [trackId], [daysAgo] days before [NOW]. */
    private fun skipDaysAgo(trackId: Long, daysAgo: Long) = SkippedSuggestion(trackId, NOW - daysAgo * DAY)

    /** A skipped smart-shuffle suggestion of [trackId], [minutesAgo] minutes before [NOW]. */
    private fun skipMinutesAgo(trackId: Long, minutesAgo: Long) = SkippedSuggestion(trackId, NOW - minutesAgo * MIN)

    /**
     * Seeded single-track picks. [alreadyQueued] is how the controller passes a skipped track still in Up Next (it
     * stays in the queue after it was skipped), so the session tests keep the skipped track out of the sample.
     */
    private fun singlePicks(
        library: List<Track>,
        signals: SmartShuffleSignals,
        playing: Track? = rockReference,
        alreadyQueued: Set<Long> = emptySet(),
        sessionStartedAt: Long? = null,
        samples: Int = SAMPLES,
        seed: Int = 42,
    ): List<Track> {
        val random = Random(seed)
        return List(samples) {
            pickSmartShuffleTracks(
                library = library,
                signals = signals,
                alreadyQueued = alreadyQueued,
                playing = playing,
                lastQueued = null,
                count = 1,
                now = NOW,
                random = random,
                sessionStartedAt = sessionStartedAt,
            ).single()
        }
    }

    private fun shareOf(picks: List<Track>, predicate: (Track) -> Boolean): Double =
        picks.count(predicate).toDouble() / picks.size

    private fun assertShare(actual: Double, expected: Double, tolerance: Double = TOLERANCE) {
        assertWithMessage("share of picks (expected %s +/- %s)", expected, tolerance)
            .that(actual).isWithin(tolerance).of(expected)
    }

    /** Two equal rock neighbours by different artists: track 1 and track 2. */
    private val twoNeighbours = listOf(track(1L), track(2L))

    // ---- persistent per-track penalty

    @Test
    fun `a track skipped twice as a suggestion in the last 60 days is picked about a quarter as often as its neighbour`() {
        val signals = SmartShuffleSignals(skippedSuggestions = listOf(skipDaysAgo(1L, 2), skipDaysAgo(1L, 1)))

        val picks = singlePicks(twoNeighbours, signals)

        // Weights 0.25 and 1: track 1 gets 0.25 / 1.25 = 0.2 of the picks, a quarter of its neighbour's count.
        assertShare(shareOf(picks) { it.id == 1L }, expected = 0.2)
    }

    @Test
    fun `a later listened play of the track clears its skip penalty, while a track without one keeps it`() {
        // Track 1 was skipped twice (10 and 9 days ago) and listened to 5 days ago, after the skips: cleared, weight 1.
        // Track 2 was skipped the same way and listened to 15 days ago, before the skips: penalty stays, weight 0.25.
        // Track 3 is a plain neighbour: weight 1. Every track is listened once, so all three are in the MID basket.
        val library = listOf(track(1L), track(2L), track(3L))
        val signals = SmartShuffleSignals(
            listens = mapOf(
                1L to ListenStat(listenedCount = 1, lastListenedAt = NOW - 5 * DAY),
                2L to ListenStat(listenedCount = 1, lastListenedAt = NOW - 15 * DAY),
                3L to ListenStat(listenedCount = 1, lastListenedAt = NOW - 15 * DAY),
            ),
            skippedSuggestions = listOf(
                skipDaysAgo(1L, 10), skipDaysAgo(1L, 9),
                skipDaysAgo(2L, 10), skipDaysAgo(2L, 9),
            ),
        )

        val picks = singlePicks(library, signals)

        // Weights 1, 0.25, 1: track 1 gets 1 / 2.25, track 2 gets 0.25 / 2.25.
        assertShare(shareOf(picks) { it.id == 1L }, expected = 1.0 / 2.25)
        assertShare(shareOf(picks) { it.id == 2L }, expected = 0.25 / 2.25)
    }

    @Test
    fun `a listen from before the skips does not clear the penalty`() {
        // Same shape as above, but the listen (15 days ago) is older than both skips (9 and 10 days ago).
        val signals = SmartShuffleSignals(
            listens = mapOf(
                1L to ListenStat(listenedCount = 1, lastListenedAt = NOW - 15 * DAY),
                2L to ListenStat(listenedCount = 1, lastListenedAt = NOW - 15 * DAY),
            ),
            skippedSuggestions = listOf(skipDaysAgo(1L, 10), skipDaysAgo(1L, 9)),
        )

        val picks = singlePicks(twoNeighbours, signals)

        assertShare(shareOf(picks) { it.id == 1L }, expected = 0.2)
    }

    @Test
    fun `skips older than 60 days are ignored, while two recent skips still count`() {
        // Track 1: two skips at 61 and 75 days, ignored, weight 1. Track 2: two recent skips, weight 0.25. Track 3: weight 1.
        val library = listOf(track(1L), track(2L), track(3L))
        val signals = SmartShuffleSignals(
            skippedSuggestions = listOf(
                skipDaysAgo(1L, 61), skipDaysAgo(1L, 75),
                skipDaysAgo(2L, 2), skipDaysAgo(2L, 1),
            ),
        )

        val picks = singlePicks(library, signals)

        assertShare(shareOf(picks) { it.id == 1L }, expected = 1.0 / 2.25)
        assertShare(shareOf(picks) { it.id == 2L }, expected = 0.25 / 2.25)
    }

    @Test
    fun `only the skips inside the 60-day window count when a track has both`() {
        // One recent skip (weight 0.5) and one from 90 days ago (ignored): 0.5 / 1.5 = one third.
        val signals = SmartShuffleSignals(skippedSuggestions = listOf(skipDaysAgo(1L, 2), skipDaysAgo(1L, 90)))

        val picks = singlePicks(twoNeighbours, signals)

        assertShare(shareOf(picks) { it.id == 1L }, expected = 1.0 / 3.0)
    }

    @Test
    fun `the per-track penalty floors at one eighth`() {
        // Five recent skips would be 1/32 unfloored. The floor 0.125 gives 0.125 / 1.125 = one ninth.
        val signals = SmartShuffleSignals(
            skippedSuggestions = (1L..5L).map { skipDaysAgo(1L, it) },
        )

        val picks = singlePicks(twoNeighbours, signals)

        assertShare(shareOf(picks) { it.id == 1L }, expected = 0.125 / 1.125, tolerance = 0.02)
    }

    @Test
    fun `the per-track penalty still applies when the library has no genres at all`() {
        // Untagged everywhere and no history of listens: the picker must not fall back to a plain uniform draw while
        // skips exist. Untagged tracks are unrelated to the untagged reference, so the pool is the whole library.
        val untagged = listOf(track(1L, genre = null), track(2L, genre = null))
        val reference = rockReference.copy(genre = null)
        val signals = SmartShuffleSignals(skippedSuggestions = listOf(skipDaysAgo(1L, 2), skipDaysAgo(1L, 1)))

        val picks = singlePicks(untagged, signals, playing = reference)

        assertShare(shareOf(picks) { it.id == 1L }, expected = 0.2)
    }

    // ---- session penalty (per artist, per exact genre)

    @Test
    fun `after a skip by an artist in this session, that artist's other tracks are picked about half as often`() {
        // Track 1 (artist X, jazz) was skipped in this session and stays in Up Next, so it is in alreadyQueued.
        // X's five rock tracks (2..6) against Y's five rock tracks (7..11): X weight 0.5 each, Y weight 1 each.
        val library = listOf(track(1L, artist = "X", genre = "Jazz")) +
            (2L..6L).map { track(it, artist = "X") } +
            (7L..11L).map { track(it, artist = "Y") }
        val signals = SmartShuffleSignals(skippedSuggestions = listOf(skipMinutesAgo(1L, 30)))

        val picks = singlePicks(library, signals, alreadyQueued = setOf(1L), sessionStartedAt = NOW - HOUR)

        assertShare(shareOf(picks) { it.artist == "X" }, expected = 2.5 / 7.5)
    }

    @Test
    fun `the artist penalty floors at one quarter`() {
        // Four skips by X in this session would be 1/16 unfloored; the floor 0.25 gives X weight 0.25 each.
        val library = (1L..4L).map { track(it, artist = "X", genre = "Jazz") } +
            (5L..9L).map { track(it, artist = "X") } +
            (10L..14L).map { track(it, artist = "Y") }
        val signals = SmartShuffleSignals(
            skippedSuggestions = listOf(skipMinutesAgo(1L, 40), skipMinutesAgo(2L, 30), skipMinutesAgo(3L, 20), skipMinutesAgo(4L, 10)),
        )

        val picks = singlePicks(
            library,
            signals,
            alreadyQueued = setOf(1L, 2L, 3L, 4L),
            sessionStartedAt = NOW - HOUR,
        )

        // X: five tracks at 0.25; Y: five tracks at 1. Share of X = 1.25 / 6.25 = 0.2.
        assertShare(shareOf(picks) { it.artist == "X" }, expected = 0.2)
    }

    @Test
    fun `after a skip of an exact genre in this session, that genre is picked about three quarters as often`() {
        // Track 1 (artist Z, exact genre "Rock") was skipped in this session. Group G is "Rock" (weight 0.75 each),
        // group H is "Punk" (same family, not the exact genre, weight 1 each). Both are related to the reference.
        val library = listOf(track(1L, artist = "Z", genre = "Rock")) +
            (2L..11L).map { track(it, genre = "Rock") } +
            (12L..21L).map { track(it, genre = "Punk") }
        val signals = SmartShuffleSignals(skippedSuggestions = listOf(skipMinutesAgo(1L, 30)))

        val picks = singlePicks(library, signals, alreadyQueued = setOf(1L), sessionStartedAt = NOW - HOUR)

        assertShare(shareOf(picks) { it.genre == "Rock" }, expected = 7.5 / 17.5, tolerance = 0.04)
    }

    @Test
    fun `the session penalty does not carry into a new session, but does apply inside the current one`() {
        // Track 1 (artist X, jazz) was skipped two hours ago, before this session (started an hour ago): no penalty for X.
        // Track 2 (artist W, jazz) was skipped in this session: W weight 0.5 per track. Y is a plain artist.
        // Pool: X 3..7 (weight 1 each), W 8..12 (0.5 each), Y 13..17 (weight 1 each).
        val library = listOf(track(1L, artist = "X", genre = "Jazz"), track(2L, artist = "W", genre = "Jazz")) +
            (3L..7L).map { track(it, artist = "X") } +
            (8L..12L).map { track(it, artist = "W") } +
            (13L..17L).map { track(it, artist = "Y") }
        val signals = SmartShuffleSignals(
            skippedSuggestions = listOf(SkippedSuggestion(1L, NOW - 2 * HOUR), SkippedSuggestion(2L, NOW - 30 * MIN)),
        )

        val picks = singlePicks(library, signals, alreadyQueued = setOf(1L, 2L), sessionStartedAt = NOW - HOUR)

        assertShare(shareOf(picks) { it.artist == "X" }, expected = 5.0 / 12.5)
        assertShare(shareOf(picks) { it.artist == "W" }, expected = 2.5 / 12.5)
    }

    @Test
    fun `the play row of the track that is playing right now is not a skip, so it does not penalise its artist`() {
        // An in-progress play has listenedMs 0 for its first 30 s, so the signals count it as a skipped suggestion.
        // Track 1 (artist X) is playing and has such a row in this session: X's other tracks must keep weight 1.
        val playing = track(1L, artist = "X")
        val library = listOf(playing) + (2L..6L).map { track(it, artist = "X") } + (7L..11L).map { track(it, artist = "Y") }
        val signals = SmartShuffleSignals(skippedSuggestions = listOf(skipMinutesAgo(1L, 1)))

        val picks = singlePicks(library, signals, playing = playing, sessionStartedAt = NOW - HOUR)

        assertShare(shareOf(picks) { it.artist == "X" }, expected = 0.5)
    }
}
