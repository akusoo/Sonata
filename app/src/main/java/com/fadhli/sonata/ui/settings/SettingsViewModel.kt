package com.fadhli.sonata.ui.settings

import androidx.lifecycle.ViewModel
import com.fadhli.sonata.data.library.MediaLibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * CONTRACT STUB (i15-a): the public shape the tests drive. Real behavior (combining the version provider with
 * MediaLibraryRepository.tracks(), starting in the loading placeholder) is not written yet.
 */
class SettingsViewModel(
    mediaLibraryRepository: MediaLibraryRepository,
    versionProvider: VersionProvider,
) : ViewModel() {
    val uiState: StateFlow<SettingsUiState> = MutableStateFlow(SettingsUiState(sections = emptyList())).asStateFlow()
}
