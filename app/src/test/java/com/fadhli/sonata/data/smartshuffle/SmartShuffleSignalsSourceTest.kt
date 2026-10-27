package com.fadhli.sonata.data.smartshuffle

import android.net.Uri
import android.util.Log
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.playcount.PlayCountRepository
import com.fadhli.sonata.data.rating.RatingRepository
import com.fadhli.sonata.playback.GenreKey
import com.fadhli.sonata.playback.SmartShuffleFamily
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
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

    /** i67-b: the source reads the raw rows (skips included), not just the listened ones. */
    private fun listensOf(flow: Flow<List<ListenEntity>>) = mockk<ListenRepository> {
        every { allPlays() } returns flow
    }

    private fun track(id: Long, genre: String?) = Track(
        id = id,
        title = "Track $id",
        artist = "Artist $id",
        artistId = 1L,
        album = "Album $id",
        albumId = id,
        durationMs = 180_000L,
        trackNumber = null,
        dateAddedSeconds = 0L,
        contentUri = mockk<Uri>(relaxed = true),
        albumArtUri = mockk<Uri>(relaxed = true),
        genre = genre,
    )

    /** A play row with the 180 s track length the listened/skipped rule needs. */
    private fun play(id: Long, trackId: Long, startedAt: Long, listenedMs: Long, source: String) = ListenEntity(
        id = id,
        trackId = trackId,
        startedAt = startedAt,
        listenedMs = listenedMs,
        durationMs = 180_000L,
        source = source,
    )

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
                allTracks = flowOf(emptyList()),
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
                allTracks = flowOf(emptyList()),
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
            allTracks = flowOf(emptyList()),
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
                allTracks = flowOf(emptyList()),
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
                allTracks = flowOf(emptyList()),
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

    @Test
    fun `the snapshot carries the learned transitions, from listened plays, with genres from the unfiltered library`() =
        runTest(mainDispatcherRule.dispatcher) {
            val source = SmartShuffleSignalsSource(
                ratingRepository = ratingsOf(flowOf(emptyMap())),
                favoriteRepository = favoritesOf(flowOf(emptySet())),
                playCountRepository = tapsOf(flowOf(emptyMap())),
                listenRepository = listensOf(
                    // Newest first, as the DAO hands them over: a rock song (1), then a K-Pop song (2) four minutes later.
                    flowOf(
                        listOf(
                            play(2, 2L, startedAt = 240_000L, listenedMs = 40_000L, source = "QUEUE"),
                            play(1, 1L, startedAt = 0L, listenedMs = 40_000L, source = "USER"),
                        ),
                    ),
                ),
                allTracks = flowOf(listOf(track(1L, "Rock"), track(2L, "K-Pop"))),
                scope = backgroundScope,
                dispatcher = mainDispatcherRule.dispatcher,
            )

            runCurrent()

            val rock = GenreKey.Family(SmartShuffleFamily.ROCK)
            val pop = GenreKey.Family(SmartShuffleFamily.POP)
            assertThat(source.signals.value.learned.genrePairs).containsExactly(rock to pop, 1)
        }

    @Test
    fun `a skipped smart-shuffle suggestion is in the snapshot, while other skips are not and skips are never listens`() =
        runTest(mainDispatcherRule.dispatcher) {
            val source = SmartShuffleSignalsSource(
                ratingRepository = ratingsOf(flowOf(emptyMap())),
                favoriteRepository = favoritesOf(flowOf(emptySet())),
                playCountRepository = tapsOf(flowOf(emptyMap())),
                listenRepository = listensOf(
                    flowOf(
                        listOf(
                            play(4, 3L, startedAt = 700L, listenedMs = 40_000L, source = "SMART_SHUFFLE"),
                            play(3, 2L, startedAt = 600L, listenedMs = 5_000L, source = "USER"),
                            play(2, 1L, startedAt = 500L, listenedMs = 5_000L, source = "SMART_SHUFFLE"),
                        ),
                    ),
                ),
                allTracks = flowOf(emptyList()),
                scope = backgroundScope,
                dispatcher = mainDispatcherRule.dispatcher,
            )

            runCurrent()

            assertThat(source.signals.value.skippedSuggestions).containsExactly(SkippedSuggestion(trackId = 1L, startedAt = 500L))
            assertThat(source.signals.value.listens).isEqualTo(mapOf(3L to ListenStat(listenedCount = 1, lastListenedAt = 700L)))
        }

    /**
     * A library flow that counts how many times it is collected (as the shared `allTracks()` would be subscribed to),
     * plus the repositories around it: two listened plays, rock then K-Pop, so the library decides whether a learned pair exists.
     */
    private class CountingLibrary(private val tracks: List<Track>) {
        var subscriptions = 0
            private set
        val flow: Flow<List<Track>> = flow {
            subscriptions++
            emit(tracks)
            awaitCancellation()
        }
    }

    private fun sourceOver(allTracks: Flow<List<Track>>, gate: Flow<Boolean>, scope: CoroutineScope) = SmartShuffleSignalsSource(
        ratingRepository = ratingsOf(flowOf(emptyMap())),
        favoriteRepository = favoritesOf(flowOf(emptySet())),
        playCountRepository = tapsOf(flowOf(emptyMap())),
        listenRepository = listensOf(
            flowOf(
                listOf(
                    play(2, 2L, startedAt = 240_000L, listenedMs = 40_000L, source = "QUEUE"),
                    play(1, 1L, startedAt = 0L, listenedMs = 40_000L, source = "USER"),
                ),
            ),
        ),
        allTracks = allTracks,
        mediaPermissionGranted = gate,
        scope = scope,
        dispatcher = mainDispatcherRule.dispatcher,
    )

    @Test
    fun `the library is not subscribed to while the media permission is missing, and the snapshot has no learned data`() =
        runTest(mainDispatcherRule.dispatcher) {
            val library = CountingLibrary(listOf(track(1L, "Rock"), track(2L, "K-Pop")))
            val gate = MutableStateFlow(false)

            val source = sourceOver(library.flow, gate, backgroundScope)
            runCurrent()

            assertThat(library.subscriptions).isEqualTo(0)
            assertThat(source.signals.value.learned.genrePairs).isEmpty()
        }

    @Test
    fun `once the media permission is granted the library is subscribed once and the learned snapshot appears`() =
        runTest(mainDispatcherRule.dispatcher) {
            val library = CountingLibrary(listOf(track(1L, "Rock"), track(2L, "K-Pop")))
            val gate = MutableStateFlow(false)
            val source = sourceOver(library.flow, gate, backgroundScope)
            runCurrent()

            gate.value = true
            runCurrent()

            val rock = GenreKey.Family(SmartShuffleFamily.ROCK)
            val pop = GenreKey.Family(SmartShuffleFamily.POP)
            assertThat(library.subscriptions).isEqualTo(1)
            assertThat(source.signals.value.learned.genrePairs).containsExactly(rock to pop, 1)
        }

    @Test
    fun `a library that is already permitted at construction is subscribed straight away`() =
        runTest(mainDispatcherRule.dispatcher) {
            val library = CountingLibrary(listOf(track(1L, "Rock"), track(2L, "K-Pop")))

            val source = sourceOver(library.flow, MutableStateFlow(true), backgroundScope)
            runCurrent()

            assertThat(library.subscriptions).isEqualTo(1)
            assertThat(source.signals.value.learned.genrePairs).isNotEmpty()
        }

    @Test
    fun `losing the media permission drops the library and the learned data until it is granted again`() =
        runTest(mainDispatcherRule.dispatcher) {
            val library = CountingLibrary(listOf(track(1L, "Rock"), track(2L, "K-Pop")))
            val gate = MutableStateFlow(true)
            val source = sourceOver(library.flow, gate, backgroundScope)
            runCurrent()

            gate.value = false
            runCurrent()
            assertThat(source.signals.value.learned.genrePairs).isEmpty()

            gate.value = true
            runCurrent()
            assertThat(library.subscriptions).isEqualTo(2)
            assertThat(source.signals.value.learned.genrePairs).isNotEmpty()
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
