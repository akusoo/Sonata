package com.fadhli.sonata.data.smartshuffle

import android.util.Log
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.playcount.PlayCountRepository
import com.fadhli.sonata.data.rating.RatingRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * [SmartShuffleSignalsSource] over fake repositories (mocked at their boundary). The dispatcher is the rule's, so
 * the combine runs on the test scheduler, as the other flow tests in this project do.
 */
class SmartShuffleSignalsSourceTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Before
    fun stubLog() {
        // android.util.Log is not available on the plain JVM; the source logs a swallowed failure through it.
        mockkStatic(Log::class)
        every { Log.w(any<String>(), any<String>(), any<Throwable>()) } returns 0
    }

    @After
    fun unstubLog() {
        unmockkStatic(Log::class)
    }

    private fun listen(id: Long, trackId: Long, startedAt: Long) = ListenEntity(
        id = id,
        trackId = trackId,
        startedAt = startedAt,
        listenedMs = 40_000L,
        durationMs = 180_000L,
        source = "USER",
    )

    private fun ratingsOf(flow: Flow<Map<Long, Int>>) = mockk<RatingRepository> {
        every { ratings() } returns flow
    }

    private fun favoritesOf(flow: Flow<Set<Long>>) = mockk<FavoriteRepository> {
        every { favoriteTrackIds() } returns flow
    }

    private fun tapsOf(flow: Flow<Map<Long, Int>>) = mockk<PlayCountRepository> {
        every { tapCounts() } returns flow
    }

    private fun listensOf(flow: Flow<List<ListenEntity>>) = mockk<ListenRepository> {
        every { listenedPlays() } returns flow
    }

    @Test
    fun `combines ratings, favorites, listened plays and tap counts into one snapshot per track`() =
        runTest(mainDispatcherRule.dispatcher) {
            val source = SmartShuffleSignalsSource(
                ratingRepository = ratingsOf(flowOf(mapOf(1L to 4, 2L to 1))),
                favoriteRepository = favoritesOf(flowOf(setOf(2L, 3L))),
                playCountRepository = tapsOf(flowOf(mapOf(1L to 3, 4L to 1))),
                listenRepository = listensOf(
                    flowOf(listOf(listen(3, 1L, 500L), listen(2, 3L, 200L), listen(1, 1L, 100L))),
                ),
                scope = backgroundScope,
                dispatcher = mainDispatcherRule.dispatcher,
            )

            source.signals.test {
                assertThat(awaitItem()).isEqualTo(SmartShuffleSignals())
                assertThat(awaitItem()).isEqualTo(
                    SmartShuffleSignals(
                        ratings = mapOf(1L to 4, 2L to 1),
                        favorites = setOf(2L, 3L),
                        listens = mapOf(
                            1L to ListenStat(listenedCount = 2, lastListenedAt = 500L),
                            3L to ListenStat(listenedCount = 1, lastListenedAt = 200L),
                        ),
                        tapCounts = mapOf(1L to 3, 4L to 1),
                    ),
                )
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `the newest listen is the last listened time whatever order the rows arrive in`() =
        runTest(mainDispatcherRule.dispatcher) {
            val source = SmartShuffleSignalsSource(
                ratingRepository = ratingsOf(flowOf(emptyMap())),
                favoriteRepository = favoritesOf(flowOf(emptySet())),
                playCountRepository = tapsOf(flowOf(emptyMap())),
                listenRepository = listensOf(flowOf(listOf(listen(1, 7L, 100L), listen(2, 7L, 900L)))),
                scope = backgroundScope,
                dispatcher = mainDispatcherRule.dispatcher,
            )

            source.signals.test {
                awaitItem()
                assertThat(awaitItem().listens).isEqualTo(mapOf(7L to ListenStat(listenedCount = 2, lastListenedAt = 900L)))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a rating change is pushed into the snapshot`() = runTest(mainDispatcherRule.dispatcher) {
        val ratings = MutableStateFlow<Map<Long, Int>>(emptyMap())
        val source = SmartShuffleSignalsSource(
            ratingRepository = ratingsOf(ratings),
            favoriteRepository = favoritesOf(flowOf(emptySet())),
            playCountRepository = tapsOf(flowOf(emptyMap())),
            listenRepository = listensOf(flowOf(emptyList())),
            scope = backgroundScope,
            dispatcher = mainDispatcherRule.dispatcher,
        )

        source.signals.test {
            assertThat(awaitItem()).isEqualTo(SmartShuffleSignals())

            ratings.value = mapOf(5L to 2)

            assertThat(awaitItem()).isEqualTo(SmartShuffleSignals(ratings = mapOf(5L to 2)))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a failing source leaves the empty snapshot and does not crash the scope`() =
        runTest(mainDispatcherRule.dispatcher) {
            val uncaught = mutableListOf<Throwable>()
            val applicationLikeScope = applicationLikeScope(uncaught)
            val source = SmartShuffleSignalsSource(
                ratingRepository = ratingsOf(flow { throw IllegalStateException("room is down") }),
                favoriteRepository = favoritesOf(flowOf(setOf(2L))),
                playCountRepository = tapsOf(flowOf(emptyMap())),
                listenRepository = listensOf(flowOf(emptyList())),
                scope = applicationLikeScope,
                dispatcher = mainDispatcherRule.dispatcher,
            )

            advanceUntilIdle()

            assertThat(source.signals.value).isEqualTo(SmartShuffleSignals())
            assertThat(uncaught).isEmpty()
        }

    @Test
    fun `a source failing after a good snapshot degrades back to the empty snapshot`() =
        runTest(mainDispatcherRule.dispatcher) {
            val uncaught = mutableListOf<Throwable>()
            val applicationLikeScope = applicationLikeScope(uncaught)
            val fail = CompletableDeferred<Unit>()
            val source = SmartShuffleSignalsSource(
                ratingRepository = ratingsOf(
                    flow {
                        emit(mapOf(1L to 5))
                        fail.await()
                        throw IllegalStateException("room went away")
                    },
                ),
                favoriteRepository = favoritesOf(flowOf(emptySet())),
                playCountRepository = tapsOf(flowOf(emptyMap())),
                listenRepository = listensOf(flowOf(emptyList())),
                scope = applicationLikeScope,
                dispatcher = mainDispatcherRule.dispatcher,
            )
            advanceUntilIdle()
            assertThat(source.signals.value).isEqualTo(SmartShuffleSignals(ratings = mapOf(1L to 5)))

            fail.complete(Unit)
            advanceUntilIdle()

            assertThat(source.signals.value).isEqualTo(SmartShuffleSignals())
            assertThat(uncaught).isEmpty()
        }

    /**
     * Stands in for the app's `applicationScope`: a SupervisorJob and no handler of its own, so a failure inside the
     * eagerly started `stateIn` would reach the uncaught-exception path (and kill the process). The handler here only
     * records what would have escaped.
     */
    private fun applicationLikeScope(uncaught: MutableList<Throwable>) = CoroutineScope(
        SupervisorJob() + mainDispatcherRule.dispatcher + CoroutineExceptionHandler { _, e -> uncaught += e },
    )
}
