package com.fadhli.sonata.ui.library

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import org.junit.Test

/**
 * [showsMostPlayedRow] decides whether the "most played" strip appears at the
 * top of the Tracks tab. It is hidden when there is no play data yet, and
 * hidden while the favorites-only filter or a minimum rating (i66-b) is on,
 * because the strip is not filtered and would contradict that filter.
 */
class MostPlayedRowTest {

    @Test
    fun `hidden when there is no play data yet`() {
        assertThat(showsMostPlayedRow(emptyList(), favoritesOnly = false, minRating = null)).isFalse()
    }

    @Test
    fun `shown when there are most-played tracks and favorites-only is off`() {
        assertThat(showsMostPlayedRow(listOf(fakeTrack(1L)), favoritesOnly = false, minRating = null)).isTrue()
    }

    @Test
    fun `hidden while favorites-only is on, even with play data`() {
        assertThat(showsMostPlayedRow(listOf(fakeTrack(1L)), favoritesOnly = true, minRating = null)).isFalse()
    }

    @Test
    fun `hidden when both empty and favorites-only is on`() {
        assertThat(showsMostPlayedRow(emptyList(), favoritesOnly = true, minRating = null)).isFalse()
    }

    // ========== minimum rating (i66-b) ==========

    @Test
    fun `hidden while a minimum rating is set, even with play data`() {
        assertThat(showsMostPlayedRow(listOf(fakeTrack(1L)), favoritesOnly = false, minRating = 3)).isFalse()
    }

    @Test
    fun `shown when the minimum rating is off and favorites-only is off`() {
        assertThat(showsMostPlayedRow(listOf(fakeTrack(1L)), favoritesOnly = false, minRating = null)).isTrue()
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
