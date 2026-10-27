package com.fadhli.sonata.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.library.DEFAULT_MIN_DURATION_SECONDS
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.prefs.PreferencesRepository
import com.fadhli.sonata.playback.ReplayGainMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Drives [SettingsUiState] (i15-a, i52). The About rows come from [versionProvider], synchronously, so they are
 * already there on the first state. The track count follows [MediaLibraryRepository.tracks] live (its
 * ContentObserver re-emits on MediaStore changes); until the library answers it is null, the loading
 * placeholder, not 0. The listened-plays count follows [ListenRepository.listenedCount] the same way.
 *
 * The two library filter rows (i50-b) follow the saved minimum length and excluded folders, so a value chosen
 * in a sheet or on the Excluded folders screen shows up here as soon as the store has it.
 *
 * The Audio section's volume normalization row (i49-b) follows [PreferencesRepository.replayGainMode]. It shows
 * TRACK (the default) until the store answers, never a blank; a choice in its sheet is saved through
 * [onVolumeNormalizationSelected] and shows up when the store emits it.
 */
class SettingsViewModel(
    mediaLibraryRepository: MediaLibraryRepository,
    versionProvider: VersionProvider,
    listenRepository: ListenRepository,
    private val preferencesRepository: PreferencesRepository,
    equalizerAvailable: Boolean = false,
) : ViewModel() {

    private val version: AppVersion = versionProvider.appVersion()

    /** Saves the ReplayGain mode chosen in the volume normalization sheet (i49-b). */
    fun onVolumeNormalizationSelected(mode: ReplayGainMode) {
        viewModelScope.launch { preferencesRepository.setReplayGainMode(mode) }
    }

    /**
     * Flips the headset auto-play preference (i51-b): writes the opposite of the stored value.
     * STUB (i51-b tests-first): no-op until the implementer reads the stored value and writes its opposite.
     */
    fun onHeadsetAutoPlayToggled() {
        // TODO(i51-b): read preferencesRepository.autoPlayOnHeadset.first(), then setAutoPlayOnHeadset(!current).
    }

    /** Saves the minimum track length (seconds, 0 = off) chosen in the minimum-length sheet. */
    fun onMinDurationSelected(seconds: Int) {
        viewModelScope.launch { preferencesRepository.setMinDurationSeconds(seconds) }
    }

    private val trackCount: Flow<Int?> = mediaLibraryRepository.tracks()
        .map<_, Int?> { tracks -> tracks.size }
        .onStart { emit(null) }

    private val listenedCount: Flow<Int?> = listenRepository.listenedCount()
        .map<_, Int?> { count -> count }
        .onStart { emit(null) }

    val uiState: StateFlow<SettingsUiState> = combine(
        trackCount,
        listenedCount,
        preferencesRepository.minDurationSeconds,
        preferencesRepository.excludedFolders,
        preferencesRepository.replayGainMode,
    ) { tracks, listened, minDuration, excluded, replayGain ->
        SettingsUiState(
            sections = buildSettingsSections(
                version = version,
                trackCount = tracks,
                listenedCount = listened,
                equalizerAvailable = equalizerAvailable,
                minDurationSeconds = minDuration,
                excludedFolderCount = excluded.size,
                replayGainMode = replayGain,
            ),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(
            sections = buildSettingsSections(
                version,
                trackCount = null,
                listenedCount = null,
                equalizerAvailable = equalizerAvailable,
                minDurationSeconds = DEFAULT_MIN_DURATION_SECONDS,
                excludedFolderCount = 0,
                replayGainMode = ReplayGainMode.TRACK,
            ),
        ),
    )

    class Factory(
        private val mediaLibraryRepository: MediaLibraryRepository,
        private val versionProvider: VersionProvider,
        private val listenRepository: ListenRepository,
        private val preferencesRepository: PreferencesRepository,
        private val equalizerAvailable: Boolean = false,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return SettingsViewModel(
                mediaLibraryRepository,
                versionProvider,
                listenRepository,
                preferencesRepository,
                equalizerAvailable,
            ) as T
        }
    }
}
