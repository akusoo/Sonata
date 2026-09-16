package com.fadhli.sonata.data.model

import android.net.Uri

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
 * @property artist artist name, or a placeholder if MediaStore has no tag.
 * @property artistId MediaStore `ARTIST_ID`, used to group into [Artist].
 * @property album album title, or a placeholder if MediaStore has no tag.
 * @property albumId MediaStore `ALBUM_ID`, used to group into [Album].
 * @property durationMs track length in milliseconds.
 * @property trackNumber track number within its album, with any disc-number
 *   prefix MediaStore encodes into the raw `TRACK` column stripped out, or
 *   null if MediaStore has no value for it.
 * @property dateAddedSeconds MediaStore `DATE_ADDED`, epoch seconds — used
 *   for "date added" sort (Phase 2).
 * @property contentUri playable content URI, e.g. for handing to ExoPlayer.
 * @property albumArtUri URI to try loading album art from. Built against the
 *   legacy `content://media/external/audio/albumart` authority, which is
 *   deprecated since API 29 and can fail to resolve on modern MediaProvider
 *   implementations *even when the track has embedded art* — not just when
 *   there's genuinely no art to show. The image loader wired up in Phase 3
 *   needs a `ContentResolver.loadThumbnail()` (API 29+) or
 *   `MediaMetadataRetriever` fallback, not just an empty-state placeholder
 *   for this URI failing to load.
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
)
