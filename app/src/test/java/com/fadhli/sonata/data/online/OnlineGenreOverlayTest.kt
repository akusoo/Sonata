package com.fadhli.sonata.data.online

import com.fadhli.sonata.data.library.deriveGenres
import com.fadhli.sonata.data.model.GenreSource
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.smartshuffle.SmartShuffleSignals
import com.fadhli.sonata.playback.SmartShuffleFamily
import com.fadhli.sonata.playback.familyOf
import com.fadhli.sonata.playback.pickSmartShuffleTracks
import com.google.common.truth.Truth.assertThat
import kotlin.random.Random
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [applyOnlineGenres] (i117-a, PM decision 4): the one overlay on the shared track list. It fills ONLY tracks whose
 * own genre is null, from the album's cache row, and only while the switch is on. Plus the switch-off identity the
 * handoff requires (Genres and a smart shuffle pick unchanged), and the family-change count on the recorded sample.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnlineGenreOverlayTest {

    private val blueAlbumKey = onlineAlbumKey("Blue Album", "Artist")!!

    private fun track(id: Long, album: String = "Blue Album", albumId: Long = 1L, artist: String = "Artist", genre: String? = null) =
        OnlineGenreFixtures.track(id = id, title = "Track $id", album = album, albumId = albumId, artist = artist, genre = genre)

    private fun on(map: Map<String, String>) = OnlineGenreOverlay(enabled = true, genreByAlbumKey = map)

    // ---- never override a file tag, fill only the empty ones

    @Test
    fun `a file genre is never replaced by the online genre`() {
        val tagged = track(1L, genre = "Jazz")

        val result = applyOnlineGenres(listOf(tagged), on(mapOf(blueAlbumKey to "indie rock")))

        assertThat(result).containsExactly(tagged)
        assertThat(result.single().genre).isEqualTo("Jazz")
    }

    @Test
    fun `an untagged track of the same album is filled while the tagged one keeps its own genre`() {
        val tagged = track(1L, genre = "Jazz")
        val untagged = track(2L)

        val result = applyOnlineGenres(listOf(tagged, untagged), on(mapOf(blueAlbumKey to "indie rock")))

        assertThat(result.map { it.genre }).containsExactly("Jazz", "Indie Rock").inOrder()
    }

    @Test
    fun `a filled track is marked as online, the file-tagged one is left as it was`() {
        val tagged = track(1L, genre = "Jazz")
        val untagged = track(2L)

        val result = applyOnlineGenres(listOf(tagged, untagged), on(mapOf(blueAlbumKey to "indie rock")))

        assertThat(result[1].genreSource).isEqualTo(GenreSource.ONLINE)
        assertThat(result[0]).isEqualTo(tagged)
    }

    @Test
    fun `the stored name is shown in title case`() {
        val result = applyOnlineGenres(listOf(track(1L)), on(mapOf(blueAlbumKey to "indie rock")))

        assertThat(result.single().genre).isEqualTo("Indie Rock")
    }

    @Test
    fun `an album without a cache row is left untouched`() {
        val other = track(1L, album = "Other Album", albumId = 2L)

        val result = applyOnlineGenres(listOf(other), on(mapOf(blueAlbumKey to "indie rock")))

        assertThat(result.single()).isEqualTo(other)
    }

    @Test
    fun `every track of an album gets the same fill, keyed by the album's first artist`() {
        // A compilation: the album key comes from the album and its first track's artist, as the online index does.
        val first = track(1L, album = "Compilation", albumId = 7L, artist = "Artist A")
        val guest = track(2L, album = "Compilation", albumId = 7L, artist = "Guest")
        val key = onlineAlbumKey("Compilation", "Artist A")!!

        val result = applyOnlineGenres(listOf(first, guest), on(mapOf(key to "jazz")))

        assertThat(result.map { it.genre }).containsExactly("Jazz", "Jazz").inOrder()
    }

    // ---- switch off: nothing changes, whatever the cache holds

    @Test
    fun `with the switch off the list is returned as it is, even with a full cache`() {
        val tracks = listOf(track(1L), track(2L, genre = "Rock"))
        val fullCache = mapOf(blueAlbumKey to "indie rock")

        val result = applyOnlineGenres(tracks, OnlineGenreOverlay(enabled = false, genreByAlbumKey = fullCache))

        assertThat(result).isSameInstanceAs(tracks)
    }

    @Test
    fun `with the switch off the Genres list is identical to the list without any online data`() {
        val library = OnlineGenreFixtures.sampleTracks() + listOf(track(900L, album = "Tagged", albumId = 9L, genre = "Rock"))
        val fullCache = OnlineGenreFixtures.recordedGenreByAlbumKey()

        val off = applyOnlineGenres(library, OnlineGenreOverlay(enabled = false, genreByAlbumKey = fullCache))

        assertThat(deriveGenres(off)).isEqualTo(deriveGenres(library))
    }

    @Test
    fun `with the switch off a smart shuffle pick is identical to the pick without any online data`() {
        val library = OnlineGenreFixtures.sampleTracks() + listOf(
            track(900L, album = "Tagged", albumId = 9L, genre = "Rock"),
            track(901L, album = "Tagged", albumId = 9L, genre = "Jazz"),
        )
        val fullCache = OnlineGenreFixtures.recordedGenreByAlbumKey()
        val off = applyOnlineGenres(library, OnlineGenreOverlay(enabled = false, genreByAlbumKey = fullCache))

        for (seed in 1..5) {
            val plain = pick(library, seed)
            val withCache = pick(off, seed)
            assertThat(withCache).isEqualTo(plain)
        }
    }

    @Test
    fun `the identity test is meaningful, because with the switch on the same cache does change the library`() {
        val library = OnlineGenreFixtures.sampleTracks()

        val on = applyOnlineGenres(library, on(OnlineGenreFixtures.recordedGenreByAlbumKey()))

        assertThat(deriveGenres(on)).isNotEqualTo(deriveGenres(library))
    }

    private fun pick(library: List<Track>, seed: Int): List<Long> =
        pickSmartShuffleTracks(
            library = library,
            signals = SmartShuffleSignals(),
            alreadyQueued = emptySet(),
            playing = library.first(),
            lastQueued = null,
            count = 20,
            now = 0L,
            random = Random(seed),
        ).map { it.id }

    // ---- the recorded sample: how many untagged tracks change family

    @Test
    fun `each sample album gets the genre its recorded lookup gives, or none when the match is rejected`() {
        val result = applyOnlineGenres(OnlineGenreFixtures.sampleTracks(), on(OnlineGenreFixtures.recordedGenreByAlbumKey()))

        for ((index, album) in OnlineGenreFixtures.sampleAlbums.withIndex()) {
            val tracks = result.filter { it.albumId == index + 1L }
            assertThat(tracks).hasSize(4)
            assertThat(tracks.map { it.genre }.distinct()).containsExactly(album.expectedGenre)
        }
    }

    @Test
    fun `on the 40-track recorded sample, 32 tracks change family and 8 stay No genre`() {
        // Family change = null (No genre) before the fill, a family after it. Before the fill every sample track is null.
        val before = OnlineGenreFixtures.sampleTracks()
        val after = applyOnlineGenres(before, on(OnlineGenreFixtures.recordedGenreByAlbumKey()))

        assertThat(before).hasSize(40)
        val changed = before.indices.count { familyOf(before[it].genre) != familyOf(after[it].genre) }
        assertThat(changed).isEqualTo(32)

        val stillNoGenre = after.filter { it.genre == null }
        assertThat(stillNoGenre.map { it.artist }.distinct()).containsExactly("MONO", "Air")
        assertThat(stillNoGenre).hasSize(8)
    }

    @Test
    fun `the 32 filled sample tracks spread over the families the recorded genres map to`() {
        val after = applyOnlineGenres(OnlineGenreFixtures.sampleTracks(), on(OnlineGenreFixtures.recordedGenreByAlbumKey()))

        val byFamily = after.mapNotNull { familyOf(it.genre) }.groupingBy { it }.eachCount()

        assertThat(byFamily).containsExactlyEntriesIn(
            mapOf(
                // Radiohead (alternative rock), Nirvana (grunge), Dewa 19 (alternative rock)
                SmartShuffleFamily.ROCK to 12,
                SmartShuffleFamily.JAZZ_BLUES to 4, // Miles Davis (jazz)
                SmartShuffleFamily.FOLK_ACOUSTIC to 4, // Iwan Fals (contemporary folk)
                SmartShuffleFamily.HIPHOP_RNB to 4, // Kendrick Lamar (hip hop)
                // Daft Punk (electronic), Björk (electronic; "experimental" is OTHER and is dropped)
                SmartShuffleFamily.ELECTRONIC to 8,
            ),
        )
    }
}
