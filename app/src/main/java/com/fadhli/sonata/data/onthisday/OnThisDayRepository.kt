package com.fadhli.sonata.data.onthisday

import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.model.Track
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn

/**
 * "On this day": the tracks listened to within [ON_THIS_DAY_RADIUS_DAYS] of today's month and day in earlier years,
 * built from the listened plays (`listens`, via [ListenRepository]) and the filtered library
 * (`MediaLibraryRepository.tracks()`), through [onThisDayWindows] and [selectOnThisDay].
 *
 * [clock] gives "now" and [zone] the calendar; both are injected so tests are deterministic. [dispatcher] runs the
 * combine off Main (`flowOn`). Nothing is stored.
 */
class OnThisDayRepository(
    private val listenRepository: ListenRepository,
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {

    /**
     * The strip's tracks, re-emitted when the listened plays or the library change. "Today" is read from [clock]
     * each time the flow computes; it does not tick over at midnight while collection stays open.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun onThisDay(): Flow<List<Track>> =
        listenRepository.earliestListenedAt()
            // A listen write fires every table query (progress updates included); only a new earliest matters here,
            // and the per-window queries below re-emit on their own when a listen lands inside a window.
            .distinctUntilChanged()
            .flatMapLatest { earliestMillis ->
                val windows = onThisDayWindows(
                    today = clock.instant().atZone(zone).toLocalDate(),
                    zone = zone,
                    earliest = earliestMillis?.let(Instant::ofEpochMilli),
                )
                if (windows.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    val perWindow = windows.map { listenRepository.listenedBetween(it.first, it.last) }
                    val listens = combine(perWindow) { lists -> lists.toList().flatten() }
                    combine(listens, mediaLibraryRepository.tracks()) { plays, tracks ->
                        selectOnThisDay(plays, tracks.associateBy { it.id })
                    }
                }
            }
            .flowOn(dispatcher)
}
