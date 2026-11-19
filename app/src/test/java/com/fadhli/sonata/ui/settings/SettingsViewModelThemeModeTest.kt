package com.fadhli.sonata.ui.settings

import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.online.OnlineArtRepository
import com.fadhli.sonata.data.prefs.PreferencesRepository
import com.fadhli.sonata.data.prefs.ThemeMode
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * [SettingsViewModel.onThemeModeSelected] (i125-b): choosing a Theme in Settings > Appearance saves that exact
 * mode through [PreferencesRepository.setThemeMode]. The screen's Theme row and the live theme follow the stored
 * value, so the write is the only thing this VM owns for the choice.
 */
class SettingsViewModelThemeModeTest {

    // viewModelScope.launch in the write must run on the test scheduler (see MainDispatcherRule).
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val versionProvider = VersionProvider {
        AppVersion(appName = "Sonata", versionName = "0.2.31", versionCode = 131L)
    }

    /**
     * The VM's other collaborators are not under test here, so they are relaxed mocks; only the preference write is
     * verified.
     */
    private fun viewModel(preferences: PreferencesRepository): SettingsViewModel = SettingsViewModel(
        mediaLibraryRepository = mockk<MediaLibraryRepository>(relaxed = true),
        versionProvider = versionProvider,
        listenRepository = mockk<ListenRepository>(relaxed = true),
        preferencesRepository = preferences,
        onlineArtRepository = mockk<OnlineArtRepository>(relaxed = true),
    )

    @Test
    fun selectingLight_writesLight() = runTest(mainDispatcherRule.dispatcher) {
        val preferences = mockk<PreferencesRepository>(relaxed = true)

        viewModel(preferences).onThemeModeSelected(ThemeMode.LIGHT)
        advanceUntilIdle()

        coVerify(exactly = 1) { preferences.setThemeMode(ThemeMode.LIGHT) }
    }

    @Test
    fun selectingDark_writesDark() = runTest(mainDispatcherRule.dispatcher) {
        val preferences = mockk<PreferencesRepository>(relaxed = true)

        viewModel(preferences).onThemeModeSelected(ThemeMode.DARK)
        advanceUntilIdle()

        coVerify(exactly = 1) { preferences.setThemeMode(ThemeMode.DARK) }
    }

    @Test
    fun selectingSystem_writesSystem() = runTest(mainDispatcherRule.dispatcher) {
        val preferences = mockk<PreferencesRepository>(relaxed = true)

        viewModel(preferences).onThemeModeSelected(ThemeMode.SYSTEM)
        advanceUntilIdle()

        coVerify(exactly = 1) { preferences.setThemeMode(ThemeMode.SYSTEM) }
    }
}
