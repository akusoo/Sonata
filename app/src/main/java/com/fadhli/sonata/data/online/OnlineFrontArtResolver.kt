package com.fadhli.sonata.data.online

/** Lookups per album at most: each is one rate-limited (1 per second) MusicBrainz request. */
const val MAX_FRONT_ART_LOOKUPS = 3

sealed interface FrontArtResolution {
    data class Resolved(val match: OnlineAlbumMatch) : FrontArtResolution

    /** A lookup failed (or was blocked): temporary, nothing is cached. */
    data object Failed : FrontArtResolution
}

/**
 * Turns a search response into a match. A search carries no front-art flag, only a release lookup does, so: filter
 * and rank on every rule except front art ([OnlineAlbumMatcher.candidatesIgnoringFrontArt]), then look the flag up in
 * rank order, at most [maxLookups] (one request each). The first release with front art wins; the lookups continue
 * only inside the winner's rank tier, so the ambiguity rule (different release groups at the same top rank means
 * NotFound) still sees every tied rival the budget allows. [lookupFront] returns null on failure.
 */
suspend fun resolveFrontArt(
    album: LocalAlbumForMatch,
    searchResults: List<MusicBrainzRelease>,
    lookupFront: suspend (releaseId: String) -> Boolean?,
    maxLookups: Int = MAX_FRONT_ART_LOOKUPS,
): FrontArtResolution {
    val ranked = OnlineAlbumMatcher.candidatesIgnoringFrontArt(album, searchResults)
    if (ranked.isEmpty()) return FrontArtResolution.Resolved(OnlineAlbumMatch.NotFound)

    val withArt = ArrayList<MusicBrainzRelease>()
    var winner: MusicBrainzRelease? = null
    var lookups = 0
    for (release in ranked) {
        if (lookups >= maxLookups) break
        if (winner != null && !OnlineAlbumMatcher.sameRank(album, winner, release)) break
        val front = lookupFront(release.id) ?: return FrontArtResolution.Failed
        lookups++
        if (front) {
            withArt += release.copy(hasFrontArt = true)
            if (winner == null) winner = release
        }
    }
    return FrontArtResolution.Resolved(OnlineAlbumMatcher.pick(album, withArt))
}
