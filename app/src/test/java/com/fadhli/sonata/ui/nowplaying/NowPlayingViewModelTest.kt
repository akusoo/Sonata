package com.fadhli.sonata.ui.nowplaying

import android.net.Uri
import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.favorites.FavoriteRepository
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.playback.PlaybackController
import com.fadhli.sonata.playback.PlaybackUiState
import com.fadhli.sonata.playback.QueueItem
import com.google.common.truth.Truth.assertThat
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * [NowPlayingViewModel] combines [PlaybackController.state] with the current
 * track's favorite status from [FavoriteRepository]. These tests lock the
 * wiring: favorite status flows reactively switch keyed on the current track,
 * and [onToggleFavoriteClick] calls [FavoriteRepository.toggleFavorite] with
 * the right track ID.
 */
class NowPlayingViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val controllerState = MutableStateFlow(PlaybackUiState.DISCONNECTED)
    private val controller = mockk<PlaybackController>(relaxed = true) {
        every { state } returns controllerState
    }
    private val favoriteRepository = mockk<FavoriteRepository>(relaxed = true)

    private val libraryTracks = listOf<Track>(mockk(relaxed = true), mockk(relaxed = true))
    private val libraryRepository = mockk<MediaLibraryRepository> {
        every { tracks() } returns flowOf(libraryTracks)
    }

    // Built in @Before, after MainDispatcherRule has installed the test dispatcher: as a field
    // initializer it ran first, so viewModelScope bound to whatever Dispatchers.Main was
    // before the rule (order-dependent once a Robolectric test had run in the same JVM).
    private lateinit var viewModel: NowPlayingViewModel

    @Before
    fun setUp() {
        viewModel = NowPlayingViewModel(controller, favoriteRepository, libraryRepository)
    }

    // --- Transport intent forwarding ---

    @Test
    fun `onPlayPauseClick calls togglePlayPause`() {
        viewModel.onPlayPauseClick()
        verify(exactly = 1) { controller.togglePlayPause() }
    }

    @Test
    fun `onSkipNextClick calls skipToNext`() {
        viewModel.onSkipNextClick()
        verify(exactly = 1) { controller.skipToNext() }
    }

    @Test
    fun `onSkipPreviousClick calls skipToPrevious`() {
        viewModel.onSkipPreviousClick()
        verify(exactly = 1) { controller.skipToPrevious() }
    }

    @Test
    fun `onSeek calls seekTo with the given position`() {
        viewModel.onSeek(42_000L)
        verify(exactly = 1) { controller.seekTo(42_000L) }
    }

    @Test
    fun `onShuffleClick with shuffle off hands the whole library to toggleShuffle`() {
        controllerState.value = PlaybackUiState(isConnected = true, shuffleModeEnabled = false)
        viewModel.onShuffleClick()
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()
        verify(exactly = 1) { controller.toggleShuffle(libraryTracks) }
    }

    @Test
    fun `onShuffleClick with shuffle on turns it off without reading the library`() {
        controllerState.value = PlaybackUiState(isConnected = true, shuffleModeEnabled = true)
        viewModel.onShuffleClick()
        verify(exactly = 1) { controller.toggleShuffle(emptyList()) }
        verify(exactly = 0) { libraryRepository.tracks() }
    }

    @Test
    fun `onShuffleClick calls toggleShuffle`() {
        viewModel.onShuffleClick()
        mainDispatcherRule.dispatcher.scheduler.advanceUntilIdle()
        verify(exactly = 1) { controller.toggleShuffle(any()) }
    }

    @Test
    fun `onRepeatClick calls cycleRepeatMode`() {
        viewModel.onRepeatClick()
        verify(exactly = 1) { controller.cycleRepeatMode() }
    }

    // --- Favorite status reactivity ---

    @Test
    fun `uiState is false when no track is playing`() = runTest(mainDispatcherRule.dispatcher) {
        every { favoriteRepository.isFavorite(any()) } returns flowOf(false)

        viewModel.uiState.test {
            val state = awaitItem()
            assertThat(state.playback).isEqualTo(PlaybackUiState.DISCONNECTED)
            assertThat(state.isCurrentTrackFavorite).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState reflects favorite status when track plays`() = runTest(mainDispatcherRule.dispatcher) {
        val favoriteFlow = MutableStateFlow(true)
        every { favoriteRepository.isFavorite(1L) } returns favoriteFlow

        controllerState.value = PlaybackUiState(
            isConnected = true,
            currentTrack = QueueItem(
                trackId = 1L,
                title = "Test Track",
                artist = "Test Artist",
                album = "Test Album",
                artworkUri = null,
            ),
            isPlaying = true,
            currentPositionMs = 0,
            durationMs = 180000,
            shuffleModeEnabled = false,
            repeatMode = com.fadhli.sonata.playback.RepeatMode.OFF,
        )

        viewModel.uiState.test {
            // Skip the initial Loading state if any
            var state = awaitItem()
            // If it's the disconnected state, skip it
            if (state.playback == PlaybackUiState.DISCONNECTED) {
                state = awaitItem()
            }
            assertThat(state.isCurrentTrackFavorite).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState switches favorite flow when current track changes`() = runTest(mainDispatcherRule.dispatcher) {
        val flow1 = MutableStateFlow(true)
        val flow2 = MutableStateFlow(false)
        every { favoriteRepository.isFavorite(1L) } returns flow1
        every { favoriteRepository.isFavorite(2L) } returns flow2

        // Start with track 1 (favorited)
        controllerState.value = PlaybackUiState(
            isConnected = true,
            currentTrack = QueueItem(
                trackId = 1L,
                title = "Track 1",
                artist = "Artist",
                album = "Album",
                artworkUri = null,
            ),
            isPlaying = true,
            currentPositionMs = 0,
            durationMs = 180000,
            shuffleModeEnabled = false,
            repeatMode = com.fadhli.sonata.playback.RepeatMode.OFF,
        )

        viewModel.uiState.test {
            var state = awaitItem()
            // Skip initial disconnected state if present
            if (state.playback == PlaybackUiState.DISCONNECTED) {
                state = awaitItem()
            }
            assertThat(state.isCurrentTrackFavorite).isTrue()

            // Switch to track 2 (not favorited)
            controllerState.value = PlaybackUiState(
                isConnected = true,
                currentTrack = QueueItem(
                    trackId = 2L,
                    title = "Track 2",
                    artist = "Artist",
                    album = "Album",
                    artworkUri = null,
                ),
                isPlaying = true,
                currentPositionMs = 0,
                durationMs = 200000,
                shuffleModeEnabled = false,
                repeatMode = com.fadhli.sonata.playback.RepeatMode.OFF,
            )

            state = awaitItem()
            assertThat(state.isCurrentTrackFavorite).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- onToggleFavoriteClick ---

    @Test
    fun `onToggleFavoriteClick calls toggleFavorite with current track id`() = runTest(mainDispatcherRule.dispatcher) {
        every { favoriteRepository.isFavorite(5L) } returns flowOf(false)

        val trackItem = QueueItem(
            trackId = 5L,
            title = "Test Track",
            artist = "Artist",
            album = "Album",
            artworkUri = null,
        )

        controllerState.value = PlaybackUiState(
            isConnected = true,
            currentTrack = trackItem,
            isPlaying = true,
            currentPositionMs = 0,
            durationMs = 180000,
            shuffleModeEnabled = false,
            repeatMode = com.fadhli.sonata.playback.RepeatMode.OFF,
        )

        // Wait until uiState carries the track; a bare awaitItem() raced the
        // second emission and left it unconsumed (Turbine fails on that).
        viewModel.uiState.test {
            var state = awaitItem()
            while (state.playback.currentTrack == null) state = awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        // Now call onToggleFavoriteClick - it should read from uiState.value
        viewModel.onToggleFavoriteClick()

        // viewModelScope.launch is queued on the test dispatcher; run it.
        testScheduler.advanceUntilIdle()
        coVerify { favoriteRepository.toggleFavorite(5L) }
    }

    @Test
    fun `onToggleFavoriteClick is a no-op when no track is playing`() = runTest(mainDispatcherRule.dispatcher) {
        every { favoriteRepository.isFavorite(any()) } returns flowOf(false)

        viewModel.onToggleFavoriteClick()

        testScheduler.advanceUntilIdle()
        coVerify(exactly = 0) { favoriteRepository.toggleFavorite(any()) }
    }
}
