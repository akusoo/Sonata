package com.fadhli.sonata.data.stats

import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.listen.ListenRepository
import java.time.Clock
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Listening statistics, derived on demand from the listened plays (`listens`, via [ListenRepository]) and the
 * filtered library (`MediaLibraryRepository.tracks()`). Nothing is stored: the numbers are recomputed by
 * [computeStats] whenever either input changes.
 *
 * [clock] supplies "now" and [zone] the calendar the ranges are cut on (the phone's zone in production). Both
 * are injected so tests are deterministic. [dispatcher] runs the combine and the computation off Main
 * (`flowOn`); tests pass the TestDispatcher backing their scope.
 *
 * STUB (i59-a, tests first): [stats] emits [StatsResult.Empty] and nothing else. The real body combines the
 * range's listened plays with `tracks()` and calls [computeStats], with the range start worked out when the
 * flow is collected.
 */
class StatsRepository(
    private val listenRepository: ListenRepository,
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {

    /** Statistics for [range], re-emitted whenever the library or the listened plays change. */
    fun stats(range: StatsRange): Flow<StatsResult> = flowOf(StatsResult.Empty)
}
