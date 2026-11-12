package com.fadhli.sonata.data.online

/** The per-album cache state (`online_album_art.status`). */
enum class OnlineArtStatus { FOUND, NOT_FOUND, REMOVED }

/** How long a NOT_FOUND album waits before it is queried again: 90 days. */
const val ONLINE_NOT_FOUND_RETRY_AGE_MS: Long = 90L * 24 * 60 * 60 * 1000

/**
 * True when an album should be queried now: no row yet ([status] null), or NOT_FOUND and [fetchedAt] is at least
 * [ONLINE_NOT_FOUND_RETRY_AGE_MS] before [now]. FOUND and REMOVED are never queried again automatically.
 */
fun shouldQueryOnlineAlbum(status: OnlineArtStatus?, fetchedAt: Long?, now: Long): Boolean = when (status) {
    null -> true
    OnlineArtStatus.NOT_FOUND -> fetchedAt == null || now - fetchedAt >= ONLINE_NOT_FOUND_RETRY_AGE_MS
    OnlineArtStatus.FOUND, OnlineArtStatus.REMOVED -> false
}
