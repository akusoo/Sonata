package com.fadhli.sonata.playback

import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.listen.ListenRules
import com.fadhli.sonata.data.model.Track

/**
 * What smart shuffle keys a transition under (i67-b). A genre belongs to a [Family]; an unlisted genre ([SmartShuffleFamily.OTHER])
 * is keyed by its normalized name ([Named]); a track with no genre (null or blank) is [None].
 */
sealed interface GenreKey {
    data class Family(val family: SmartShuffleFamily) : GenreKey

    /** OTHER, keyed by the normalized (trimmed, lowercased) genre name. */
    data class Named(val genre: String) : GenreKey

    data object None : GenreKey
}

/**
 * Counts of consecutive LISTENED plays A -> B (i67-b), oldest to newest, from [learnTransitions]. A pair counts when B
 * started at most [SMART_SHUFFLE_TRANSITION_WINDOW_MS] after A's start plus A's listened time.
 *
 *  - [genrePairs]: keyed by (group of A, group of B).
 *  - [artistPairs]: keyed by (primary artist of A, primary artist of B), both trimmed and lowercased.
 *
 * Plain data, no Android types, so the picker stays pure. [EMPTY] is no history.
 */
data class LearnedTransitions(
    val genrePairs: Map<Pair<GenreKey, GenreKey>, Int> = emptyMap(),
    val artistPairs: Map<Pair<String, String>, Int> = emptyMap(),
) {
    companion object {
        val EMPTY = LearnedTransitions()
    }
}

/** The transition group of [genre]: its family, its normalized name when the family is OTHER, [GenreKey.None] without a genre. */
internal fun genreKeyOf(genre: String?): GenreKey {
    val normalized = normalizeGenre(genre) ?: return GenreKey.None
    val family = familyOf(normalized) ?: return GenreKey.None
    return if (family == SmartShuffleFamily.OTHER) GenreKey.Named(normalized) else GenreKey.Family(family)
}

/** The first credited artist of [track], trimmed and lowercased (the key of [LearnedTransitions.artistPairs]). */
internal fun primaryArtistKey(track: Track): String =
    (track.artists.firstOrNull() ?: track.artist).trim().lowercase()

/**
 * Learns [LearnedTransitions] from [listenedPlays] (any order, any source) and [tracksById] (the unfiltered library, so a track
 * the library filter hides still resolves). Only LISTENED plays ([ListenRules]) are used, oldest to newest; skipped
 * plays are dropped before pairing, so they never break a pair either. A play whose track is not in [tracksById]
 * (deleted from the device) is dropped the same way: its genre and artist are unknown, so it forms no pair.
 */
fun learnTransitions(listenedPlays: List<ListenEntity>, tracksById: Map<Long, Track>): LearnedTransitions {
    val listened = listenedPlays
        .filter { ListenRules.isListened(it.listenedMs, it.durationMs) && it.trackId in tracksById }
        .sortedWith(compareBy({ it.startedAt }, { it.trackId }, { it.listenedMs }))
    if (listened.size < 2) return LearnedTransitions.EMPTY

    val genreKeys = HashMap<Long, GenreKey>()
    val artistKeys = HashMap<Long, String>()
    val genrePairs = HashMap<Pair<GenreKey, GenreKey>, Int>()
    val artistPairs = HashMap<Pair<String, String>, Int>()
    for (i in 0 until listened.size - 1) {
        val a = listened[i]
        val b = listened[i + 1]
        if (b.startedAt - (a.startedAt + a.listenedMs) > SMART_SHUFFLE_TRANSITION_WINDOW_MS) continue
        val trackA = tracksById.getValue(a.trackId)
        val trackB = tracksById.getValue(b.trackId)
        val genreA = genreKeys.getOrPut(a.trackId) { genreKeyOf(trackA.genre) }
        val genreB = genreKeys.getOrPut(b.trackId) { genreKeyOf(trackB.genre) }
        genrePairs.merge(genreA to genreB, 1, Int::plus)
        val artistA = artistKeys.getOrPut(a.trackId) { primaryArtistKey(trackA) }
        val artistB = artistKeys.getOrPut(b.trackId) { primaryArtistKey(trackB) }
        artistPairs.merge(artistA to artistB, 1, Int::plus)
    }
    return LearnedTransitions(genrePairs, artistPairs)
}
