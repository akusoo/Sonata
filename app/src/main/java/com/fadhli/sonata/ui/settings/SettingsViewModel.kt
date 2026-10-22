package com.fadhli.sonata.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.library.MediaLibraryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/**
 * Drives [SettingsUiState] (i15-a). The About rows come from [versionProvider], synchronously, so they are
 * already there on the first state. The track count follows [MediaLibraryRepository.tracks] live (its
 * ContentObserver re-emits on MediaStore changes); until the library answers it is null, the loading
 * placeholder, not 0.
 */
class SettingsViewModel(
    mediaLibraryRepository: MediaLibraryRepository,
    versionProvider: VersionProvider,
    equalizerAvailable: Boolean = false,
) : ViewModel() {

    private val version: AppVersion = versionProvider.appVersion()

    val uiState: StateFlow<SettingsUiState> = mediaLibraryRepository.tracks()
        .map<_, Int?> { tracks -> tracks.size }
        .onStart { emit(null) }
        .map { count ->
            SettingsUiState(sections = buildSettingsSections(version, count, equalizerAvailable))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsUiState(
                sections = buildSettingsSections(version, trackCount = null, equalizerAvailable = equalizerAvailable),
            ),
        )

    class Factory(
        private val mediaLibraryRepository: MediaLibraryRepository,
        private val versionProvider: VersionProvider,
        private val equalizerAvailable: Boolean = false,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return SettingsViewModel(mediaLibraryRepository, versionProvider, equalizerAvailable) as T
        }
    }
}
