package com.fadhli.sonata.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.prefs.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/**
 * Drives [SettingsUiState] (i15-a, i52). The About rows come from [versionProvider], synchronously, so they are
 * already there on the first state. The track count follows [MediaLibraryRepository.tracks] live (its
 * ContentObserver re-emits on MediaStore changes); until the library answers it is null, the loading
 * placeholder, not 0. The listened-plays count follows [ListenRepository.listenedCount] the same way.
 */
class SettingsViewModel(
    mediaLibraryRepository: MediaLibraryRepository,
    versionProvider: VersionProvider,
    listenRepository: ListenRepository,
    // i50-b CONTRACT STUB: the minimum length and excluded folder settings. Not read by uiState yet.
    private val preferencesRepository: PreferencesRepository,
    equalizerAvailable: Boolean = false,
) : ViewModel() {

    private val version: AppVersion = versionProvider.appVersion()

    /** i50-b CONTRACT STUB: saves the minimum track length (seconds, 0 = off) chosen in the sheet. */
    fun onMinDurationSelected(seconds: Int): Unit = TODO("i50-b: not implemented yet")

    private val trackCount: Flow<Int?> = mediaLibraryRepository.tracks()
        .map<_, Int?> { tracks -> tracks.size }
        .onStart { emit(null) }

    private val listenedCount: Flow<Int?> = listenRepository.listenedCount()
        .map<_, Int?> { count -> count }
        .onStart { emit(null) }

    val uiState: StateFlow<SettingsUiState> = combine(trackCount, listenedCount) { tracks, listened ->
        SettingsUiState(
            sections = buildSettingsSections(version, tracks, listened, equalizerAvailable),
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
