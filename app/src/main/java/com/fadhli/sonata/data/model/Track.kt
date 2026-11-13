package com.fadhli.sonata.data.model

import android.net.Uri
import com.fadhli.sonata.data.library.splitArtists

/**
 * A single playable audio track, as read from [android.provider.MediaStore].
 *
 * Immutable so Compose can skip recomposition safely (see the performance
 * rules in `docs/ARCHITECTURE.md`) and so instances are safe to pass across
 * coroutines/threads.
 *
 * @property id MediaStore `_ID` for this track. Stable identity — this is
 *   the value Room will use as a foreign key for playlists/favorites/play
 *   history once `data/db` lands (a separate roadmap item).
 * @property title track title, or a placeholder if MediaStore has no tag.
 * @property artist artist tag as tagged (display string for rows, e.g. "A & B"), or a placeholder.
 * @property artistId MediaStore `ARTIST_ID` for the raw [artist] string. No longer artist identity
 *   (3c-14): artists are the names in [artists], identified by `syntheticArtistId`.
 * @property artists the individual artists [artist] credits, in tag order (first = primary);
 *   defaults to `splitArtists(artist)`.
 * @property album album title, or a placeholder if MediaStore has no tag.
 * @property albumId MediaStore `ALBUM_ID`, used to group into [Album].
 * @property durationMs track length in milliseconds.
 * @property trackNumber track number within its album, with any disc-number
 *   prefix MediaStore encodes into the raw `TRACK` column stripped out, or
 *   null if MediaStore has no value for it.
 * @property dateAddedSeconds MediaStore `DATE_ADDED`, epoch seconds — used
 *   for "date added" sort (Phase 2).
 * @property contentUri playable content URI, e.g. for handing to ExoPlayer.
 * @property albumArtUri Legacy `content://media/external/audio/albumart` URI,
 *   deprecated since API 29 and unreliable even earlier — it can fail to
 *   resolve *even when the track has embedded art*, not just when there's
 *   genuinely none. Not used for image loading; see
 *   `ui/common/AlbumArtFetcher.kt`, which loads art from [contentUri]
 *   instead (`ContentResolver.loadThumbnail()`/`MediaMetadataRetriever`).
 *   Kept only because [MediaItemFactory][com.fadhli.sonata.playback.toMediaItem]
 *   still puts it in [androidx.media3.common.MediaMetadata] for Media3/system
 *   UI consumers (notification, lock screen) that read artwork by URI.
 * @property folder relative folder key, forward slashes with a trailing slash (e.g. `Music/Recordings/`),
 *   "" for the storage root. Same key on every API level and volume (see `folderFromRelativePath` /
 *   `folderFromDataPath`); the library filter and folder browsing key.
 * @property fileName MediaStore `DISPLAY_NAME`, the file name with its extension (e.g. `Sunspot.mp3`), "" when
 *   unknown. Together with [folder] it is the file identity the M3U matcher uses (`data/m3u/`).
 * @property dataPath MediaStore `DATA`, the absolute path on disk (e.g. `/storage/emulated/0/Music/a.mp3`), ""
 *   when MediaStore has none. Read on every API level (deprecated but readable for audio); used for M3U export.
 */
data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val artistId: Long,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val trackNumber: Int?,
    val dateAddedSeconds: Long,
    val contentUri: Uri,
    val albumArtUri: Uri,
    val year: Int? = null,
    val artists: List<String> = splitArtists(artist),
    val folder: String = "",
    val genre: String? = null,
    val fileName: String = "",
    val dataPath: String = "",
    // CONTRACT STUB (i117-a): where [genre] came from when it was filled online; null for a file tag or no genre.
    val genreSource: GenreSource? = null,
)

/** Where a track's genre came from (i117-a). [FILE] is the file's own tag; [ONLINE] is filled from MusicBrainz. */
enum class GenreSource { FILE, ONLINE }
