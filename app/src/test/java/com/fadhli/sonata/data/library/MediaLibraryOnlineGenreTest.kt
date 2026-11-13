package com.fadhli.sonata.data.library

import android.content.ContentResolver
import android.content.Context
import android.os.Handler
import app.cash.turbine.test
import com.fadhli.sonata.data.model.Genre
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.online.OnlineGenreOverlay
import com.fadhli.sonata.data.online.onlineAlbumKey
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The online genre overlay as it reaches the repository (i117-a, PM decision 4): one overlay on the shared track flow,
 * so `tracks()`, `allTracks()` and `genres()` all see it, with the switch OFF identical to today.
 *
 * Robolectric (SDK 34), not the plain JVM: a file genre is read from the GENRE column only from API 30, and the plain
 * JVM reports SDK 0, so a file-tagged track could not be built there. The rows are [FakeMediaStore] rows, whose artist
 * is always "Artist", so the album key is `onlineAlbumKey(<album>, "Artist")`.
 *
 * Rows and what the overlay must do to them (the cache holds "indie rock" for "Blue Album" only):
 *  - 1, 2: untagged, "Blue Album"              -> "Indie Rock" with the switch on, null with it off.
 *  - 3:    "Blue Album", file genre "Jazz"      -> "Jazz" either way (a file tag is never replaced).
 *  - 4:    "Other Album", untagged, no row      -> null either way.
 *  - 5:    "Third Album", file genre "Indie Rock" -> "Indie Rock" either way; it groups with 1 and 2 when the switch is on.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MediaLibraryOnlineGenreTest {

    private val blueAlbum = onlineAlbumKey("Blue Album", "Artist")!!

    private val rows = listOf(
        FakeMediaStore.row(id = 1L, title = "Track 1", album = "Blue Album", albumId = 1L),
        FakeMediaStore.row(id = 2L, title = "Track 2", album = "Blue Album", albumId = 1L),
        FakeMediaStore.row(id = 3L, title = "Tagged", album = "Blue Album", albumId = 1L, genre = "Jazz"),
        FakeMediaStore.row(id = 4L, title = "Other", album = "Other Album", albumId = 2L),
        FakeMediaStore.row(id = 5L, title = "Indie file tag", album = "Third Album", albumId = 3L, genre = "Indie Rock"),
    )

    private val filled = OnlineGenreOverlay(enabled = true, genreByAlbumKey = mapOf(blueAlbum to "indie rock"))
    private val off = OnlineGenreOverlay(enabled = false, genreByAlbumKey = mapOf(blueAlbum to "indie rock"))

    private val genresOn = listOf("Indie Rock", "Indie Rock", "Jazz", null, "Indie Rock")
    private val genresOff = listOf(null, null, "Jazz", null, "Indie Rock")

    private fun TestScope.repository(
        overlay: Flow<OnlineGenreOverlay>,
        resolver: ContentResolver = FakeMediaStore.resolver(rows),
    ) = MediaLibraryRepository(
        context = mockk<Context> { every { contentResolver } returns resolver },
        ioDispatcher = UnconfinedTestDispatcher(testScheduler),
        observerHandler = mockk<Handler>(relaxed = true),
        sharingScope = backgroundScope,
        onlineGenres = overlay,
    )

    @Test
    fun `with the switch on, untagged tracks of a cached album get the online genre and file tags stay`() = runTest {
        val repository = repository(MutableStateFlow(filled))

        repository.tracks().test {
            assertThat(awaitItem().map { it.genre }).containsExactlyElementsIn(genresOn).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `allTracks carries the same overlay as tracks`() = runTest {
        val repository = repository(MutableStateFlow(filled))

        repository.allTracks().test {
            assertThat(awaitItem().map { it.genre }).containsExactlyElementsIn(genresOn).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `with the switch off the tracks are the same as with no online data at all`() = runTest {
        val withCacheOff = repository(MutableStateFlow(off))
        val withoutOnline = repository(MutableStateFlow(OnlineGenreOverlay.OFF))

        var offTracks: List<Track> = emptyList()
        withCacheOff.tracks().test {
            offTracks = awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
        var plainTracks: List<Track> = emptyList()
        withoutOnline.tracks().test {
            plainTracks = awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        assertThat(offTracks.map { it.genre }).containsExactlyElementsIn(genresOff).inOrder()
        assertThat(offTracks).isEqualTo(plainTracks)
    }

    @Test
    fun `with the switch off the Genres list is the one with no online data at all`() = runTest {
        val withCacheOff = repository(MutableStateFlow(off))
        val withoutOnline = repository(MutableStateFlow(OnlineGenreOverlay.OFF))

        var offGenres: List<Genre> = emptyList()
        withCacheOff.genres().test {
            offGenres = awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
        var plainGenres: List<Genre> = emptyList()
        withoutOnline.genres().test {
            plainGenres = awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        assertThat(offGenres.map { it.name to it.trackCount })
            .containsExactly("Indie Rock" to 1, "Jazz" to 1, null to 3).inOrder()
        assertThat(offGenres).isEqualTo(plainGenres)
    }

    @Test
    fun `with the switch on the online genre joins the file tag of the same name in one Genres group`() = runTest {
        val repository = repository(MutableStateFlow(filled))

        repository.genres().test {
            val genres = awaitItem()
            // Tracks 1 and 2 (online "Indie Rock") and track 5 (file "Indie Rock") share one group; No genre keeps track 4.
            assertThat(genres.map { it.name to it.trackCount })
                .containsExactly("Indie Rock" to 3, "Jazz" to 1, null to 1).inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `turning the switch on re-emits the library with the fill, without a second query`() = runTest {
        val overlay = MutableStateFlow(off)
        val resolver = FakeMediaStore.resolver(rows)
        val repository = repository(overlay, resolver)

        repository.tracks().test {
            assertThat(awaitItem().map { it.genre }).containsExactlyElementsIn(genresOff).inOrder()

            overlay.value = filled
            assertThat(awaitItem().map { it.genre }).containsExactlyElementsIn(genresOn).inOrder()

            cancelAndIgnoreRemainingEvents()
        }

        // The overlay is applied to the list already read: the switch never triggers a MediaStore query.
        verify(exactly = 1) { resolver.query(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `a cache that has not loaded yet does not hold back the first library emission, and the fill follows when it loads`() = runTest {
        // The overlay has not emitted yet (the cache is still being read). The plain library must come out anyway, and
        // the fill must arrive as a later emission once the cache loads: a stub that ignores the overlay fails here.
        val cache = Channel<OnlineGenreOverlay>(Channel.UNLIMITED)
        val repository = repository(cache.receiveAsFlow())

        repository.tracks().test {
            assertThat(awaitItem().map { it.genre }).containsExactlyElementsIn(genresOff).inOrder()

            cache.send(filled)
            assertThat(awaitItem().map { it.genre }).containsExactlyElementsIn(genresOn).inOrder()

            cancelAndIgnoreRemainingEvents()
        }
    }
}
