package com.fadhli.sonata.playback

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import org.junit.Test

/**
 * Covers [clampQueueStartIndex] — pulled out of [PlaybackController.playQueue]
 * specifically so this off-by-one-prone index arithmetic has a test that
 * doesn't need a real `MediaController`.
 */
class ClampQueueStartIndexTest {

    @Test
    fun `keeps an in-range index unchanged`() {
        val tracks = fakeTracks(3)

        assertThat(clampQueueStartIndex(tracks, 1)).isEqualTo(1)
    }

    @Test
    fun `clamps a negative index to zero`() {
        val tracks = fakeTracks(3)

        assertThat(clampQueueStartIndex(tracks, -1)).isEqualTo(0)
    }

    @Test
    fun `clamps an index past the end to the last track`() {
        val tracks = fakeTracks(3)

        assertThat(clampQueueStartIndex(tracks, 99)).isEqualTo(2)
    }

    @Test
    fun `a single-track list clamps any index to zero`() {
        val tracks = fakeTracks(1)

        assertThat(clampQueueStartIndex(tracks, 5)).isEqualTo(0)
    }

    private fun fakeTracks(count: Int): List<Track> = (0 until count).map { index ->
        Track(
            id = index.toLong(),
            title = "Track $index",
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
    }
}
