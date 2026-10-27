package com.fadhli.sonata.data.smartshuffle

import android.util.Log
import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.listen.ListenRules
import com.fadhli.sonata.data.listen.ListenSource
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.playcount.PlayCountRepository
import com.fadhli.sonata.data.rating.RatingRepository
import com.fadhli.sonata.playback.LearnedTransitions
import com.fadhli.sonata.playback.learnTransitions
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/**
 * Combines the user's history sources into one per-track [SmartShuffleSignals] snapshot for the picker (i67-a, i67-b):
 * ratings from [ratingRepository], favorites from [favoriteRepository], tap counts from [playCountRepository] and the
 * raw plays from [listenRepository]. From the plays, aggregated in Kotlin rather than by new DAO queries (the rows
 * are already streamed for the stats screens and a personal library's history is small), come the per-track listen
 * stats ([aggregateListens], listened plays only), the skipped smart-shuffle suggestions and, with [allTracks] (the
 * unfiltered library, so a track the library filter hides still resolves), the learned transitions
 * ([learnTransitions]). The learned counts are recomputed only when the plays or the library change, never per pick
 * and never on a rating or favorite change.
 *
 * [allTracks] is collected only while [mediaPermissionGranted] is true: the library flow must not be subscribed
 * before the media permission is held (see `MediaLibraryRepository.allTracks`). Until the grant, and after a revoke,
 * the library is empty, so the learned transitions are empty (the other sources do not need the permission).
 *
 * [signals] starts collecting immediately ([SharingStarted.Eagerly]) in [scope] because its only reader is the
 * playback controller's `.value`, which is never a subscriber. It holds an empty snapshot until all five sources
 * have emitted once (the picker then degrades to a plain random pick) and follows every later change, so it never
 * drifts from Room. If a source fails, the failure is logged and the snapshot goes back to empty (the flow ends
 * there, it does not retry). All the work runs on the injected [dispatcher], never a hardcoded one.
 */
class SmartShuffleSignalsSource(
    ratingRepository: RatingRepository,
    favoriteRepository: FavoriteRepository,
    playCountRepository: PlayCountRepository,
    listenRepository: ListenRepository,
    allTracks: Flow<List<Track>>,
    mediaPermissionGranted: Flow<Boolean> = flowOf(true),
    scope: CoroutineScope,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {

    /** What the raw plays (with the library) yield; one value so the plays are read, and the learning run, once. */
    private data class PlayDerived(
        val listens: Map<Long, ListenStat>,
        val skipped: List<SkippedSuggestion>,
        val learned: LearnedTransitions,
    )

    // [allTracks] must not be collected before the media permission is held (its KDoc: a failing query ends the shared
    // flow, and a permanent early subscriber would keep the screens on that dead flow). So it is subscribed only
    // while [mediaPermissionGranted] is true; until then, and after a revoke, the library is empty and the learned
    // counts are empty with it (ratings, favorites, tap counts and plays do not need the permission).
    private val library: Flow<List<Track>> = mediaPermissionGranted
        .distinctUntilChanged()
        .flatMapLatest { granted -> if (granted) allTracks else flowOf(emptyList()) }

    private val playDerived: Flow<PlayDerived> = combine(listenRepository.allPlays(), library) { rows, tracks ->
        val listened = rows.filter { ListenRules.isListened(it.listenedMs, it.durationMs) }
        PlayDerived(
            listens = aggregateListens(listened),
            skipped = skippedSuggestions(rows),
            learned = learnTransitions(listened, tracks.associateBy { it.id }),
        )
    }

    /** The latest snapshot. Read with `.value` by the picker. */
    val signals: StateFlow<SmartShuffleSignals> = combine(
        ratingRepository.ratings(),
        favoriteRepository.favoriteTrackIds(),
        playCountRepository.tapCounts(),
        playDerived,
    ) { ratings, favorites, tapCounts, plays ->
        SmartShuffleSignals(
            ratings = ratings,
            favorites = favorites,
            listens = plays.listens,
            tapCounts = tapCounts,
            learned = plays.learned,
            skippedSuggestions = plays.skipped,
        )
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

/**
 * The skipped smart-shuffle suggestions among [rows]: SMART_SHUFFLE plays that are not LISTENED (i52's rule, one place:
 * [ListenRules]), oldest first whatever order the rows arrive in.
 */
internal fun skippedSuggestions(rows: List<ListenEntity>): List<SkippedSuggestion> = rows
    .filter { ListenSource.fromStored(it.source) == ListenSource.SMART_SHUFFLE && !ListenRules.isListened(it.listenedMs, it.durationMs) }
    .sortedBy { it.startedAt }
    .map { SkippedSuggestion(trackId = it.trackId, startedAt = it.startedAt) }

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
