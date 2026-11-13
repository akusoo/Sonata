package com.fadhli.sonata.data.online

import com.fadhli.sonata.data.model.Track

// CONTRACT STUB (i117-a, written by the test-writer): the signatures the tests in app/src/test compile against.
// Every behaviour is TODO() on purpose, so a test that calls it fails with NotImplementedError and never passes against
// a no-op. The playback-engineer replaces the bodies (and may adjust signatures) while keeping the tests green.

/** Which MusicBrainz entity an album's online genre was read from (the `online_genre.source` column). */
enum class OnlineGenreSource { RELEASE_GROUP, ARTIST }

/** One genre name from a MusicBrainz `inc=genres` lookup, with its vote count. */
data class MusicBrainzGenre(val name: String, val count: Int)

/** Genres of an artist or release-group lookup (`inc=genres`). A response without a `genres` block gives an empty list. */
fun parseMusicBrainzGenres(json: String): List<MusicBrainzGenre> = TODO("i117-a contract stub: parseMusicBrainzGenres")

/**
 * The one genre stored for an album: drop names whose `familyOf` is null or OTHER, take the highest count, ties by
 * name (alphabetical, case-insensitive). Null when nothing usable is left. Returns the MusicBrainz name, not title-cased.
 */
fun chooseOnlineGenre(genres: List<MusicBrainzGenre>): String? = TODO("i117-a contract stub: chooseOnlineGenre")

/** The name shown in the Genres tab: each word (split on spaces and hyphens) starts with a capital, the rest unchanged. */
fun onlineGenreDisplayName(raw: String): String = TODO("i117-a contract stub: onlineGenreDisplayName")

/** Which lookup an album gets: its release group when i116-a stored one (any status), otherwise its primary artist. */
sealed interface GenreLookup {
    data class ReleaseGroup(val releaseGroupId: String) : GenreLookup
    data object Artist : GenreLookup
}

fun genreLookupFor(releaseGroupId: String?): GenreLookup = TODO("i117-a contract stub: genreLookupFor")

/**
 * What the repository overlays on the shared track list. [genreByAlbumKey] holds the stored MusicBrainz name per album
 * key (only rows with a non-null genre). [enabled] is the "Online sources" switch.
 */
data class OnlineGenreOverlay(val enabled: Boolean, val genreByAlbumKey: Map<String, String>) {
    companion object {
        val OFF = OnlineGenreOverlay(enabled = false, genreByAlbumKey = emptyMap())
    }
}

/**
 * The overlay: with [OnlineGenreOverlay.enabled] false the list is returned as it is (same instance). With it on, a track
 * whose own genre is null gets the title-cased genre of its album (keyed by `onlineAlbumKey` of the album's title and its
 * first track's artist, as `deriveAlbums` does), with `genreSource` ONLINE. A track with a file genre is never changed.
 */
fun applyOnlineGenres(tracks: List<Track>, overlay: OnlineGenreOverlay): List<Track> =
    TODO("i117-a contract stub: applyOnlineGenres")

/** `https://musicbrainz.org/ws/2/artist/?query=artist:"<name>"&fmt=json&limit=5`, the name Lucene-escaped and URL-encoded. */
fun musicBrainzArtistSearchUrl(artistName: String): String = TODO("i117-a contract stub: musicBrainzArtistSearchUrl")

/** `https://musicbrainz.org/ws/2/artist/<id>?inc=genres&fmt=json`. */
fun musicBrainzArtistGenresUrl(artistId: String): String = TODO("i117-a contract stub: musicBrainzArtistGenresUrl")

/** `https://musicbrainz.org/ws/2/release-group/<id>?inc=genres&fmt=json`. */
fun musicBrainzReleaseGroupGenresUrl(releaseGroupId: String): String =
    TODO("i117-a contract stub: musicBrainzReleaseGroupGenresUrl")
