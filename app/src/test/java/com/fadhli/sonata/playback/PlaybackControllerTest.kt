package com.fadhli.sonata.playback

import android.content.Context
import com.fadhli.sonata.data.prefs.PreferencesRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * [PlaybackController]'s actual `connect()`/`release()` binding to a real,
 * running `PlaybackService` needs Android's real service-binding machinery
 * (`MediaController.Builder(...).buildAsync()`) and so needs a real device
 * or emulator to verify — not covered here, see the class kdoc. This covers
 * what *is* plain-JVM-testable without that machinery: a controller that
 * hasn't connected yet (or has never been asked to) exposes a well-defined
 * "disconnected" [PlaybackUiState] rather than an undefined/crashing one —
 * the guarantee ViewModels created before connection completes rely on —
 * and that every transport method genuinely no-ops rather than throwing in
 * that state, a contract the class kdoc claims but which needs its own
 * assertion, not just inspection.
 */
class PlaybackControllerTest {

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun newDisconnectedController() = PlaybackController(
        context = mockk<Context>(relaxed = true),
        preferencesRepository = mockk<PreferencesRepository>(relaxed = true),
        scope = CoroutineScope(UnconfinedTestDispatcher()),
    )

    @Test
    fun `state starts at DISCONNECTED before connect() is called`() {
        val controller = newDisconnectedController()

        assertThat(controller.state.value).isEqualTo(PlaybackUiState.DISCONNECTED)
        assertThat(controller.state.value.isConnected).isFalse()
    }

    @Test
    fun `transport methods no-op safely before connect() is called`() {
        val controller = newDisconnectedController()

        // None of these should throw, and none should change state away
        // from DISCONNECTED — every one of them null-safely no-ops on a
        // null `controller` field until connect() actually binds.
        controller.play()
        controller.pause()
        controller.togglePlayPause()
        controller.seekTo(1_000L)
        controller.playQueue(emptyList())
        controller.setShuffleModeEnabled(true)
        controller.toggleShuffle()
        controller.cycleRepeatMode()
        controller.skipToNext()
        controller.skipToPrevious()
        controller.moveQueueItem(0, 1)
        controller.removeFromQueue(0)
        controller.skipToQueueItem(0)
        // playNext needs a Track; build a fake one for this test
        val fakeTrack = com.fadhli.sonata.data.model.Track(
            id = 1L,
            title = "Test Track",
            artist = "Test Artist",
            artistId = 1L,
            album = "Test Album",
            albumId = 1L,
            durationMs = 180_000L,
            trackNumber = null,
            dateAddedSeconds = 0L,
            contentUri = mockk<android.net.Uri>(relaxed = true),
            albumArtUri = mockk<android.net.Uri>(relaxed = true),
        )
        controller.playNext(fakeTrack)
        controller.persistStateNow()

        assertThat(controller.state.value).isEqualTo(PlaybackUiState.DISCONNECTED)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `restoreLastPlayedState no-ops safely before connect() is called`() = runTest {
        val controller = newDisconnectedController()

        controller.restoreLastPlayedState(emptyList())

        assertThat(controller.state.value).isEqualTo(PlaybackUiState.DISCONNECTED)
    }
}
