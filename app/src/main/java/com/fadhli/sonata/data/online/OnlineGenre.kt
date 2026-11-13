package com.fadhli.sonata.data.online

import com.fadhli.sonata.data.model.GenreSource
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.playback.SmartShuffleFamily
import com.fadhli.sonata.playback.familyOf
import java.net.URLEncoder
import java.util.Locale
import org.json.JSONObject

// Online genre fill (i117-a). Pure rules live here; the lookups are in OnlineArtRepository, the Room cache in
// data/db/OnlineGenre*, and the overlay is applied by MediaLibraryRepository. See docs/ARCHITECTURE.md, "Online sources".

/** Which MusicBrainz entity an album's online genre was read from (the `online_genre.source` column). */
enum class OnlineGenreSource { RELEASE_GROUP, ARTIST }

/** One genre name from a MusicBrainz `inc=genres` lookup, with its vote count. */
data class MusicBrainzGenre(val name: String, val count: Int)

/** Genres of an artist or release-group lookup (`inc=genres`). A response without a `genres` block gives an empty list. */
fun parseMusicBrainzGenres(json: String): List<MusicBrainzGenre> {
    val array = JSONObject(json).optJSONArray("genres") ?: return emptyList()
    val out = ArrayList<MusicBrainzGenre>(array.length())
    for (i in 0 until array.length()) {
        val g = array.optJSONObject(i) ?: continue
        val name = g.optString("name")
        if (name.isEmpty()) continue
        out += MusicBrainzGenre(name, g.optInt("count", 0))
    }
    return out
}

/**
 * The one genre stored for an album: drop names whose `familyOf` is null or OTHER, take the highest count, ties by
 * name (alphabetical, case-insensitive). Null when nothing usable is left. Returns the MusicBrainz name, not title-cased.
 */
fun chooseOnlineGenre(genres: List<MusicBrainzGenre>): String? =
    genres
        .filter { it.name.isNotBlank() }
        .filter { val family = familyOf(it.name); family != null && family != SmartShuffleFamily.OTHER }
        .sortedWith(compareByDescending<MusicBrainzGenre> { it.count }.thenBy { it.name.lowercase(Locale.ROOT) })
        .firstOrNull()
        ?.name

/** The name shown in the Genres tab: each word (split on spaces and hyphens) starts with a capital, the rest unchanged. */
fun onlineGenreDisplayName(raw: String): String {
    val out = StringBuilder(raw.length)
    var atStart = true
    for (ch in raw) {
        out.append(if (atStart) ch.titlecaseChar() else ch)
        atStart = ch == ' ' || ch == '-'
    }
    return out.toString()
}

/** Which lookup an album gets: its release group when i116-a stored one (any status), otherwise its primary artist. */
sealed interface GenreLookup {
    data class ReleaseGroup(val releaseGroupId: String) : GenreLookup
    data object Artist : GenreLookup
}

fun genreLookupFor(releaseGroupId: String?): GenreLookup =
    if (releaseGroupId.isNullOrBlank()) GenreLookup.Artist else GenreLookup.ReleaseGroup(releaseGroupId)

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
fun applyOnlineGenres(tracks: List<Track>, overlay: OnlineGenreOverlay): List<Track> {
    if (!overlay.enabled || overlay.genreByAlbumKey.isEmpty() || tracks.isEmpty()) return tracks
    // The album key is the one deriveAlbums / buildOnlineTrackIndex use: the album's title and its first track's artist.
    val firstOfAlbum = HashMap<Long, Track>()
    for (track in tracks) firstOfAlbum.putIfAbsent(track.albumId, track)
    val filledByAlbumId = HashMap<Long, String?>()
    return tracks.map { track ->
        if (track.genre != null) return@map track
        val genre = filledByAlbumId.getOrPut(track.albumId) {
            val first = firstOfAlbum.getValue(track.albumId)
            onlineAlbumKey(first.album, first.artist)
                ?.let { overlay.genreByAlbumKey[it] }
                ?.takeIf { it.isNotBlank() }
                ?.let(::onlineGenreDisplayName)
        } ?: return@map track
        track.copy(genre = genre, genreSource = GenreSource.ONLINE)
    }
}

/** `https://musicbrainz.org/ws/2/artist/?query=artist:"<name>"&fmt=json&limit=5`, the name Lucene-escaped and URL-encoded. */
fun musicBrainzArtistSearchUrl(artistName: String): String {
    val query = URLEncoder.encode("artist:\"${escapeLucene(artistName)}\"", "UTF-8")
    return "https://musicbrainz.org/ws/2/artist/?query=$query&fmt=json&limit=5"
}

/** `https://musicbrainz.org/ws/2/artist/<id>?inc=genres&fmt=json`. */
fun musicBrainzArtistGenresUrl(artistId: String): String =
    "https://musicbrainz.org/ws/2/artist/${URLEncoder.encode(artistId, "UTF-8")}?inc=genres&fmt=json"

/** `https://musicbrainz.org/ws/2/release-group/<id>?inc=genres&fmt=json`. */
fun musicBrainzReleaseGroupGenresUrl(releaseGroupId: String): String =
    "https://musicbrainz.org/ws/2/release-group/${URLEncoder.encode(releaseGroupId, "UTF-8")}?inc=genres&fmt=json"
