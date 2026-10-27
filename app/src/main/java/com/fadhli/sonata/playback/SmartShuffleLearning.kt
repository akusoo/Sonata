package com.fadhli.sonata.playback

import com.fadhli.sonata.data.db.ListenEntity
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

/**
 * Learns [LearnedTransitions] from [listenedPlays] (any order, any source) and [tracksById] (the unfiltered library,
 * so a track the library filter hides still resolves). CONTRACT ONLY: the implementation is part of i67-b's
 * implementer slice; see the tests in `SmartShuffleLearningTest`.
 */
fun learnTransitions(listenedPlays: List<ListenEntity>, tracksById: Map<Long, Track>): LearnedTransitions =
    TODO("i67-b: learnTransitions is not implemented yet")
