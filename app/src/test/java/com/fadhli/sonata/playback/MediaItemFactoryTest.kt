package com.fadhli.sonata.playback

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import org.junit.Test

/**
 * Covers [Track.toMediaItem]'s field mapping. Pure construction logic — no
 * `ExoPlayer`/`MediaSession` involved — so this runs as a plain JVM unit
 * test.
 */
class MediaItemFactoryTest {

    @Test
    fun `toMediaItem maps id, uri and metadata fields`() {
        val track = fakeTrack(
            id = 42L,
            title = "Sunspot",
            artist = "Warp",
            album = "Waves",
            trackNumber = 4,
        )

        val mediaItem = track.toMediaItem()

        assertThat(mediaItem.mediaId).isEqualTo("42")
        assertThat(mediaItem.localConfiguration?.uri).isSameInstanceAs(track.contentUri)
        assertThat(mediaItem.mediaMetadata.title).isEqualTo("Sunspot")
        assertThat(mediaItem.mediaMetadata.artist).isEqualTo("Warp")
        assertThat(mediaItem.mediaMetadata.albumTitle).isEqualTo("Waves")
        assertThat(mediaItem.mediaMetadata.artworkUri).isEqualTo(track.albumArtUri)
        assertThat(mediaItem.mediaMetadata.trackNumber).isEqualTo(4)
        assertThat(mediaItem.mediaMetadata.isPlayable).isTrue()
        assertThat(mediaItem.mediaMetadata.isBrowsable).isFalse()
    }

    @Test
    fun `toMediaItem leaves track number null when Track has none`() {
        val track = fakeTrack(
            id = 1L,
            title = "Intro",
            artist = "Artist",
            album = "Album",
            trackNumber = null,
        )

        val mediaItem = track.toMediaItem()

        assertThat(mediaItem.mediaMetadata.trackNumber).isNull()
    }

    private fun fakeTrack(
        id: Long,
        title: String,
        artist: String,
        album: String,
        trackNumber: Int?,
    ): Track = Track(
        id = id,
        title = title,
        artist = artist,
        artistId = 1L,
        album = album,
        albumId = 2L,
        durationMs = 180_000L,
        trackNumber = trackNumber,
        dateAddedSeconds = 0L,
        contentUri = fakeUri("content:$id"),
        albumArtUri = fakeUri("art:2"),
    )

    private fun fakeUri(tag: String): Uri {
        val uri = mockk<Uri>(relaxed = true)
        every { uri.toString() } returns tag
        return uri
    }
}
