package com.fadhli.sonata.data.online

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import io.mockk.mockk

/**
 * Recorded MusicBrainz responses for the genre fill (i117-a), in `app/src/test/resources/musicbrainz/`. Recorded on
 * 2026-11-13 from the live web service, one request per second, with a generic User-Agent. Nothing here touches the
 * network.
 *
 * - `search-artist-<artist>.json`: artist search (`/ws/2/artist/?query=artist:"<name>"&fmt=json&limit=5`).
 * - `artist-genres-<artist>.json`: artist lookup with `inc=genres` for the score-100 result of that search.
 * - `release-group-genres-abbey-road.json`: release-group lookup with `inc=genres` (release group 9162580e).
 *
 * Search files that the matcher must reject are kept under the same names (`search-artist-air.json`,
 * `search-artist-mono.json`, `search-artist-eagles.json`), with the reason in the test that uses them.
 *
 * [sampleTracks] is the 40-track sample the family-change count is computed on. Artist and album names are real (they
 * drive the lookups); track titles and two album titles are placeholders.
 */
internal object OnlineGenreFixtures {

    /** One album of the sample: its title and artist (both as the library would hold them), and the recorded files. */
    data class SampleAlbum(
        val title: String,
        val artist: String,
        val searchFile: String,
        val genresFile: String?,
        val expectedGenre: String?,
    )

    /**
     * The sample albums, one per artist, four tracks each. [expectedGenre] is the display name the fill must give
     * (null where the artist match is rejected, so nothing is filled).
     */
    val sampleAlbums: List<SampleAlbum> = listOf(
        SampleAlbum("OK Computer", "Radiohead", "search-artist-radiohead.json", "artist-genres-radiohead.json", "Alternative Rock"),
        SampleAlbum("Kind of Blue", "Miles Davis", "search-artist-miles-davis.json", "artist-genres-miles-davis.json", "Jazz"),
        SampleAlbum("Nevermind", "Nirvana", "search-artist-nirvana.json", "artist-genres-nirvana.json", "Grunge"),
        SampleAlbum("Sample Album A", "Dewa 19", "search-artist-dewa-19.json", "artist-genres-dewa-19.json", "Alternative Rock"),
        SampleAlbum("Sample Album B", "Iwan Fals", "search-artist-iwan-fals.json", "artist-genres-iwan-fals.json", "Contemporary Folk"),
        SampleAlbum("good kid, m.A.A.d city", "Kendrick Lamar", "search-artist-kendrick-lamar.json", "artist-genres-kendrick-lamar.json", "Hip Hop"),
        SampleAlbum("Discovery", "Daft Punk", "search-artist-daft-punk.json", "artist-genres-daft-punk.json", "Electronic"),
        SampleAlbum("Homogenic", "Björk", "search-artist-bjork.json", "artist-genres-bjork.json", "Electronic"),
        // Rejected by the artist rule: a runner-up at 90 or more ("Mono" 90, "Mono Inc." 96). No genre lookup.
        SampleAlbum("Hymn to the Immortal Wind", "MONO", "search-artist-mono.json", null, null),
        // Rejected by the artist rule: "Air Supply" at 97. No genre lookup.
        SampleAlbum("Moon Safari", "Air", "search-artist-air.json", null, null),
    )

    fun read(name: String): String = OnlineFixtures.read(name)

    /** The sample: 40 tracks, four per album in [sampleAlbums], none with a file genre. */
    fun sampleTracks(): List<Track> = sampleAlbums.flatMapIndexed { albumIndex, album ->
        (1..4).map { n ->
            track(
                id = (albumIndex + 1) * 100L + n,
                title = "Track $n",
                album = album.title,
                albumId = albumIndex + 1L,
                artist = album.artist,
                trackNumber = n,
            )
        }
    }

    /**
     * The fill the production flow would store for the sample, built from the recorded responses with the pure rules:
     * the artist match on the search file, then the genre choice on the artist lookup. Keyed by the album key, holding
     * the MusicBrainz name (not yet title-cased). Albums whose match is rejected have no entry.
     */
    fun recordedGenreByAlbumKey(): Map<String, String> = buildMap {
        for (album in sampleAlbums) {
            val artists = parseMusicBrainzArtists(read(album.searchFile))
            if (OnlineArtistMatcher.match(album.artist, artists) == null) continue
            val genres = parseMusicBrainzGenres(read(checkNotNull(album.genresFile) { "${album.artist} matched, so it has a genre lookup" }))
            val chosen = chooseOnlineGenre(genres) ?: continue
            put(checkNotNull(onlineAlbumKey(album.title, album.artist)), chosen)
        }
    }

    /** A track with no file genre unless [genre] is given. Uri is mocked, as in the smart shuffle tests. */
    fun track(
        id: Long,
        title: String,
        album: String,
        albumId: Long,
        artist: String,
        genre: String? = null,
        trackNumber: Int? = null,
    ): Track = Track(
        id = id,
        title = title,
        artist = artist,
        artistId = albumId,
        album = album,
        albumId = albumId,
        durationMs = 180_000L,
        trackNumber = trackNumber,
        dateAddedSeconds = 0L,
        contentUri = mockk<Uri>(relaxed = true),
        albumArtUri = mockk<Uri>(relaxed = true),
        genre = genre,
    )
}
