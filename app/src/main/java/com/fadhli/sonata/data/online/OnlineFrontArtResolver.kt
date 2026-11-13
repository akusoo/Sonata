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
    includeUnverifiedCandidates: Boolean = false,
): FrontArtResolution {
    val ranked = OnlineAlbumMatcher.candidatesIgnoringFrontArt(album, searchResults)
    if (ranked.isEmpty()) return FrontArtResolution.Resolved(OnlineAlbumMatch.NotFound)

    val withArt = ArrayList<MusicBrainzRelease>()
    var winner: MusicBrainzRelease? = null
    var lookups = 0
    val looked = HashSet<String>()
    for (release in ranked) {
        if (lookups >= maxLookups) break
        if (winner != null && !OnlineAlbumMatcher.sameRank(album, winner, release)) break
        val front = lookupFront(release.id) ?: return FrontArtResolution.Failed
        lookups++
        looked += release.id
        if (front) {
            withArt += release.copy(hasFrontArt = true)
            if (winner == null) winner = release
        }
    }
    val picked = OnlineAlbumMatcher.pick(album, withArt)
    if (!includeUnverifiedCandidates || picked !is OnlineAlbumMatch.Found) return FrontArtResolution.Resolved(picked)
    // i116-c: the "change cover" sheet wants up to MAX_CANDIDATE_IDS alternatives, not only the (at most 3) looked up.
    // The rest of the ranked list follows, front art unverified: a candidate whose image fails to load is simply left
    // out of the sheet. Ids already looked up and found without front art are not offered.
    val noArt = looked - withArt.mapTo(HashSet()) { it.id }
    val extras = ranked.map { it.id }.filter { it !in noArt }
    return FrontArtResolution.Resolved(
        picked.copy(candidateIds = (picked.candidateIds + extras).distinct().take(OnlineAlbumMatcher.MAX_CANDIDATE_IDS)),
    )
}
