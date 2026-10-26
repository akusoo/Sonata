package com.fadhli.sonata.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.prefs.PreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/*
 * i50-b: the Excluded folders screen's state. The folder rows are derived from the unfiltered library, so a folder
 * stays listed (and can be un-excluded) even while the filter hides its tracks.
 */

/**
 * One folder row on the Excluded folders screen.
 *
 * @property folder folder key (see `Track.folder`), "" for the storage root.
 * @property songCount tracks in this folder in the unfiltered library; 0 for a saved exclusion whose tracks are gone.
 * @property isExcluded whether the folder is in the saved excluded set (the checkbox state).
 * @property canExclude false for the storage root: a blank exclusion is ignored (i50-a), so the row is shown
 *   with its count but its checkbox does nothing.
 */
data class ExcludedFolderRow(
    val folder: String,
    val songCount: Int,
    val isExcluded: Boolean,
    val canExclude: Boolean,
)

/** What the Excluded folders screen draws. */
sealed interface ExcludedFoldersUiState {
    /** The unfiltered library has not answered yet. */
    data object Loading : ExcludedFoldersUiState

    /** Rows sorted by [ExcludedFolderRow.folder]. An empty list is the empty library (no crash, an empty-state line). */
    data class Loaded(val folders: List<ExcludedFolderRow>) : ExcludedFoldersUiState
}

/**
 * Drives [ExcludedFoldersUiState] (i50-b). Folders come from [MediaLibraryRepository.allTracks] (unfiltered),
 * grouped by `Track.folder`, plus any saved excluded folder with no tracks left (count 0). Toggling saves at once
 * through [PreferencesRepository.addExcludedFolder] / [PreferencesRepository.removeExcludedFolder].
 *
 * The grouping is a cheap pass over the already-loaded list and runs on the view model's scope, so there is no
 * `flowOn` and no dispatcher parameter here (see docs/CONVENTIONS.md, which only asks for one when `flowOn` is used).
 */
class ExcludedFoldersViewModel(
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    val uiState: StateFlow<ExcludedFoldersUiState> = combine(
        mediaLibraryRepository.allTracks(),
        preferencesRepository.excludedFolders,
    ) { tracks, excluded ->
        ExcludedFoldersUiState.Loaded(folderRows(tracks.groupingBy { it.folder }.eachCount(), excluded))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExcludedFoldersUiState.Loading,
    )

    /** [excluded] is the checkbox's new state for [folder]: add when true, remove when false. The storage root is ignored. */
    fun onFolderExcludedChange(folder: String, excluded: Boolean) {
        if (folder.isBlank()) return
        viewModelScope.launch {
            if (excluded) {
                preferencesRepository.addExcludedFolder(folder)
            } else {
                preferencesRepository.removeExcludedFolder(folder)
            }
        }
    }

    class Factory(
        private val mediaLibraryRepository: MediaLibraryRepository,
        private val preferencesRepository: PreferencesRepository,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return ExcludedFoldersViewModel(mediaLibraryRepository, preferencesRepository) as T
        }
    }
}

/**
 * The screen rows from the song count per folder and the saved exclusions, sorted by path. A saved exclusion with no
 * songs left is still a row (count 0) so it can be un-excluded. Pure, so it is easy to read against the spec.
 */
internal fun folderRows(songCounts: Map<String, Int>, excluded: Set<String>): List<ExcludedFolderRow> {
    val folders = songCounts.keys + excluded
    return folders
        .sorted()
        .map { folder ->
            ExcludedFolderRow(
                folder = folder,
                songCount = songCounts[folder] ?: 0,
                isExcluded = folder in excluded,
                canExclude = folder.isNotBlank(),
            )
        }
}
