package com.fadhli.sonata.playback

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.smartshuffle.SmartShuffleSignals
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.mockk
import kotlin.random.Random
import org.junit.Test

/**
 * The learned part of the weighted pick (i67-b, decisions 1 and 3): the out-of-family share is spread over the other
 * families by their learned weight, blended with i67-a's static rule by confidence n / (n + K), and a candidate whose
 * artist Fadli often plays after the reference's artist gets a boost of up to x2. Driven through
 * [pickSmartShuffleTracks] with a seeded [Random] and an injected [NOW]; shares are checked within tolerances.
 */
class SmartShuffleLearnedPickTest {

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val SAMPLES = 3000
        const val TOLERANCE = 0.04
    }

    private val rock = GenreKey.Family(SmartShuffleFamily.ROCK)
    private val pop = GenreKey.Family(SmartShuffleFamily.POP)
    private val jazz = GenreKey.Family(SmartShuffleFamily.JAZZ_BLUES)
    private val hipHop = GenreKey.Family(SmartShuffleFamily.HIPHOP_RNB)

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

    /** The playing track: a rock song by an artist that no library track shares. */
    private val rockReference = track(id = 9_000L, artist = "Reference", genre = "Rock")

    /** Learned counts for transitions out of [from]: `to` maps each destination group to its count. */
    private fun learnedFrom(from: GenreKey, to: Map<GenreKey, Int>): LearnedTransitions =
        LearnedTransitions(genrePairs = to.mapKeys { (destination, _) -> from to destination })

    private fun singlePicks(
        library: List<Track>,
        signals: SmartShuffleSignals = SmartShuffleSignals(),
        playing: Track? = rockReference,
        similarity: SmartShuffleSimilarity = SmartShuffleSimilarity.BALANCED,
        samples: Int = SAMPLES,
        seed: Int = 42,
    ): List<Track> {
        val random = Random(seed)
        return List(samples) {
            pickSmartShuffleTracks(
                library = library,
                signals = signals,
                alreadyQueued = emptySet(),
                playing = playing,
                lastQueued = null,
                count = 1,
                now = NOW,
                random = random,
                similarity = similarity,
            ).single()
        }
    }

    private fun shareOf(picks: List<Track>, predicate: (Track) -> Boolean): Double =
        picks.count(predicate).toDouble() / picks.size

    private fun assertShare(actual: Double, expected: Double, tolerance: Double = TOLERANCE) {
        assertWithMessage("share of picks (expected %s +/- %s)", expected, tolerance)
            .that(actual).isWithin(tolerance).of(expected)
    }

    /** A rock reference, a K-Pop group of 10, a Jazz group of 30. Static split of the out-of-family share: 1/4 pop, 3/4 jazz. */
    private val smallMixed = (1L..50L).map { track(it, genre = "Rock") } +
        (51L..60L).map { track(it, genre = "K-Pop") } +
        (61L..90L).map { track(it, genre = "Jazz") }

    private val popIds = 51L..60L
    private val jazzIds = 61L..90L

    /** Rock 1..50, K-Pop 51..70, Jazz 71..90, Hip Hop 91..110. */
    private val fourFamilies = (1L..50L).map { track(it, genre = "Rock") } +
        (51L..70L).map { track(it, genre = "K-Pop") } +
        (71L..90L).map { track(it, genre = "Jazz") } +
        (91L..110L).map { track(it, genre = "Hip Hop") }

    // ---- learned family weights

    @Test
    fun `a rock reference with ample rock-to-rock history gets almost no pop picks, even on free`() {
        // Rock -> rock 1000 times, rock -> jazz and rock -> hip hop sometimes, rock -> pop never.
        val learned = learnedFrom(rock, mapOf(rock to 1000, jazz to 100, hipHop to 100))

        val picks = singlePicks(fourFamilies, SmartShuffleSignals(learned = learned), similarity = SmartShuffleSimilarity.FREE)

        assertThat(shareOf(picks) { it.id in 51L..70L }).isLessThan(0.02)
    }

    @Test
    fun `learned weights move the out-of-family share between families but do not change its size`() {
        val learned = learnedFrom(rock, mapOf(rock to 1000, jazz to 100, hipHop to 100))

        val picks = singlePicks(fourFamilies, SmartShuffleSignals(learned = learned), similarity = SmartShuffleSimilarity.FREE)

        assertShare(shareOf(picks) { it.genre != "Rock" }, expected = 0.40, tolerance = 0.03)
    }

    @Test
    fun `with an empty history the out-of-family share follows i67-a's static split, by track count`() {
        // Pop 10 tracks, jazz 30: out-of-family 0.15 splits 0.0375 pop and 0.1125 jazz.
        val picks = singlePicks(smallMixed, SmartShuffleSignals(), similarity = SmartShuffleSimilarity.BALANCED)

        assertShare(shareOf(picks) { it.id in popIds }, expected = 0.15 * 10 / 40)
        assertShare(shareOf(picks) { it.id in jazzIds }, expected = 0.15 * 30 / 40)
    }

    @Test
    fun `confidence zero, no transitions out of the reference's group, is exactly the static split`() {
        // Only pop -> rock transitions exist: n = count(rock -> *) = 0, so the learned weights carry no weight.
        val learned = learnedFrom(pop, mapOf(rock to 100))

        val picks = singlePicks(smallMixed, SmartShuffleSignals(learned = learned), similarity = SmartShuffleSimilarity.BALANCED)

        assertShare(shareOf(picks) { it.id in popIds }, expected = 0.15 * 10 / 40)
        assertShare(shareOf(picks) { it.id in jazzIds }, expected = 0.15 * 30 / 40)
    }

    @Test
    fun `a large n follows the learned shares, so rock to jazz only means almost no pop`() {
        // n = 1000 gives confidence 1000 / 1050, so the learned shares dominate the 10-of-40 static split.
        val learned = learnedFrom(rock, mapOf(jazz to 1000))

        val picks = singlePicks(smallMixed, SmartShuffleSignals(learned = learned), similarity = SmartShuffleSimilarity.BALANCED)

        assertThat(shareOf(picks) { it.id in popIds }).isLessThan(0.01)
        assertThat(shareOf(picks) { it.id in jazzIds }).isGreaterThan(0.13)
    }

    @Test
    fun `a reference Fadli often leaves picks fewer related tracks than the 85 percent default`() {
        // Rock -> pop 900 times, rock -> rock 10 times: the related share is scaled down when Fadli often leaves rock.
        // The exact scaling is the implementer's call, so the threshold is loose on purpose.
        val rockLibrary = (1L..50L).map { track(it, genre = "Rock") }
        val popLibrary = (51L..100L).map { track(it, genre = "K-Pop") }
        val learned = learnedFrom(rock, mapOf(pop to 900, rock to 10))

        val picks = singlePicks(rockLibrary + popLibrary, SmartShuffleSignals(learned = learned))

        assertThat(shareOf(picks) { it.genre == "Rock" }).isLessThan(0.6)
    }

    @Test
    fun `a history of always leaving the group cannot push strict far above its one in twenty`() {
        // Same 900 leaves / 10 stays history as above. Learned weights shape the distribution, not the size (decision 3):
        // the history may raise the share, but only to a small multiple of the setting (strict ceiling 0.15).
        val rockLibrary = (1L..50L).map { track(it, genre = "Rock") }
        val popLibrary = (51L..100L).map { track(it, genre = "K-Pop") }
        val learned = learnedFrom(rock, mapOf(pop to 900, rock to 10))

        val picks = singlePicks(
            rockLibrary + popLibrary,
            SmartShuffleSignals(learned = learned),
            similarity = SmartShuffleSimilarity.STRICT,
        )

        assertThat(shareOf(picks) { it.genre != "Rock" }).isAtMost(0.17)
    }

    @Test
    fun `a history of always leaving the group stays within the 60 percent ceiling on free`() {
        val rockLibrary = (1L..50L).map { track(it, genre = "Rock") }
        val popLibrary = (51L..100L).map { track(it, genre = "K-Pop") }
        val learned = learnedFrom(rock, mapOf(pop to 900, rock to 10))

        val picks = singlePicks(
            rockLibrary + popLibrary,
            SmartShuffleSignals(learned = learned),
            similarity = SmartShuffleSimilarity.FREE,
        )

        assertThat(shareOf(picks) { it.genre != "Rock" }).isAtMost(0.63)
    }

    // ---- artist-transition boost

    private val twoBands = listOf(track(1L, artist = "Band A", genre = "Rock"), track(2L, artist = "Band B", genre = "Rock"))

    @Test
    fun `an artist Fadli often plays after the reference artist is boosted to about twice the others`() {
        // Ten transitions Reference -> Band A and none to Band B: Band A weight 2, Band B weight 1.
        val learned = LearnedTransitions(artistPairs = mapOf(("reference" to "band a") to 10))

        val picks = singlePicks(twoBands, SmartShuffleSignals(learned = learned))

        assertShare(shareOf(picks) { it.id == 1L }, expected = 2.0 / 3.0)
    }

    @Test
    fun `the boost stops at twice, however many transitions there are`() {
        // Thirty transitions is well past the full count of ten; the boost is capped at x2, not x3.
        val learned = LearnedTransitions(artistPairs = mapOf(("reference" to "band a") to 30))

        val picks = singlePicks(twoBands, SmartShuffleSignals(learned = learned))

        assertShare(shareOf(picks) { it.id == 1L }, expected = 2.0 / 3.0)
    }

    @Test
    fun `two transitions is below the threshold of three, so there is no boost`() {
        val learned = LearnedTransitions(artistPairs = mapOf(("reference" to "band a") to 2))

        val picks = singlePicks(twoBands, SmartShuffleSignals(learned = learned))

        assertShare(shareOf(picks) { it.id == 1L }, expected = 0.5)
    }

    @Test
    fun `the boost is for the artist played after the reference, not before it or for another artist`() {
        // Band A -> Reference (the wrong direction) and Someone -> Band A (not the reference's artist): no boost.
        val learned = LearnedTransitions(
            artistPairs = mapOf(
                ("band a" to "reference") to 10,
                ("someone" to "band a") to 10,
            ),
        )

        val picks = singlePicks(twoBands, SmartShuffleSignals(learned = learned))

        assertShare(shareOf(picks) { it.id == 1L }, expected = 0.5)
    }
}
