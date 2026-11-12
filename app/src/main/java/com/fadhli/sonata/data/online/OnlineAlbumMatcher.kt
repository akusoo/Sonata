package com.fadhli.sonata.data.online

/** The local album being matched. [trackCount] is the number of tracks we hold, which can be fewer than the album has. */
data class LocalAlbumForMatch(
    val title: String,
    val artist: String,
    val trackCount: Int,
)

/** The result of matching one album. */
sealed interface OnlineAlbumMatch {
    /**
     * [candidateIds] is the ordered candidate list, best first, capped at [OnlineAlbumMatcher.MAX_CANDIDATE_IDS]; it
     * starts with [releaseId].
     */
    data class Found(
        val releaseId: String,
        val releaseGroupId: String?,
        val candidateIds: List<String>,
    ) : OnlineAlbumMatch

    data object NotFound : OnlineAlbumMatch
}

/**
 * The pure matcher. A release is a candidate only when ALL hold: score >= [MIN_SCORE]; normalized title equal (see
 * [normalizeAlbumTitleForMatch]); some credited artist name equal after [normalizeMatchText]; the local track count
 * <= the release's track count (unknown count: not a candidate); `hasFrontArt == true`.
 *
 * Order: exact track count first, then higher score, then the earlier date (null last), then input order. Among the
 * candidates with the top rank key, two or more from DIFFERENT release groups make the match ambiguous: NotFound.
 * Fadli prefers no cover to a wrong one.
 */
object OnlineAlbumMatcher {
    const val MIN_SCORE = 90
    const val MAX_CANDIDATE_IDS = 8

    /** Every candidate, filtered and ordered, uncapped. */
    fun candidates(album: LocalAlbumForMatch, releases: List<MusicBrainzRelease>): List<MusicBrainzRelease> =
        sortedByRank(album, filterCandidates(album, releases, requireFrontArt = true))

    /**
     * Same as [candidates] but without the front-art rule: the shortlist the production flow looks front art up for
     * (a search response does not carry the flag).
     */
    fun candidatesIgnoringFrontArt(album: LocalAlbumForMatch, releases: List<MusicBrainzRelease>): List<MusicBrainzRelease> =
        sortedByRank(album, filterCandidates(album, releases, requireFrontArt = false))

    fun match(album: LocalAlbumForMatch, releases: List<MusicBrainzRelease>): OnlineAlbumMatch =
        pick(album, candidates(album, releases))

    /** Applies the ambiguity rule and the cap to an already filtered and ordered [ranked] list. */
    internal fun pick(album: LocalAlbumForMatch, ranked: List<MusicBrainzRelease>): OnlineAlbumMatch {
        val best = ranked.firstOrNull() ?: return OnlineAlbumMatch.NotFound
        val topRank = rankKey(album, best)
        val tied = ranked.takeWhile { rankKey(album, it) == topRank }
        if (tied.map { it.releaseGroupId }.distinct().size > 1) return OnlineAlbumMatch.NotFound
        return OnlineAlbumMatch.Found(
            releaseId = best.id,
            releaseGroupId = best.releaseGroupId,
            candidateIds = ranked.take(MAX_CANDIDATE_IDS).map { it.id },
        )
    }

    private fun filterCandidates(
        album: LocalAlbumForMatch,
        releases: List<MusicBrainzRelease>,
        requireFrontArt: Boolean,
    ): List<MusicBrainzRelease> {
        val title = normalizeAlbumTitleForMatch(album.title)
        val artist = normalizeMatchText(album.artist)
        if (title.isEmpty() || artist.isEmpty()) return emptyList()
        return releases.filter { release ->
            release.score >= MIN_SCORE &&
                normalizeAlbumTitleForMatch(release.title) == title &&
                release.artistNames.any { normalizeMatchText(it) == artist } &&
                (release.trackCount?.let { album.trackCount <= it } ?: false) &&
                (!requireFrontArt || release.hasFrontArt == true)
        }
    }

    /** True when [a] and [b] have the same rank key (exact count, score, date), so neither beats the other. */
    internal fun sameRank(album: LocalAlbumForMatch, a: MusicBrainzRelease, b: MusicBrainzRelease): Boolean =
        rankKey(album, a) == rankKey(album, b)

    private data class Rank(val inexactCount: Int, val negScore: Int, val date: String?)

    private fun rankKey(album: LocalAlbumForMatch, release: MusicBrainzRelease) =
        Rank(if (release.trackCount == album.trackCount) 0 else 1, -release.score, release.date)

    private val dateOrder: Comparator<String?> = nullsLast()

    private fun sortedByRank(album: LocalAlbumForMatch, filtered: List<MusicBrainzRelease>): List<MusicBrainzRelease> =
        filtered.sortedWith { a, b ->
            val ka = rankKey(album, a)
            val kb = rankKey(album, b)
            compareValuesBy(ka, kb, { it.inexactCount }, { it.negScore }).let { c ->
                if (c != 0) c else dateOrder.compare(ka.date, kb.date)
            }
        }
}
