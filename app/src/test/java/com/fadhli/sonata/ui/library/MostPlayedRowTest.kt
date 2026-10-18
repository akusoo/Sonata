package com.fadhli.sonata.ui.library

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import org.junit.Test

/**
 * [showsMostPlayedRow] decides whether the "most played" strip appears at the
 * top of the Tracks tab. It is hidden when there is no play data yet, and
 * hidden while the favorites-only filter is on, because the strip is not
 * filtered and would contradict that filter.
 */
class MostPlayedRowTest {

    @Test
    fun `hidden when there is no play data yet`() {
        assertThat(showsMostPlayedRow(emptyList(), favoritesOnly = false)).isFalse()
    }

    @Test
    fun `shown when there are most-played tracks and favorites-only is off`() {
        assertThat(showsMostPlayedRow(listOf(fakeTrack(1L)), favoritesOnly = false)).isTrue()
    }

    @Test
    fun `hidden while favorites-only is on, even with play data`() {
        assertThat(showsMostPlayedRow(listOf(fakeTrack(1L)), favoritesOnly = true)).isFalse()
    }

    @Test
    fun `hidden when both empty and favorites-only is on`() {
        assertThat(showsMostPlayedRow(emptyList(), favoritesOnly = true)).isFalse()
    }

    private fun fakeTrack(id: Long): Track = Track(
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
}
