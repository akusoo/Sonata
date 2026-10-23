package com.fadhli.sonata.data.model

import android.net.Uri

/**
 * An album, derived by grouping [Track]s by MediaStore `ALBUM_ID`.
 *
 * Deliberately *not* queried independently from `MediaStore.Audio.Albums` —
 * it's derived from the track list so it can never disagree with what
 * [Track]s actually exist on the device (see `docs/ARCHITECTURE.md`:
 * MediaStore is the single source of truth for the library).
 */
data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    /** MediaStore `ARTIST_ID` of the first track's raw artist tag; not artist identity (3c-14). */
    val artistId: Long,
    val trackCount: Int,
    val albumArtUri: Uri,
    val representativeTrackId: Long = 0L,
    val representativeTrackUri: Uri = Uri.EMPTY,
    val durationMs: Long = 0L,
    val year: Int? = null,
)
