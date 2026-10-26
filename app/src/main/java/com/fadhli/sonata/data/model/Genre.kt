package com.fadhli.sonata.data.model

import android.net.Uri

/**
 * Id of the "No genre" entry: the library's tracks with no usable genre (see `normalizeGenre`). A fixed
 * constant, not a hash, so the UI can recognise the entry without a name.
 */
const val NO_GENRE_ID: Long = 0L

/**
 * A genre, derived by grouping [Track]s by their normalized [Track.genre] (case-insensitively).
 * Same shape as [Artist]: derived from the track list, never queried from MediaStore's genre table on API 30+.
 *
 * [id] is a stable synthetic id of the lowercased name, or [NO_GENRE_ID] for the untagged entry. [name] is the
 * first spelling met in the library, or null for the "No genre" entry (the UI supplies the localized label).
 */
data class Genre(
    val id: Long,
    val name: String?,
    val trackCount: Int,
    val representativeTrackId: Long = 0L,
    val representativeTrackUri: Uri = Uri.EMPTY,
    val durationMs: Long = 0L,
)
