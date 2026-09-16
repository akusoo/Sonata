package com.fadhli.sonata.data.model

/**
 * An artist, derived by grouping [Track]s by MediaStore `ARTIST_ID`.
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
)
