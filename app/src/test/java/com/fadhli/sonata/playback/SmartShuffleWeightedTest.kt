package com.fadhli.sonata.playback

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.smartshuffle.ListenStat
import com.fadhli.sonata.data.smartshuffle.SmartShuffleSignals
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.mockk
import kotlin.random.Random
import org.junit.Test

/**
 * The weighted pick behind i67-a smart shuffle, driven only through [pickSmartShuffleTracks]. Randomness is a seeded
 * [Random] and time is an injected [NOW], so every run is the same. Share-based checks take many single-track picks
 * and assert a share within a tolerance.
 */
class SmartShuffleWeightedTest {

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val HOUR = 60L * 60 * 1000
        const val DAY = 24 * HOUR
        const val SAMPLES = 1000
        const val TOLERANCE = 0.05
    }

    private fun track(
        id: Long,
        artist: String = "Artist $id",
        albumId: Long = id,
        genre: String? = "Rock",
        year: Int? = null,
    ) = Track(
        id = id,
        title = "Track $id",
        artist = artist,
        artistId = 1L,
        album = "Album $albumId",
        albumId = albumId,
        durationMs = 180_000L,
        trackNumber = null,
        dateAddedSeconds = 0L,
        contentUri = mockk<Uri>(relaxed = true),
        albumArtUri = mockk<Uri>(relaxed = true),
        year = year,
        genre = genre,
    )

    /** The track that is playing: a tagged rock song by an artist no library track shares. */
    private val rockReference = track(id = 9_000L, artist = "Reference", albumId = 9_000L, genre = "Rock", year = 1990)

    private fun pick(
        library: List<Track>,
        signals: SmartShuffleSignals = SmartShuffleSignals(),
        alreadyQueued: Set<Long> = emptySet(),
        playing: Track? = rockReference,
        lastQueued: Track? = null,
        count: Int = 1,
        seed: Int = 1,
    ): List<Track> = pickSmartShuffleTracks(library, signals, alreadyQueued, playing, lastQueued, count, NOW, Random(seed))

    /** [samples] one-track picks, all from one seeded [Random], each a fresh call with nothing queued. */
    private fun singlePicks(
        library: List<Track>,
        signals: SmartShuffleSignals = SmartShuffleSignals(),
        playing: Track? = rockReference,
        samples: Int = SAMPLES,
        seed: Int = 42,
    ): List<Track> {
        val random = Random(seed)
        return List(samples) {
            pickSmartShuffleTracks(library, signals, emptySet(), playing, null, 1, NOW, random).single()
        }
    }

    private fun shareOf(picks: List<Track>, predicate: (Track) -> Boolean): Double =
        picks.count(predicate).toDouble() / picks.size

    private fun assertShare(actual: Double, expected: Double, tolerance: Double = TOLERANCE) {
        assertWithMessage("share of picks (expected %s +/- %s)", expected, tolerance)
            .that(actual).isWithin(tolerance).of(expected)
    }

    private fun sharesArtist(a: Track, b: Track): Boolean =
        a.artists.any { x -> b.artists.any { y -> x.equals(y, ignoreCase = true) } }

    private fun ids(range: LongRange): List<Long> = range.toList()

    // ---- related pool and out-of-family share

    @Test
    fun `same-family tracks are picked about 85 percent of the time and other families about 15`() {
        val rock = (1L..50L).map { track(it) }
        val pop = (51L..100L).map { track(it, genre = "K-Pop") }
        val rockIds = rock.map { it.id }.toSet()

        val picks = singlePicks(rock + pop)

        assertShare(shareOf(picks) { it.id in rockIds }, expected = 0.85)
    }

    @Test
    fun `the relatedness is to the playing track, not to the last queued track`() {
        val rock = (1L..50L).map { track(it) }
        val pop = (51L..100L).map { track(it, genre = "K-Pop") }
        val rockIds = rock.map { it.id }.toSet()
        val lastQueuedPop = track(200L, artist = "Other Pop", albumId = 200L, genre = "K-Pop")
        val random = Random(42)

        val picks = List(SAMPLES) {
            pickSmartShuffleTracks(rock + pop, SmartShuffleSignals(), emptySet(), rockReference, lastQueuedPop, 1, NOW, random)
                .single()
        }

        assertShare(shareOf(picks) { it.id in rockIds }, expected = 0.85)
    }

    @Test
    fun `an unlisted genre is related only to the same genre name`() {
        val gamelan = (1L..10L).map { track(it, genre = "Gamelan") }
        val qawwali = (11L..20L).map { track(it, genre = "Qawwali") }
        val playing = track(9_000L, artist = "Reference", albumId = 9_000L, genre = "gamelan")

        val picks = singlePicks(gamelan + qawwali, playing = playing)

        assertShare(shareOf(picks) { it.genre == "Gamelan" }, expected = 0.85)
    }

    @Test
    fun `an untagged candidate is related only by a shared artist or a year within five`() {
        val sharesArtist = track(1L, artist = "Reference", genre = null)
        val farYear = track(2L, artist = "Band Z", genre = null, year = 1960)
        val closeYear = track(3L, artist = "Band B", genre = null, year = 1993)

        val picks = singlePicks(listOf(sharesArtist, farYear))
        assertShare(shareOf(picks) { it.id == 2L }, expected = 0.15)

        val closeYearPicks = singlePicks(listOf(closeYear, farYear))
        assertShare(shareOf(closeYearPicks) { it.id == 3L }, expected = 0.85)
    }

    @Test
    fun `an untagged reference is related to candidates by artist or close year`() {
        val reference = track(9_000L, artist = "Reference", genre = null, year = 1990)
        val sameArtist = track(1L, artist = "Reference", genre = "Jazz")
        val closeYear = track(2L, artist = "Band B", genre = null, year = 1992)
        val far = track(3L, artist = "Band Z", genre = "Jazz", year = 1960)

        val picks = singlePicks(listOf(sameArtist, closeYear, far), playing = reference)

        assertShare(shareOf(picks) { it.id == 3L }, expected = 0.15)
    }

    @Test
    fun `with no related candidate the whole pool is used`() {
        val jazz = (1L..10L).map { track(it, genre = "Jazz") }

        val picks = singlePicks(jazz, samples = 500)

        assertThat(picks.map { it.id }.toSet()).isEqualTo(jazz.map { it.id }.toSet())
    }

    // ---- hard filters

    @Test
    fun `ratings 1 and 2 are never picked, even when nothing else is left`() {
        val good = (1L..3L).map { track(it) }
        val bad = (4L..8L).map { track(it) }
        val signals = SmartShuffleSignals(
            ratings = mapOf(4L to 1, 5L to 2, 6L to 1, 7L to 2, 8L to 1),
            favorites = setOf(4L),
        )

        val picked = pick(good + bad, signals, count = 20)
        assertThat(picked.map { it.id }).containsExactly(1L, 2L, 3L)

        val sampled = singlePicks(good + bad, signals)
        assertThat(sampled.map { it.id }.toSet().intersect(4L..8L)).isEmpty()
    }

    @Test
    fun `nothing already queued or repeated is picked, and the playing track is never picked`() {
        val library = (1L..50L).map { track(it) }
        val queued = (1L..10L).toSet()
        val playing = library[10] // id 11, in the library and not queued

        for (seed in 1..20) {
            val picked = pick(library, alreadyQueued = queued, playing = playing, count = 20, seed = seed)
            val pickedIds = picked.map { it.id }
            assertThat(pickedIds).hasSize(20)
            assertThat(pickedIds.toSet()).hasSize(20)
            assertThat(pickedIds.toSet().intersect(queued + playing.id)).isEmpty()
        }
    }

    @Test
    fun `a short library gives exactly what is left, never padded`() {
        val library = (1L..6L).map { track(it) }

        val picked = pick(library, alreadyQueued = setOf(1L, 2L), count = 20)

        assertThat(picked.map { it.id }).containsExactly(3L, 4L, 5L, 6L)
    }

    // ---- spread

    private val fiveArtists = (1L..50L).map { track(it, artist = "Artist ${it % 5}", albumId = it % 5) }

    @Test
    fun `consecutive picks never share an artist or album while an alternative exists`() {
        for (seed in 1..20) {
            val picked = pick(fiveArtists, count = 20, seed = seed)
            assertThat(picked).hasSize(20)
            picked.zipWithNext().forEach { (a, b) ->
                assertWithMessage("seed %s: %s then %s", seed, a.id, b.id).that(sharesArtist(a, b)).isFalse()
                assertWithMessage("seed %s: %s then %s", seed, a.id, b.id).that(a.albumId).isNotEqualTo(b.albumId)
            }
        }
    }

    @Test
    fun `the first pick does not follow the last queued track's artist or album`() {
        val lastQueued = track(100L, artist = "Artist 0", albumId = 0L)

        for (seed in 1..20) {
            val first = pick(fiveArtists, lastQueued = lastQueued, count = 1, seed = seed).single()
            assertWithMessage("seed %s", seed).that(sharesArtist(first, lastQueued)).isFalse()
            assertWithMessage("seed %s", seed).that(first.albumId).isNotEqualTo(0L)
        }
    }

    @Test
    fun `the spread rule gives way when every candidate shares the artist`() {
        val solo = (1L..10L).map { track(it, artist = "Solo", albumId = 1L) }

        val picked = pick(solo, lastQueued = track(100L, artist = "Solo", albumId = 1L), count = 5)

        assertThat(picked).hasSize(5)
    }

    // ---- cooldown

    @Test
    fun `a track listened two hours ago is skipped while enough others exist`() {
        val library = (1L..30L).map { track(it) }
        val signals = SmartShuffleSignals(listens = mapOf(1L to ListenStat(1, NOW - 2 * HOUR)))

        for (seed in 1..20) {
            val ids = pick(library, signals, count = 20, seed = seed).map { it.id }
            assertThat(ids).doesNotContain(1L)
        }
    }

    @Test
    fun `a track listened two hours ago comes back when the library is too short to skip it`() {
        val library = (1L..10L).map { track(it) }
        val signals = SmartShuffleSignals(listens = mapOf(1L to ListenStat(1, NOW - 2 * HOUR)))

        val picked = pick(library, signals, count = 10)

        assertThat(picked.map { it.id }).containsExactlyElementsIn(ids(1L..10L))
    }

    @Test
    fun `a track listened ten hours ago is back once the six-hour step applies`() {
        val library = (1L..25L).map { track(it) }
        val signals = SmartShuffleSignals(listens = (1L..8L).associateWith { ListenStat(1, NOW - 10 * HOUR) })

        val picked = pick(library, signals, count = 25)

        // 17 candidates after the 24 h cooldown is short of 20, so the cooldown relaxes to 6 h and all 25 return.
        assertThat(picked.map { it.id }).containsExactlyElementsIn(ids(1L..25L))
    }

    @Test
    fun `a track listened twenty-five hours ago is outside the 24-hour cooldown`() {
        val library = (1L..21L).map { track(it) }
        val signals = SmartShuffleSignals(listens = mapOf(1L to ListenStat(1, NOW - 25 * HOUR)))

        val picked = pick(library, signals, count = 21)

        assertThat(picked.map { it.id }).containsExactlyElementsIn(ids(1L..21L))
    }

    // ---- baskets

    @Test
    fun `high, mid and new baskets are picked about 50, 30 and 20 percent, with three listens high and two mid`() {
        val high = (1L..10L).map { track(it) }
        val mid = (11L..20L).map { track(it) }
        val new = (21L..30L).map { track(it) }
        val signals = SmartShuffleSignals(
            listens = (1L..10L).associateWith { ListenStat(3, NOW - 2 * DAY) } +
                (11L..20L).associateWith { ListenStat(2, NOW - 2 * DAY) },
        )

        val picks = singlePicks(high + mid + new, signals, samples = 3000)

        assertShare(shareOf(picks) { it.id in 1L..10L }, expected = 0.5, tolerance = 0.04)
        assertShare(shareOf(picks) { it.id in 11L..20L }, expected = 0.3, tolerance = 0.04)
        assertShare(shareOf(picks) { it.id in 21L..30L }, expected = 0.2, tolerance = 0.04)
    }

    @Test
    fun `a favorite is in the high basket`() {
        val favorites = (1L..10L).map { track(it) }
        val untouched = (11L..20L).map { track(it) }
        val signals = SmartShuffleSignals(favorites = (1L..10L).toSet())

        val picks = singlePicks(favorites + untouched, signals, samples = 3000)

        // High 0.5 against new 0.2, renormalized: 0.5 / 0.7.
        assertShare(shareOf(picks) { it.id in 1L..10L }, expected = 0.5 / 0.7, tolerance = 0.04)
    }

    @Test
    fun `ratings 4 and 5 are high, rating 3 is neutral`() {
        val rated4 = (1L..5L).map { track(it) }
        val rated5 = (6L..10L).map { track(it) }
        val untouched = (11L..30L).map { track(it) }
        val signals = SmartShuffleSignals(ratings = (1L..5L).associateWith { 4 } + (6L..10L).associateWith { 5 })

        val picks = singlePicks(rated4 + rated5 + untouched, signals, samples = 3000)

        assertShare(shareOf(picks) { it.id in 1L..10L }, expected = 0.5 / 0.7, tolerance = 0.04)
    }

    @Test
    fun `a rating of 3 alone does not make a track high`() {
        val rated3 = (1L..10L).map { track(it) }
        val untouched = (11L..30L).map { track(it) }
        val signals = SmartShuffleSignals(ratings = (1L..10L).associateWith { 3 })

        val picks = singlePicks(rated3 + untouched, signals, samples = 3000)

        // Both groups are new: 10 of 30 tracks, so about one third.
        assertShare(shareOf(picks) { it.id in 1L..10L }, expected = 10.0 / 30.0, tolerance = 0.04)
    }

    @Test
    fun `a tap count alone makes a track mid, not high`() {
        val favorites = (1L..10L).map { track(it) }
        val tappedOnly = (11L..20L).map { track(it) }
        val signals = SmartShuffleSignals(
            favorites = (1L..10L).toSet(),
            tapCounts = (11L..20L).associateWith { 2 },
        )

        val picks = singlePicks(favorites + tappedOnly, signals, samples = 3000)

        // High 0.5 against mid 0.3, renormalized: 0.5 / 0.8.
        assertShare(shareOf(picks) { it.id in 1L..10L }, expected = 0.5 / 0.8, tolerance = 0.04)
    }

    @Test
    fun `an empty basket is skipped and the others renormalize`() {
        val mid = (1L..10L).map { track(it) }
        val new = (11L..20L).map { track(it) }
        val signals = SmartShuffleSignals(listens = (1L..10L).associateWith { ListenStat(1, NOW - 2 * DAY) })

        val picks = singlePicks(mid + new, signals, samples = 3000)

        // No high basket: mid 0.3 against new 0.2, renormalized to 0.6.
        assertShare(shareOf(picks) { it.id in 1L..10L }, expected = 0.6, tolerance = 0.04)
    }

    // ---- fallback ladder and degenerate inputs

    @Test
    fun `with no signals and no genres the pick is a plain random draw over the library`() {
        // Three untagged tracks share the reference's artist. A related pool would take ~85% of picks; plain
        // random takes 3 of 9 (about a third).
        val sharesArtist = listOf(2L, 3L, 4L).map { track(it, artist = "Reference", genre = null) }
        val others = (5L..10L).map { track(it, genre = null) }
        val library = sharesArtist + others + track(1L, genre = null)
        val random = Random(3)

        val picks = List(SAMPLES) {
            pickSmartShuffleTracks(library, SmartShuffleSignals(), setOf(1L), rockReference.copy(genre = null), null, 1, NOW, random)
                .single()
        }

        assertThat(picks.map { it.id }.toSet()).isEqualTo(ids(2L..10L).toSet())
        assertShare(shareOf(picks) { it.id in 2L..4L }, expected = 3.0 / 9.0)
    }

    @Test
    fun `without a playing track the picks still come from the library`() {
        val library = (1L..10L).map { track(it) }

        val picks = singlePicks(library, playing = null, samples = 500)

        assertThat(picks.map { it.id }.toSet()).isEqualTo(ids(1L..10L).toSet())
    }

    @Test
    fun `an empty library returns empty without crashing`() {
        val signals = SmartShuffleSignals(
            ratings = mapOf(4L to 4),
            favorites = setOf(2L),
            listens = mapOf(3L to ListenStat(3, NOW - DAY)),
            tapCounts = mapOf(5L to 1),
        )

        assertThat(pick(emptyList(), signals, count = 20)).isEmpty()
    }

    @Test
    fun `the same seed gives the same weighted picks and a different seed differs`() {
        val library = (1L..60L).map {
            track(it, artist = "Artist ${it % 7}", albumId = it % 7, genre = if (it % 3 == 0L) "Jazz" else "Rock", year = 1980 + (it % 30).toInt())
        }
        val signals = SmartShuffleSignals(
            ratings = mapOf(4L to 1, 5L to 5),
            favorites = setOf(6L),
            listens = mapOf(7L to ListenStat(3, NOW - DAY)),
            tapCounts = mapOf(8L to 2),
        )

        val first = pick(library, signals, count = 20, seed = 11).map { it.id }
        val again = pick(library, signals, count = 20, seed = 11).map { it.id }
        val other = pick(library, signals, count = 20, seed = 12).map { it.id }

        assertThat(first).isEqualTo(again)
        assertThat(first).isNotEqualTo(other)
    }
}
