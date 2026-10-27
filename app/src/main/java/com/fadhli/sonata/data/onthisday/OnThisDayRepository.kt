package com.fadhli.sonata.data.onthisday

import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.model.Track
import java.time.Clock
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow

/**
 * CONTRACT STUB (i57 tests-first). The real body comes with the implementation slice.
 *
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
    fun onThisDay(): Flow<List<Track>> = TODO("i57: OnThisDayRepository.onThisDay is a contract stub")
}
