package com.fadhli.sonata.data.library

import android.content.ContentResolver
import android.provider.MediaStore
import android.util.Log
import com.fadhli.sonata.data.model.Genre
import com.fadhli.sonata.data.model.NO_GENRE_ID
import com.fadhli.sonata.data.model.Track
import java.util.Locale

/**
 * The one place genre strings are parsed (see `docs/ARCHITECTURE.md`): [normalizeGenre] runs in `toTrack`,
 * everything else reads `Track.genre`. A track has one genre; multi-genre strings ("Rock; Pop") are NOT split.
 */

/** The ID3v1 genre table (0..79) plus the Winamp extension (80..191), indexed by code. */
private val ID3V1_GENRES = arrayOf(
    "Blues", "Classic Rock", "Country", "Dance", "Disco", "Funk",
    "Grunge", "Hip-Hop", "Jazz", "Metal", "New Age", "Oldies",
    "Other", "Pop", "R&B", "Rap", "Reggae", "Rock",
    "Techno", "Industrial", "Alternative", "Ska", "Death Metal", "Pranks",
    "Soundtrack", "Euro-Techno", "Ambient", "Trip-Hop", "Vocal", "Jazz+Funk",
    "Fusion", "Trance", "Classical", "Instrumental", "Acid", "House",
    "Game", "Sound Clip", "Gospel", "Noise", "Alternative Rock", "Bass",
    "Soul", "Punk", "Space", "Meditative", "Instrumental Pop", "Instrumental Rock",
    "Ethnic", "Gothic", "Darkwave", "Techno-Industrial", "Electronic", "Pop-Folk",
    "Eurodance", "Dream", "Southern Rock", "Comedy", "Cult", "Gangsta",
    "Top 40", "Christian Rap", "Pop/Funk", "Jungle", "Native American", "Cabaret",
    "New Wave", "Psychedelic", "Rave", "Showtunes", "Trailer", "Lo-Fi",
    "Tribal", "Acid Punk", "Acid Jazz", "Polka", "Retro", "Musical",
    "Rock & Roll", "Hard Rock", "Folk", "Folk-Rock", "National Folk", "Swing",
    "Fast Fusion", "Bebop", "Latin", "Revival", "Celtic", "Bluegrass",
    "Avantgarde", "Gothic Rock", "Progressive Rock", "Psychedelic Rock", "Symphonic Rock", "Slow Rock",
    "Big Band", "Chorus", "Easy Listening", "Acoustic", "Humour", "Speech",
    "Chanson", "Opera", "Chamber Music", "Sonata", "Symphony", "Booty Bass",
    "Primus", "Porn Groove", "Satire", "Slow Jam", "Club", "Tango",
    "Samba", "Folklore", "Ballad", "Power Ballad", "Rhythmic Soul", "Freestyle",
    "Duet", "Punk Rock", "Drum Solo", "A Cappella", "Euro-House", "Dance Hall",
    "Goa", "Drum & Bass", "Club-House", "Hardcore", "Terror", "Indie",
    "BritPop", "Negerpunk", "Polsk Punk", "Beat", "Christian Gangsta Rap", "Heavy Metal",
    "Black Metal", "Crossover", "Contemporary Christian", "Christian Rock", "Merengue", "Salsa",
    "Thrash Metal", "Anime", "JPop", "Synthpop", "Abstract", "Art Rock",
    "Baroque", "Bhangra", "Big Beat", "Breakbeat", "Chillout", "Downtempo",
    "Dub", "EBM", "Eclectic", "Electro", "Electroclash", "Emo",
    "Experimental", "Garage", "Global", "IDM", "Illbient", "Industro-Goth",
    "Jam Band", "Krautrock", "Leftfield", "Lounge", "Math Rock", "New Romantic",
    "Nu-Breakz", "Post-Punk", "Post-Rock", "Psytrance", "Shoegaze", "Space Rock",
    "Trop Rock", "World Music", "Neoclassical", "Audiobook", "Audio Theatre", "Neue Deutsche Welle",
    "Podcast", "Indie Rock", "G-Funk", "Dubstep", "Garage Rock", "Psybient",
)

private val CODE_WITH_TEXT = Regex("""^\((\d+)\)(.*)$""", RegexOption.DOT_MATCHES_ALL)
private val REFINEMENT_WITH_TEXT = Regex("""^\((RX|CR)\)(.*)$""", RegexOption.DOT_MATCHES_ALL)
private val BARE_NUMBER = Regex("""^\d+$""")

/**
 * Display name of a raw genre tag, or null for "no genre". Trims; null, blank, "Unknown" and "<unknown>"
 * (any case) are no genre. ID3v1 codes ("(17)", "17", "(17)Rock") become the table name, but text after a code
 * wins ("(4)Eurodance" is "Eurodance"). Out-of-range codes keep the trimmed raw text; "(RX)" is "Remix" and
 * "(CR)" is "Cover". Letter case is never changed here; [deriveGenres] groups case-insensitively.
 */
internal fun normalizeGenre(raw: String?): String? {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty() || text.equals("unknown", ignoreCase = true) || text.equals("<unknown>", ignoreCase = true)) {
        return null
    }
    REFINEMENT_WITH_TEXT.matchEntire(text)?.let { match ->
        val rest = match.groupValues[2].trim()
        return rest.ifEmpty { if (match.groupValues[1] == "RX") "Remix" else "Cover" }
    }
    CODE_WITH_TEXT.matchEntire(text)?.let { match ->
        val rest = match.groupValues[2].trim()
        if (rest.isNotEmpty()) return rest
        return ID3V1_GENRES.getOrNull(match.groupValues[1].toIntOrNull() ?: -1) ?: text
    }
    if (BARE_NUMBER.matches(text)) {
        return ID3V1_GENRES.getOrNull(text.toIntOrNull() ?: -1) ?: text
    }
    return text
}

/**
 * API 26-29 only: audio id -> raw genre name, from the MediaStore Genres table (one genre query, then one
 * members query per genre). A track in several genres gets the one with the lowest genre `_ID`. Never throws:
 * any failure is logged and gives an empty map, so the track list is never lost (every track is "no genre").
 */
internal fun legacyGenreMap(resolver: ContentResolver): Map<Long, String> = try {
    val genres = mutableListOf<Pair<Long, String>>()
    resolver.query(
        MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI,
        arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME),
        null,
        null,
        null,
    )?.use { cursor ->
        val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Genres._ID)
        val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Genres.NAME)
        while (cursor.moveToNext()) {
            val name = cursor.getString(nameColumn) ?: continue
            genres += cursor.getLong(idColumn) to name
        }
    }
    val result = HashMap<Long, String>()
    // Ascending genre id, first writer wins: the lowest id is the deterministic pick.
    for ((genreId, name) in genres.sortedBy { it.first }) {
        resolver.query(
            MediaStore.Audio.Genres.Members.getContentUri("external", genreId),
            arrayOf(MediaStore.Audio.Genres.Members.AUDIO_ID),
            null,
            null,
            null,
        )?.use { cursor ->
            val audioColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Genres.Members.AUDIO_ID)
            while (cursor.moveToNext()) result.putIfAbsent(cursor.getLong(audioColumn), name)
        }
    }
    result
} catch (e: Exception) {
    logGenreFailure(e)
    emptyMap()
}

private fun logGenreFailure(error: Exception) {
    try {
        Log.w("MediaLibraryRepository", "Genre query failed, tracks have no genre", error)
    } catch (_: RuntimeException) {
        // android.util.Log is unavailable off-device in plain JVM tests; losing the log line is fine.
    }
}

/** Stable id of a genre name: the artist FNV hash of the lowercased name, never [NO_GENRE_ID]. */
internal fun syntheticGenreId(name: String): Long =
    syntheticArtistId(name).let { if (it == NO_GENRE_ID) 1L else it }

private fun genreIdOf(track: Track): Long = track.genre?.let(::syntheticGenreId) ?: NO_GENRE_ID

/**
 * One [Genre] per normalized genre (case-insensitive, first spelling met wins), sorted by name
 * case-insensitively, with the "No genre" entry ([NO_GENRE_ID], null name) last. The representative track is
 * that of the genre's first album by title (ties by album id), like artists.
 */
internal fun deriveGenres(tracks: List<Track>): List<Genre> {
    val groups = LinkedHashMap<Long, MutableList<Track>>()
    for (track in tracks) groups.getOrPut(genreIdOf(track)) { ArrayList() }.add(track)
    val genres = groups.map { (id, members) ->
        val firstAlbum = members.groupBy { it.albumId }.values.minWith(
            compareBy<List<Track>> { it.first().album.lowercase(Locale.ROOT) }.thenBy { it.first().albumId },
        )
        val representative = firstAlbum.minWith(REPRESENTATIVE_TRACK_ORDER)
        Genre(
            id = id,
            name = if (id == NO_GENRE_ID) null else members.first().genre,
            trackCount = members.size,
            representativeTrackId = representative.id,
            representativeTrackUri = representative.contentUri,
            durationMs = members.sumOf { it.durationMs },
        )
    }
    return genres.sortedWith(
        compareBy<Genre> { it.id == NO_GENRE_ID }.thenBy { it.name?.lowercase(Locale.ROOT).orEmpty() },
    )
}

/** Tracks of the genre [genreId] (a [deriveGenres] id), sorted like an artist's tracks. */
internal fun tracksOfGenre(tracks: List<Track>, genreId: Long): List<Track> =
    tracks.filter { genreIdOf(it) == genreId }.sortedWith(ARTIST_TRACK_ORDER)
