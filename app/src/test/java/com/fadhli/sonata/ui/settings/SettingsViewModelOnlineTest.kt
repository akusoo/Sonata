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
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import com.fadhli.sonata.data.prefs.ThemeMode

/**
 * [SettingsViewModel]'s Online sources actions (i116-b): the one-time explainer before the first turn-on, the switch
 * going off at once, Wi-Fi only (disabled while the switch is off) and "Clear online data" calling
 * [OnlineArtRepository.clearOnlineData].
 *
 * CONTRACT (stubs in SettingsViewModel.kt): onOnlineSourcesToggled, onOnlineExplainerConfirmed (the explainer's
 * "Turn on"), onOnlineExplainerDismissed (its "Cancel"), onOnlineWifiOnlyToggled, onClearOnlineDataConfirmed, and
 * SettingsUiState.onlineExplainerShowing.
 */
class SettingsViewModelOnlineTest {

    // viewModelScope.launch runs on Dispatchers.Main, routed through the test scheduler (see MainDispatcherRule).
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val versionProvider = VersionProvider { AppVersion(appName = "Sonata", versionName = "0.2.31", versionCode = 131L) }

    private val libraryRepository = mockk<MediaLibraryRepository> {
        every { tracks() } returns flowOf(emptyList())
    }
    private val listenRepository = mockk<ListenRepository> {
        every { listenedCount() } returns flowOf(0)
    }

    /** The three Online sources preferences, written through by the setters as DataStore would. */
    private val onlineSources = MutableStateFlow(false)
    private val onlineWifi = MutableStateFlow(true)
    private val onlineExplainer = MutableStateFlow(false)

    private val preferences: PreferencesRepository = mockk {
        every { minDurationSeconds } returns MutableStateFlow(DEFAULT_MIN_DURATION_SECONDS)
        every { excludedFolders } returns MutableStateFlow(emptySet())
        every { replayGainMode } returns MutableStateFlow(ReplayGainMode.TRACK)
        every { autoPlayOnHeadset } returns MutableStateFlow(false)
        every { smartShuffleSimilarity } returns MutableStateFlow(SmartShuffleSimilarity.BALANCED)
        every { themeMode } returns MutableStateFlow(ThemeMode.LIGHT)
        every { onlineSourcesEnabled } returns onlineSources
        every { onlineWifiOnly } returns onlineWifi
        every { onlineExplainerShown } returns onlineExplainer
        coEvery { setOnlineSourcesEnabled(any()) } answers { onlineSources.value = firstArg() }
        coEvery { setOnlineWifiOnly(any()) } answers { onlineWifi.value = firstArg() }
        coEvery { setOnlineExplainerShown(any()) } answers { onlineExplainer.value = firstArg() }
    }

    private val onlineArtRepository = mockk<OnlineArtRepository> {
        coEvery { clearOnlineData() } just Runs
    }

    private fun viewModel() = SettingsViewModel(
        libraryRepository,
        versionProvider,
        listenRepository,
        preferences,
        onlineArtRepository = onlineArtRepository,
    )

    /** The Online section's rows; a missing section fails as an assertion, not a NoSuchElementException. */
    private fun onlineRowsOf(state: SettingsUiState): List<SettingsRow> {
        val section = state.sections.firstOrNull { it.title == SettingsSectionTitle.ONLINE }
        assertWithMessage("Online section").that(section).isNotNull()
        return section!!.rows
    }

    @Test
    fun freshInstall_switchIsOff_wifiOnlyIsOn_andNoExplainerIsShowing() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel()
        viewModel.uiState.test {
            advanceUntilIdle()
            val state = expectMostRecentItem()
            assertThat(onlineRowsOf(state)).containsExactly(
                SettingsRow.OnlineSources(false),
                SettingsRow.OnlineWifiOnly(wifiOnly = true, rowEnabled = false),
                SettingsRow.ClearOnlineData,
            ).inOrder()
            assertThat(state.onlineExplainerShowing).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- The explainer before the first turn-on ---

    @Test
    fun firstTurnOn_asksForTheExplainerFirst_andTheSwitchStaysOff() = runTest(mainDispatcherRule.dispatcher) {
        // explainerShown false (the default): turning the switch on opens the explainer, nothing is switched yet.
        val viewModel = viewModel()
        viewModel.uiState.test {
            advanceUntilIdle()
            viewModel.onOnlineSourcesToggled()
            advanceUntilIdle()
            val state = expectMostRecentItem()
            assertThat(state.onlineExplainerShowing).isTrue()
            assertThat(onlineRowsOf(state)).contains(SettingsRow.OnlineSources(false))
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 0) { preferences.setOnlineSourcesEnabled(any()) }
        coVerify(exactly = 0) { preferences.setOnlineExplainerShown(any()) }
    }

    @Test
    fun explainerCancel_leavesTheSwitchOff_andTheFlagUnset() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel()
        viewModel.uiState.test {
            advanceUntilIdle()
            viewModel.onOnlineSourcesToggled()
            advanceUntilIdle()
            viewModel.onOnlineExplainerDismissed()
            advanceUntilIdle()
            val state = expectMostRecentItem()
            assertThat(state.onlineExplainerShowing).isFalse()
            assertThat(onlineRowsOf(state)).contains(SettingsRow.OnlineSources(false))
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 0) { preferences.setOnlineSourcesEnabled(any()) }
        coVerify(exactly = 0) { preferences.setOnlineExplainerShown(any()) }
        assertThat(onlineExplainer.value).isFalse()
        assertThat(onlineSources.value).isFalse()
    }

    @Test
    fun explainerTurnOn_setsTheFlag_turnsTheSwitchOn_andHidesTheExplainer() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel()
        viewModel.uiState.test {
            advanceUntilIdle()
            viewModel.onOnlineSourcesToggled()
            advanceUntilIdle()
            viewModel.onOnlineExplainerConfirmed()
            advanceUntilIdle()
            val state = expectMostRecentItem()
            assertThat(state.onlineExplainerShowing).isFalse()
            assertThat(onlineRowsOf(state)).contains(SettingsRow.OnlineSources(true))
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 1) { preferences.setOnlineExplainerShown(true) }
        coVerify(exactly = 1) { preferences.setOnlineSourcesEnabled(true) }
    }

    @Test
    fun afterTurnOn_laterTogglesDoNotShowTheExplainerAgain() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel()
        viewModel.uiState.test {
            advanceUntilIdle()
            viewModel.onOnlineSourcesToggled()
            advanceUntilIdle()
            viewModel.onOnlineExplainerConfirmed()
            advanceUntilIdle()

            viewModel.onOnlineSourcesToggled() // off
            advanceUntilIdle()
            val off = expectMostRecentItem()
            assertWithMessage("off, no explainer").that(off.onlineExplainerShowing).isFalse()
            assertThat(onlineRowsOf(off)).contains(SettingsRow.OnlineSources(false))

            viewModel.onOnlineSourcesToggled() // on again: straight on, no explainer
            advanceUntilIdle()
            val state = expectMostRecentItem()
            assertWithMessage("on again, no explainer").that(state.onlineExplainerShowing).isFalse()
            assertThat(onlineRowsOf(state)).contains(SettingsRow.OnlineSources(true))
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 1) { preferences.setOnlineExplainerShown(any()) }
    }

    @Test
    fun explainerAlreadyShown_turningOn_switchesOnAtOnce_withoutAsking() = runTest(mainDispatcherRule.dispatcher) {
        onlineExplainer.value = true
        val viewModel = viewModel()
        viewModel.uiState.test {
            advanceUntilIdle()
            viewModel.onOnlineSourcesToggled()
            advanceUntilIdle()
            val state = expectMostRecentItem()
            assertThat(state.onlineExplainerShowing).isFalse()
            assertThat(onlineRowsOf(state)).contains(SettingsRow.OnlineSources(true))
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 1) { preferences.setOnlineSourcesEnabled(true) }
        coVerify(exactly = 0) { preferences.setOnlineExplainerShown(any()) }
    }

    @Test
    fun turningOff_stopsAtOnce_withoutTheExplainer_andDeletesNothing() = runTest(mainDispatcherRule.dispatcher) {
        onlineSources.value = true
        onlineExplainer.value = true
        val viewModel = viewModel()
        viewModel.uiState.test {
            advanceUntilIdle()
            viewModel.onOnlineSourcesToggled()
            advanceUntilIdle()
            val state = expectMostRecentItem()
            assertThat(state.onlineExplainerShowing).isFalse()
            assertThat(onlineRowsOf(state)).contains(SettingsRow.OnlineSources(false))
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 1) { preferences.setOnlineSourcesEnabled(false) }
        // Turning off is not "clear": the cached art and the rows stay (i116-a's rule).
        coVerify(exactly = 0) { onlineArtRepository.clearOnlineData() }
    }

    // --- Wi-Fi only ---

    @Test
    fun wifiOnly_isIgnoredWhileOnlineSourcesIsOff() = runTest(mainDispatcherRule.dispatcher) {
        // The row is disabled (greyed out) while the switch is off, so a tap must not write the preference.
        val viewModel = viewModel()
        viewModel.uiState.test {
            advanceUntilIdle()
            viewModel.onOnlineWifiOnlyToggled()
            advanceUntilIdle()
            val state = expectMostRecentItem()
            assertThat(onlineRowsOf(state)).contains(SettingsRow.OnlineWifiOnly(wifiOnly = true, rowEnabled = false))
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 0) { preferences.setOnlineWifiOnly(any()) }
    }

    @Test
    fun wifiOnly_togglesTheSavedValue_whileOnlineSourcesIsOn() = runTest(mainDispatcherRule.dispatcher) {
        onlineSources.value = true
        onlineExplainer.value = true
        val viewModel = viewModel()
        viewModel.uiState.test {
            advanceUntilIdle()
            viewModel.onOnlineWifiOnlyToggled()
            advanceUntilIdle()
            val state = expectMostRecentItem()
            assertThat(onlineRowsOf(state)).contains(SettingsRow.OnlineWifiOnly(wifiOnly = false, rowEnabled = true))
            cancelAndIgnoreRemainingEvents()
        }
        coVerify(exactly = 1) { preferences.setOnlineWifiOnly(false) }
    }

    // --- Clear online data ---

    @Test
    fun clearOnlineData_callsTheRepository_whileTheSwitchIsOff() = runTest(mainDispatcherRule.dispatcher) {
        // Always enabled: the confirmation's confirm clears even when the switch is off.
        val viewModel = viewModel()
        viewModel.onClearOnlineDataConfirmed()
        advanceUntilIdle()
        coVerify(exactly = 1) { onlineArtRepository.clearOnlineData() }
    }

    @Test
    fun clearOnlineData_callsTheRepository_whileTheSwitchIsOn() = runTest(mainDispatcherRule.dispatcher) {
        onlineSources.value = true
        onlineExplainer.value = true
        val viewModel = viewModel()
        viewModel.onClearOnlineDataConfirmed()
        advanceUntilIdle()
        coVerify(exactly = 1) { onlineArtRepository.clearOnlineData() }
    }
}
