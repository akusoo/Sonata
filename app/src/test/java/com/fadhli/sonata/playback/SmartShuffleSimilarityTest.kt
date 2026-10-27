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
 * The "how similar" setting (i67-b, decision 3): the share of picks from outside the playing track's family, per level,
 * with no history. Strict 0.05, balanced 0.15 (i67-a's default, so nothing changes until the setting is changed), free 0.40.
 */
class SmartShuffleSimilarityTest {

    private companion object {
        const val NOW = 1_800_000_000_000L
        const val SAMPLES = 3000
    }

    private fun track(id: Long, genre: String) = Track(
        id = id,
        title = "Track $id",
        artist = "Artist $id",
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

    /** Rock 1..50 and K-Pop 51..100: the playing track is rock, so every K-Pop pick is out of family. */
    private val rockAndPop = (1L..50L).map { track(it, "Rock") } + (51L..100L).map { track(it, "K-Pop") }

    private val rockReference = track(9_000L, "Rock")

    private fun outOfFamilyShareAt(level: SmartShuffleSimilarity): Double {
        val random = Random(7)
        val picks = List(SAMPLES) {
            pickSmartShuffleTracks(
                library = rockAndPop,
                signals = SmartShuffleSignals(),
                alreadyQueued = emptySet(),
                playing = rockReference,
                lastQueued = null,
                count = 1,
                now = NOW,
                random = random,
                similarity = level,
            ).single()
        }
        return picks.count { it.genre == "K-Pop" }.toDouble() / picks.size
    }

    @Test
    fun `with no history strict, balanced and free give an out-of-family share near 0_05, 0_15 and 0_40`() {
        assertWithMessage("strict").that(outOfFamilyShareAt(SmartShuffleSimilarity.STRICT)).isWithin(0.02).of(0.05)
        assertWithMessage("balanced").that(outOfFamilyShareAt(SmartShuffleSimilarity.BALANCED)).isWithin(0.02).of(0.15)
        assertWithMessage("free").that(outOfFamilyShareAt(SmartShuffleSimilarity.FREE)).isWithin(0.03).of(0.40)
    }

    @Test
    fun `the table values are 0_05, 0_15 and 0_40, and balanced is i67-a's default share`() {
        assertThat(SmartShuffleSimilarity.STRICT.outOfFamilyShare).isEqualTo(0.05)
        assertThat(SmartShuffleSimilarity.BALANCED.outOfFamilyShare).isEqualTo(0.15)
        assertThat(SmartShuffleSimilarity.FREE.outOfFamilyShare).isEqualTo(0.40)
        assertThat(SmartShuffleSimilarity.BALANCED.outOfFamilyShare).isEqualTo(SMART_SHUFFLE_OUT_OF_FAMILY_SHARE)
    }

    @Test
    fun `the default level, when none is passed, is balanced`() {
        val random = Random(7)
        val defaulted = List(SAMPLES) {
            pickSmartShuffleTracks(rockAndPop, SmartShuffleSignals(), emptySet(), rockReference, null, 1, NOW, random).single()
        }

        val share = defaulted.count { it.genre == "K-Pop" }.toDouble() / defaulted.size
        assertWithMessage("default share").that(share).isWithin(0.02).of(0.15)
    }
}
