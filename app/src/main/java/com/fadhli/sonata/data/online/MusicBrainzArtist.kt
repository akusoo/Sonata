package com.fadhli.sonata.data.online

import org.json.JSONObject

/** One result of a MusicBrainz artist search: id, name and the search score (0..100). */
data class MusicBrainzArtist(val id: String, val name: String, val score: Int)

/** Parses an artist search response (`{"artists":[...]}`), in the order the service gives. A missing block is empty. */
fun parseMusicBrainzArtists(json: String): List<MusicBrainzArtist> {
    val array = JSONObject(json).optJSONArray("artists") ?: return emptyList()
    val out = ArrayList<MusicBrainzArtist>(array.length())
    for (i in 0 until array.length()) {
        val a = array.optJSONObject(i) ?: continue
        val id = a.optString("id").takeIf { it.isNotEmpty() } ?: continue
        out += MusicBrainzArtist(id, a.optString("name"), a.optInt("score", 0))
    }
    return out
}

/**
 * The fallback artist match (PM decision 1b): the album artist is accepted only when exactly one result has score 100 and
 * its normalized name equals [localArtist] (`normalizeMatchText`), and no other result has score >= 90
 * ([OnlineAlbumMatcher.MIN_SCORE]). Returns that result's id, or null.
 */
object OnlineArtistMatcher {
    fun match(localArtist: String, artists: List<MusicBrainzArtist>): String? {
        val exact = artists.singleOrNull { it.score == EXACT_SCORE } ?: return null
        if (normalizeMatchText(exact.name) != normalizeMatchText(localArtist)) return null
        if (artists.any { it !== exact && it.score >= OnlineAlbumMatcher.MIN_SCORE }) return null
        return exact.id
    }

    private const val EXACT_SCORE = 100
}
