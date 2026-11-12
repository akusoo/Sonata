package com.fadhli.sonata.data.online

import org.json.JSONObject

/**
 * One MusicBrainz release, as the matcher needs it.
 *
 * [hasFrontArt] is null when the source does not say. A release SEARCH response carries no `cover-art-archive`
 * block, so search results parse with null. The front flag comes from a release LOOKUP
 * (`/ws/2/release/<mbid>?fmt=json`, its `cover-art-archive.front`), which [parseFrontArtFlag] reads.
 */
data class MusicBrainzRelease(
    val id: String,
    val title: String,
    val score: Int,
    val artistNames: List<String>,
    val trackCount: Int?,
    val date: String?,
    val releaseGroupId: String?,
    val hasFrontArt: Boolean?,
)

/**
 * Parses a release search response (`{"releases":[...]}`). Missing or empty `date` becomes null. `trackCount` is the
 * top-level `track-count`. `hasFrontArt` is null (the search has no cover-art block). An empty result gives an
 * empty list. Throws (JSONException) on malformed JSON; the client treats that as a temporary failure.
 */
fun parseMusicBrainzReleases(json: String): List<MusicBrainzRelease> {
    val releases = JSONObject(json).optJSONArray("releases") ?: return emptyList()
    val out = ArrayList<MusicBrainzRelease>(releases.length())
    for (i in 0 until releases.length()) {
        val r = releases.optJSONObject(i) ?: continue
        val id = r.optString("id").takeIf { it.isNotEmpty() } ?: continue
        val names = LinkedHashSet<String>()
        val credits = r.optJSONArray("artist-credit")
        if (credits != null) {
            for (j in 0 until credits.length()) {
                val credit = credits.optJSONObject(j) ?: continue
                credit.optString("name").takeIf { it.isNotEmpty() }?.let(names::add)
                credit.optJSONObject("artist")?.optString("name")?.takeIf { it.isNotEmpty() }?.let(names::add)
            }
        }
        out += MusicBrainzRelease(
            id = id,
            title = r.optString("title"),
            score = r.optInt("score", 0),
            artistNames = names.toList(),
            trackCount = if (r.has("track-count")) r.optInt("track-count") else null,
            date = r.optString("date").takeIf { it.isNotEmpty() },
            releaseGroupId = r.optJSONObject("release-group")?.optString("id")?.takeIf { it.isNotEmpty() },
            hasFrontArt = null,
        )
    }
    return out
}

/** Reads `cover-art-archive.front` from one release lookup object. A missing block reads as false. */
fun parseFrontArtFlag(lookupJson: String): Boolean =
    JSONObject(lookupJson).optJSONObject("cover-art-archive")?.optBoolean("front", false) ?: false
