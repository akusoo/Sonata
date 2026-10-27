package com.fadhli.sonata.ui.library

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import org.junit.Test

/**
 * [showsOnThisDayRow] decides whether the "on this day" strip appears on the Tracks tab, under the "most played"
 * strip. It is hidden when there is nothing to show (no history in the window yet is the common case), and hidden
 * while the favorites-only filter or a minimum rating is on, the same rule as [showsMostPlayedRow]: the strip is
 * not filtered, so showing it would contradict that filter. Empty means nothing is drawn at all: no title, no
 * placeholder.
 */
class OnThisDayRowTest {

    @Test
    fun `hidden when there is nothing on this day`() {
        assertThat(showsOnThisDayRow(emptyList(), favoritesOnly = false, minRating = null)).isFalse()
    }

    @Test
    fun `shown when there are tracks on this day and favorites-only is off`() {
        assertThat(showsOnThisDayRow(listOf(fakeTrack(1L)), favoritesOnly = false, minRating = null)).isTrue()
    }

    @Test
    fun `hidden while favorites-only is on, even with tracks on this day`() {
        assertThat(showsOnThisDayRow(listOf(fakeTrack(1L)), favoritesOnly = true, minRating = null)).isFalse()
    }

    @Test
    fun `hidden when there is nothing on this day and favorites-only is on`() {
        assertThat(showsOnThisDayRow(emptyList(), favoritesOnly = true, minRating = null)).isFalse()
    }

    @Test
    fun `hidden while a minimum rating is set, even with tracks on this day`() {
        assertThat(showsOnThisDayRow(listOf(fakeTrack(1L)), favoritesOnly = false, minRating = 3)).isFalse()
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
