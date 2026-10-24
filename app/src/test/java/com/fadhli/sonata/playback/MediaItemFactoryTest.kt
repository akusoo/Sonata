package com.fadhli.sonata.playback

import android.net.Uri
import com.fadhli.sonata.data.listen.ListenSource
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Covers [Track.toMediaItem]'s field mapping. Pure construction logic — no
 * `ExoPlayer`/`MediaSession` involved. Robolectric only because the listen-source
 * extra is a `Bundle`, whose getters the plain JVM android.jar does not implement.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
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

    @Test
    fun `toMediaItem stores the listen source name in extras under EXTRA_LISTEN_SOURCE`() {
        ListenSource.entries.forEach { source ->
            val track = fakeTrack(id = 5L, title = "Tune", artist = "Band", album = "Disc", trackNumber = null)

            val mediaItem = track.toMediaItem(source = source)

            assertThat(mediaItem.mediaId).isEqualTo("5")
            assertThat(mediaItem.mediaMetadata.extras?.getString(EXTRA_LISTEN_SOURCE)).isEqualTo(source.name)
        }
    }

    @Test
    fun `toMediaItem carries the track duration in extras so listening history knows it at a transition`() {
        val track = fakeTrack(id = 8L, title = "Tune", artist = "Band", album = "Disc", trackNumber = null)

        val mediaItem = track.toMediaItem()

        // fakeTrack is 180_000 ms. The player may still report an unset duration right after an auto-advance.
        assertThat(mediaItem.mediaMetadata.extras?.getLong(EXTRA_DURATION_MS)).isEqualTo(180_000L)
    }

    @Test
    fun `toMediaItem sets no listen source extra when no source is given`() {
        val track = fakeTrack(id = 6L, title = "Tune", artist = "Band", album = "Disc", trackNumber = null)

        val mediaItem = track.toMediaItem()

        assertThat(mediaItem.mediaMetadata.extras?.containsKey(EXTRA_LISTEN_SOURCE) ?: false).isFalse()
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
