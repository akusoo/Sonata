package com.fadhli.sonata.data.smartshuffle

import android.util.Log
import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.listen.ListenRules
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.playcount.PlayCountRepository
import com.fadhli.sonata.data.rating.RatingRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Combines the user's history sources into one per-track [SmartShuffleSignals] snapshot for the picker (i67-a):
 * ratings from [ratingRepository], favorites from [favoriteRepository], tap counts from [playCountRepository] and
 * listened plays from [listenRepository], the last aggregated per track in Kotlin ([aggregateListens]) rather than
 * by a new DAO query: the rows are already streamed for the stats screens and a personal library's history is small.
 *
 * [signals] starts collecting immediately ([SharingStarted.Eagerly]) in [scope] because its only reader is the
 * playback controller's `.value`, which is never a subscriber. It holds an empty snapshot until all four sources
 * have emitted once (the picker then degrades to a plain random pick) and follows every later change, so it never
 * drifts from Room. If a source fails, the failure is logged and the snapshot goes back to empty (the flow ends
 * there, it does not retry). Any `combine`/`flowOn` runs on the injected [dispatcher], never a hardcoded one.
 */
class SmartShuffleSignalsSource(
    ratingRepository: RatingRepository,
    favoriteRepository: FavoriteRepository,
    playCountRepository: PlayCountRepository,
    listenRepository: ListenRepository,
    /**
     * The unfiltered library (i67-b): learned transitions resolve a listened track's genre and artist by id, and a
     * track the library filter hides must still resolve. CONTRACT: i67-b implementers read it; not yet used.
     */
    allTracks: Flow<List<Track>>,
    scope: CoroutineScope,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {

    /** The latest snapshot. Read with `.value` by the picker. */
    val signals: StateFlow<SmartShuffleSignals> = combine(
        ratingRepository.ratings(),
        favoriteRepository.favoriteTrackIds(),
        playCountRepository.tapCounts(),
        // i67-b: the raw rows (skips included) are read once; the listened subset is what the listens map counts.
        // TODO(i67-b): learned transitions and skipped suggestions are derived from the same rows plus [allTracks].
        listenRepository.allPlays().map { rows ->
            aggregateListens(rows.filter { ListenRules.isListened(it.listenedMs, it.durationMs) })
        },
    ) { ratings, favorites, tapCounts, listens ->
        SmartShuffleSignals(ratings = ratings, favorites = favorites, listens = listens, tapCounts = tapCounts)
    }
        .flowOn(dispatcher)
        // [scope] is the application scope (SupervisorJob, no handler), so a Room failure in any source would be an
        // uncaught exception that kills the process. Log it and fall back to the empty snapshot (a plain random pick).
        .catch { error ->
            Log.w("SmartShuffleSignals", "Signals source failed, smart shuffle falls back to a plain random pick", error)
            emit(SmartShuffleSignals())
        }
        .stateIn(scope, SharingStarted.Eagerly, SmartShuffleSignals())
}

/** Per track: how many of [listenedPlays] it has and the newest start among them (rows may arrive in any order). */
internal fun aggregateListens(listenedPlays: List<ListenEntity>): Map<Long, ListenStat> {
    val counts = HashMap<Long, Int>()
    val newest = HashMap<Long, Long>()
    for (play in listenedPlays) {
        counts.merge(play.trackId, 1, Int::plus)
        newest.merge(play.trackId, play.startedAt, ::maxOf)
    }
    return counts.mapValues { (trackId, count) -> ListenStat(count, newest.getValue(trackId)) }
}
