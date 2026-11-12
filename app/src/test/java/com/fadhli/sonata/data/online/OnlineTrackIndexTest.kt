package com.fadhli.sonata.data.online

import android.net.Uri
import com.fadhli.sonata.data.library.deriveAlbums
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [buildOnlineTrackIndex] maps a MediaStore track id to the album the online queue knows it by (i116-b). The key must be
 * the one the library sweep uses (`SonataApplication`'s `sweepSource`: `onlineAlbumKey(album.title, album.artist)` over
 * `albums()`, which is `deriveAlbums` over the same tracks), or an art tile would ask for an album the cache never sees.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnlineTrackIndexTest {

    @Test
    fun everyTrackOfAKnownAlbumMapsToThatAlbumsQueueEntry() {
        val tracks = listOf(
            track(id = 1L, albumId = 10L, album = "Abbey Road", artist = "The Beatles"),
            track(id = 2L, albumId = 10L, album = "Abbey Road", artist = "The Beatles"),
            track(id = 3L, albumId = 11L, album = "Thriller", artist = "Michael Jackson"),
        )

        val index = buildOnlineTrackIndex(tracks)

        assertThat(index.keys).containsExactly(1L, 2L, 3L)
        assertThat(index.getValue(1L)).isEqualTo(
            OnlineQueueAlbum(
                key = requireNotNull(onlineAlbumKey("Abbey Road", "The Beatles")),
                local = LocalAlbumForMatch("Abbey Road", "The Beatles", trackCount = 2),
            ),
        )
        assertThat(index.getValue(2L)).isEqualTo(index.getValue(1L))
        assertThat(index.getValue(3L).key).isNotEqualTo(index.getValue(1L).key)
        assertThat(index.getValue(3L).local.trackCount).isEqualTo(1)
    }

    @Test
    fun albumsWithAnUnknownOrBlankTitleOrArtistAreLeftOut() {
        val tracks = listOf(
            track(id = 1L, albumId = 20L, album = "Unknown", artist = "Some Artist"),
            track(id = 2L, albumId = 21L, album = "<unknown>", artist = "Some Artist"),
            track(id = 3L, albumId = 22L, album = "   ", artist = "Some Artist"),
            track(id = 4L, albumId = 23L, album = "Real Album", artist = "Unknown"),
            track(id = 5L, albumId = 24L, album = "Real Album", artist = "  "),
            track(id = 6L, albumId = 25L, album = "Kind of Blue", artist = "Miles Davis"),
        )

        val index = buildOnlineTrackIndex(tracks)

        assertThat(index.keys).containsExactly(6L)
    }

    @Test
    fun theKeyIsTheSweepsKeyForTheSameAlbum_evenWhenTheTagsAreMessy() {
        val tracks = listOf(
            track(id = 1L, albumId = 30L, album = "  Abbey   Road ", artist = "THE beatles"),
            track(id = 2L, albumId = 30L, album = "Abbey Road", artist = "The Beatles"),
            track(id = 3L, albumId = 31L, album = "Thriller", artist = "Michael Jackson"),
        )
        // The sweep: `albums()` (= deriveAlbums over the same tracks), each album keyed by its own title and artist.
        val sweep = deriveAlbums(tracks).associate { album ->
            album.id to OnlineQueueAlbum(
                key = requireNotNull(onlineAlbumKey(album.title, album.artist)),
                local = LocalAlbumForMatch(album.title, album.artist, album.trackCount),
            )
        }

        val index = buildOnlineTrackIndex(tracks)

        assertThat(index.getValue(1L)).isEqualTo(sweep.getValue(30L))
        assertThat(index.getValue(2L)).isEqualTo(sweep.getValue(30L))
        assertThat(index.getValue(3L)).isEqualTo(sweep.getValue(31L))
    }

    @Test
    fun anEmptyLibraryGivesAnEmptyIndex() {
        assertThat(buildOnlineTrackIndex(emptyList())).isEmpty()
    }

    private fun track(id: Long, albumId: Long, album: String, artist: String): Track = Track(
        id = id,
        title = "Track $id",
        artist = artist,
        artistId = 0L,
        album = album,
        albumId = albumId,
        durationMs = 180_000L,
        trackNumber = id.toInt(),
        dateAddedSeconds = 0L,
        contentUri = mockk<Uri>(relaxed = true),
        albumArtUri = mockk<Uri>(relaxed = true),
    )
}
