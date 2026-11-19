package com.fadhli.sonata.ui.settings

import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.library.DEFAULT_MIN_DURATION_SECONDS
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.online.OnlineArtRepository
import com.fadhli.sonata.data.prefs.PreferencesRepository
import com.fadhli.sonata.playback.ReplayGainMode
import com.fadhli.sonata.playback.SmartShuffleSimilarity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import com.fadhli.sonata.data.prefs.ThemeMode

/**
 * The one-shot that drives the "Clear online data" snackbar (i116-b): it is emitted once, and only after
 * [OnlineArtRepository.clearOnlineData] has finished, so the snackbar never reports a clear still in progress.
 */
class SettingsViewModelOnlineClearedTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val versionProvider = VersionProvider { AppVersion(appName = "Sonata", versionName = "0.2.31", versionCode = 131L) }

    private val libraryRepository = mockk<MediaLibraryRepository> {
        every { tracks() } returns flowOf(emptyList())
    }
    private val listenRepository = mockk<ListenRepository> {
        every { listenedCount() } returns flowOf(0)
    }
    private val preferences: PreferencesRepository = mockk {
        every { minDurationSeconds } returns MutableStateFlow(DEFAULT_MIN_DURATION_SECONDS)
        every { excludedFolders } returns MutableStateFlow(emptySet())
        every { replayGainMode } returns MutableStateFlow(ReplayGainMode.TRACK)
        every { autoPlayOnHeadset } returns MutableStateFlow(false)
        every { smartShuffleSimilarity } returns MutableStateFlow(SmartShuffleSimilarity.BALANCED)
        every { themeMode } returns MutableStateFlow(ThemeMode.LIGHT)
        every { onlineSourcesEnabled } returns MutableStateFlow(false)
        every { onlineWifiOnly } returns MutableStateFlow(true)
        every { onlineExplainerShown } returns MutableStateFlow(false)
    }

    @Test
    fun clearConfirmed_emitsOneClearedEvent_onlyAfterTheClearHasFinished() = runTest(mainDispatcherRule.dispatcher) {
        val finish = CompletableDeferred<Unit>()
        val repository = mockk<OnlineArtRepository> {
            coEvery { clearOnlineData() } coAnswers { finish.await() }
        }
        val viewModel = SettingsViewModel(
            libraryRepository,
            versionProvider,
            listenRepository,
            preferences,
            onlineArtRepository = repository,
        )

        viewModel.onlineDataCleared.test {
            viewModel.onClearOnlineDataConfirmed()
            advanceUntilIdle()
            // The clear is still running: no snackbar yet.
            expectNoEvents()

            finish.complete(Unit)
            advanceUntilIdle()
            awaitItem()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 1) { repository.clearOnlineData() }
    }
}
