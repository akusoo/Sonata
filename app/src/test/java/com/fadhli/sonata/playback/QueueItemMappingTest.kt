package com.fadhli.sonata.playback

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

/** Covers [QueueItem.from]'s field mapping and the id round-trip it relies on. */
class QueueItemMappingTest {

    @Test
    fun `from maps id and metadata fields`() {
        val artworkUri = fakeUri("art")
        val mediaItem = MediaItem.Builder()
            .setMediaId("42")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("Sunspot")
                    .setArtist("Warp")
                    .setAlbumTitle("Waves")
                    .setArtworkUri(artworkUri)
                    .build(),
            )
            .build()

        val item = QueueItem.from(mediaItem)

        assertThat(item.trackId).isEqualTo(42L)
        assertThat(item.title).isEqualTo("Sunspot")
        assertThat(item.artist).isEqualTo("Warp")
        assertThat(item.album).isEqualTo("Waves")
        assertThat(item.artworkUri).isSameInstanceAs(artworkUri)
    }

    @Test
    fun `from falls back to UNKNOWN_TRACK_ID for a non-numeric media id`() {
        val mediaItem = MediaItem.Builder().setMediaId("not-a-track-id").build()

        assertThat(QueueItem.from(mediaItem).trackId).isEqualTo(UNKNOWN_TRACK_ID)
    }

    @Test
    fun `from defaults missing metadata text fields to empty strings, not null`() {
        val mediaItem = MediaItem.Builder().setMediaId("1").build()

        val item = QueueItem.from(mediaItem)

        assertThat(item.title).isEmpty()
        assertThat(item.artist).isEmpty()
        assertThat(item.album).isEmpty()
        assertThat(item.artworkUri).isNull()
    }

    private fun fakeUri(tag: String): Uri {
        val uri = mockk<Uri>(relaxed = true)
        every { uri.toString() } returns tag
        return uri
    }
}
