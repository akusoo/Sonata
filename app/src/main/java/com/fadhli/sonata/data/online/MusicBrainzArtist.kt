package com.fadhli.sonata.data.online

// CONTRACT STUB (i117-a, written by the test-writer): see OnlineGenre.kt. Behaviour is TODO() on purpose.

/** One result of a MusicBrainz artist search: id, name and the search score (0..100). */
data class MusicBrainzArtist(val id: String, val name: String, val score: Int)

/** Parses an artist search response (`{"artists":[...]}`), in the order the service gives. A missing block is empty. */
fun parseMusicBrainzArtists(json: String): List<MusicBrainzArtist> = TODO("i117-a contract stub: parseMusicBrainzArtists")

/**
 * The fallback artist match (PM decision 1b): the album artist is accepted only when exactly one result has score 100 and
 * its normalized name equals [localArtist] (`normalizeMatchText`), and no other result has score >= 90
 * ([OnlineAlbumMatcher.MIN_SCORE]). Returns that result's id, or null.
 */
object OnlineArtistMatcher {
    fun match(localArtist: String, artists: List<MusicBrainzArtist>): String? = TODO("i117-a contract stub: OnlineArtistMatcher.match")
}
