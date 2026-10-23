package com.fadhli.sonata.ui.detail

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * Covers the artist detail album strip for collaboration tracks (3c-14). The strip used to filter
 * `Album.artistId == artistId`, which breaks once artist identity is the synthetic name id: an
 * album's `artistId` is still MediaStore's (its first track's) id. The strip must instead show every
 * album holding one of the artist's own tracks, collaborations included.
 */
class ArtistDetailCollaborationTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    init {
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } answers { mockk<Uri>() }
    }

    // Any id will do: the ViewModel only compares the ids it is handed. A literal (not
    // syntheticArtistId) keeps these tests failing on the album-strip assertion, not on a stub.
    private val otherId = 424_242L

    @Test
    fun `album strip includes albums holding a collaboration track of the artist`() =
        runTest(mainDispatcherRule.dispatcher) {
            // "Shared Album" is first credited to "Daniel Caesar & Other", so its Album.artistId is
            // MediaStore's id for the combined tag, not Other's synthetic id.
            val other = Artist(
                id = otherId,
                name = "Other",
                trackCount = 2,
                albumCount = 2,
                representativeTrackId = 1L,
                representativeTrackUri = mockk<Uri>(),
                durationMs = 0L,
            )
            val albums = listOf(
                fakeAlbum(id = 20, title = "Other Solo", albumArtistId = 3L),
                fakeAlbum(id = 10, title = "Shared Album", albumArtistId = 1L),
                fakeAlbum(id = 30, title = "Daniel Solo", albumArtistId = 2L),
            )
            val otherTracks = listOf(
                fakeTrack(id = 1, artist = "Daniel Caesar & Other", albumId = 10),
                fakeTrack(id = 3, artist = "Other", albumId = 20),
            )
            val viewModel = viewModelFor(other, albums, otherTracks)

            viewModel.uiState.test {
                awaitItem() // Loading
                val loaded = awaitItem() as ArtistDetailUiState.Loaded
                assertThat(loaded.albums.map { it.title }).containsExactly("Other Solo", "Shared Album").inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `album strip excludes an album the artist has no track on`() =
        runTest(mainDispatcherRule.dispatcher) {
            val other = Artist(
                id = otherId,
                name = "Other",
                trackCount = 1,
                albumCount = 1,
                representativeTrackId = 3L,
                representativeTrackUri = mockk<Uri>(),
                durationMs = 0L,
            )
            val albums = listOf(
                fakeAlbum(id = 20, title = "Other Solo", albumArtistId = 3L),
                fakeAlbum(id = 30, title = "Daniel Solo", albumArtistId = 2L),
            )
            val otherTracks = listOf(fakeTrack(id = 3, artist = "Other", albumId = 20))
            val viewModel = viewModelFor(other, albums, otherTracks)

            viewModel.uiState.test {
                awaitItem() // Loading
                val loaded = awaitItem() as ArtistDetailUiState.Loaded
                assertThat(loaded.albums.map { it.title }).containsExactly("Other Solo")
                cancelAndIgnoreRemainingEvents()
            }
        }

    private fun viewModelFor(
        artist: Artist,
        albums: List<Album>,
        artistTracks: List<Track>,
    ): ArtistDetailViewModel {
        val mediaLibraryRepository = mockk<MediaLibraryRepository> {
            every { artists() } returns flowOf(listOf(artist))
            every { albums() } returns flowOf(albums)
            every { tracksForArtist(artist.id) } returns flowOf(artistTracks)
        }
        val favoriteRepository = mockk<FavoriteRepository> {
            every { favoriteTrackIds() } returns flowOf(emptySet())
        }
        return ArtistDetailViewModel(
            artistId = artist.id,
            mediaLibraryRepository = mediaLibraryRepository,
            favoriteRepository = favoriteRepository,
            playbackController = mockk(relaxed = true),
            derivationDispatcher = mainDispatcherRule.dispatcher,
        )
    }

    private fun fakeAlbum(id: Long, title: String, albumArtistId: Long): Album = Album(
        id = id,
        title = title,
        artist = "Album artist",
        artistId = albumArtistId,
        trackCount = 1,
        albumArtUri = mockk<Uri>(),
        representativeTrackId = 100 + id,
        representativeTrackUri = mockk<Uri>(),
        durationMs = 0L,
        year = null,
    )

    private fun fakeTrack(id: Long, artist: String, albumId: Long): Track = Track(
        id = id,
        title = "Track $id",
        artist = artist,
        artistId = 1L,
        album = "Album $albumId",
        albumId = albumId,
        durationMs = 180_000L,
        trackNumber = id.toInt(),
        dateAddedSeconds = 0L,
        contentUri = mockk<Uri>(),
        albumArtUri = mockk<Uri>(),
    )
}
