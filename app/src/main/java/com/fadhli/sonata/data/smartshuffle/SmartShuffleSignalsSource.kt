package com.fadhli.sonata.data.smartshuffle

import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.playcount.PlayCountRepository
import com.fadhli.sonata.data.rating.RatingRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow

/**
 * Combines the user's history sources into one per-track [SmartShuffleSignals] snapshot for the picker (i67-a).
 *
 * CONTRACT STUB (TODO bodies): the test pins the shape only. Expected behaviour: ratings from [ratingRepository],
 * favorites from [favoriteRepository], tap counts from [playCountRepository], listened plays from
 * [listenRepository] aggregated per track (count, newest start). An empty snapshot until the first emission.
 * Any `combine`/`flowOn` runs on the injected [dispatcher], never a hardcoded one.
 */
class SmartShuffleSignalsSource(
    private val ratingRepository: RatingRepository,
    private val favoriteRepository: FavoriteRepository,
    private val playCountRepository: PlayCountRepository,
    private val listenRepository: ListenRepository,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {

    /** The latest snapshot. Read with `.value` by the picker. */
    val signals: StateFlow<SmartShuffleSignals>
        get() = TODO("i67-a: combine ratings, favorites, tap counts and listened plays")
}
