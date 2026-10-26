package com.fadhli.sonata.ui.stats

import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.stats.BusiestDay
import com.fadhli.sonata.data.stats.StatsRange
import com.fadhli.sonata.data.stats.StatsRepository
import com.fadhli.sonata.data.stats.StatsResult
import com.fadhli.sonata.data.stats.TopAlbum
import com.fadhli.sonata.data.stats.TopArtist
import com.fadhli.sonata.data.stats.TopTrack
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * [StatsViewModel] (i59-b): the default range is month, the state starts at Loading and follows the repository's
 * answer for the selected range (Loaded or Empty, both carrying the range), and switching the range re-collects
 * `stats(range)` and drops whatever the previous range was still sending. The repository is mocked at its boundary.
 *
 * The range choice lives only in the ViewModel (no saved state), so it is not tested here beyond the default.
 */
class StatsViewModelTest {

    // viewModelScope.launch under stateIn needs Dispatchers.Main routed through the test scheduler
    // (see MainDispatcherRule's doc comment for the race this prevents).
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val statsRepository = mockk<StatsRepository>()

    private fun loaded(listenCount: Int, totalMs: Long): StatsResult.Loaded = StatsResult.Loaded(
        listenCount = listenCount,
        totalMs = totalMs,
        topTracks = listOf(
            TopTrack(trackId = 1L, title = "Song", artist = "Artist", listenCount = listenCount, listenedMs = totalMs),
        ),
        topArtists = listOf(TopArtist(artistId = 9L, name = "Artist", listenCount = listenCount, listenedMs = totalMs)),
        topAlbums = listOf(
            TopAlbum(albumId = 4L, title = "Album", artist = "Artist", listenCount = listenCount, listenedMs = totalMs),
        ),
        busiestDay = BusiestDay(LocalDate.of(2026, 10, 23), listenedMs = totalMs, listenCount = listenCount),
        firstListen = LocalDate.of(2026, 10, 1),
    )

    private val monthResult = loaded(listenCount = 14, totalMs = 2_700_000L)
    private val weekResult = loaded(listenCount = 3, totalMs = 600_000L)

    @Test
    fun `the default range is month, and month is what gets queried on start`() = runTest(mainDispatcherRule.dispatcher) {
        every { statsRepository.stats(any()) } returns MutableSharedFlow()
        val viewModel = StatsViewModel(statsRepository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(StatsUiState.Loading(StatsRange.MONTH))
            advanceUntilIdle()
            verify(exactly = 1) { statsRepository.stats(StatsRange.MONTH) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `loading is the state until the repository answers`() = runTest(mainDispatcherRule.dispatcher) {
        every { statsRepository.stats(StatsRange.MONTH) } returns MutableSharedFlow()
        val viewModel = StatsViewModel(statsRepository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(StatsUiState.Loading(StatsRange.MONTH))
            advanceUntilIdle()
            verify(exactly = 1) { statsRepository.stats(StatsRange.MONTH) }
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a range with listens maps to Loaded, carrying the range and the repository numbers`() =
        runTest(mainDispatcherRule.dispatcher) {
            every { statsRepository.stats(StatsRange.MONTH) } returns flowOf(monthResult)
            val viewModel = StatsViewModel(statsRepository)

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(StatsUiState.Loading(StatsRange.MONTH))
                assertThat(awaitItem()).isEqualTo(StatsUiState.Loaded(StatsRange.MONTH, monthResult))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `a range with no counted listens maps to Empty, carrying the range`() = runTest(mainDispatcherRule.dispatcher) {
        every { statsRepository.stats(StatsRange.MONTH) } returns flowOf(StatsResult.Empty)
        val viewModel = StatsViewModel(statsRepository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(StatsUiState.Loading(StatsRange.MONTH))
            assertThat(awaitItem()).isEqualTo(StatsUiState.Empty(StatsRange.MONTH))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `an identical re-emission from the repository does not change the state`() = runTest(mainDispatcherRule.dispatcher) {
        // The listen tracker's progress writes re-trigger the query while the page is open (i59-a review nit):
        // the same numbers coming back must not show up as a new state.
        val source = MutableSharedFlow<StatsResult>()
        every { statsRepository.stats(StatsRange.MONTH) } returns source
        val viewModel = StatsViewModel(statsRepository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(StatsUiState.Loading(StatsRange.MONTH))
            advanceUntilIdle()
            source.emit(monthResult)
            assertThat(awaitItem()).isEqualTo(StatsUiState.Loaded(StatsRange.MONTH, monthResult))
            source.emit(monthResult)
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `selecting another range shows it as loading, then queries and shows that range`() =
        runTest(mainDispatcherRule.dispatcher) {
            every { statsRepository.stats(StatsRange.MONTH) } returns flowOf(monthResult)
            every { statsRepository.stats(StatsRange.WEEK) } returns flowOf(weekResult)
            val viewModel = StatsViewModel(statsRepository)

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(StatsUiState.Loading(StatsRange.MONTH))
                assertThat(awaitItem()).isEqualTo(StatsUiState.Loaded(StatsRange.MONTH, monthResult))

                viewModel.onRangeSelected(StatsRange.WEEK)

                // The picker must never show month as chosen while week is being read.
                assertThat(awaitItem()).isEqualTo(StatsUiState.Loading(StatsRange.WEEK))
                assertThat(awaitItem()).isEqualTo(StatsUiState.Loaded(StatsRange.WEEK, weekResult))
                cancelAndIgnoreRemainingEvents()
            }
            verify(exactly = 1) { statsRepository.stats(StatsRange.WEEK) }
        }

    @Test
    fun `selecting a range with no listens shows Empty for that range`() = runTest(mainDispatcherRule.dispatcher) {
        every { statsRepository.stats(StatsRange.MONTH) } returns flowOf(monthResult)
        every { statsRepository.stats(StatsRange.YEAR) } returns flowOf(StatsResult.Empty)
        val viewModel = StatsViewModel(statsRepository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(StatsUiState.Loading(StatsRange.MONTH))
            assertThat(awaitItem()).isEqualTo(StatsUiState.Loaded(StatsRange.MONTH, monthResult))

            viewModel.onRangeSelected(StatsRange.YEAR)

            assertThat(awaitItem()).isEqualTo(StatsUiState.Loading(StatsRange.YEAR))
            assertThat(awaitItem()).isEqualTo(StatsUiState.Empty(StatsRange.YEAR))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `selecting the range that is already selected changes nothing and queries nothing new`() =
        runTest(mainDispatcherRule.dispatcher) {
            every { statsRepository.stats(StatsRange.MONTH) } returns flowOf(monthResult)
            val viewModel = StatsViewModel(statsRepository)

            viewModel.uiState.test {
                assertThat(awaitItem()).isEqualTo(StatsUiState.Loading(StatsRange.MONTH))
                assertThat(awaitItem()).isEqualTo(StatsUiState.Loaded(StatsRange.MONTH, monthResult))

                viewModel.onRangeSelected(StatsRange.MONTH)

                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
            verify(exactly = 1) { statsRepository.stats(StatsRange.MONTH) }
        }

    @Test
    fun `an answer from the range that was left is ignored after switching`() = runTest(mainDispatcherRule.dispatcher) {
        // Week is still loading when the user goes back to month: a late week answer must never replace month.
        val weekSource = MutableSharedFlow<StatsResult>()
        every { statsRepository.stats(StatsRange.MONTH) } returns flowOf(monthResult)
        every { statsRepository.stats(StatsRange.WEEK) } returns weekSource
        val viewModel = StatsViewModel(statsRepository)

        viewModel.uiState.test {
            assertThat(awaitItem()).isEqualTo(StatsUiState.Loading(StatsRange.MONTH))
            assertThat(awaitItem()).isEqualTo(StatsUiState.Loaded(StatsRange.MONTH, monthResult))

            viewModel.onRangeSelected(StatsRange.WEEK)
            assertThat(awaitItem()).isEqualTo(StatsUiState.Loading(StatsRange.WEEK))
            advanceUntilIdle()

            viewModel.onRangeSelected(StatsRange.MONTH)
            assertThat(awaitItem()).isEqualTo(StatsUiState.Loading(StatsRange.MONTH))
            assertThat(awaitItem()).isEqualTo(StatsUiState.Loaded(StatsRange.MONTH, monthResult))

            weekSource.emit(weekResult)
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
