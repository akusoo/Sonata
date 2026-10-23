package com.fadhli.sonata.data.model

import android.net.Uri

/**
 * An artist, derived by grouping [Track]s by each name in `Track.artists` (an "A & B" tag counts
 * for both). [id] is the synthetic id of the normalized name, not MediaStore's `ARTIST_ID`.
 *
 * Deliberately *not* queried independently from `MediaStore.Audio.Artists` —
 * same reasoning as [Album]: derived from the track list so it can never
 * drift from what actually exists.
 */
data class Artist(
    val id: Long,
    val name: String,
    val trackCount: Int,
    val albumCount: Int,
    val representativeTrackId: Long = 0L,
    val representativeTrackUri: Uri = Uri.EMPTY,
    val durationMs: Long = 0L,
)
