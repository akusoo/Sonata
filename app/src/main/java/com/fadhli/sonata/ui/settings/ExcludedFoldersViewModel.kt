package com.fadhli.sonata.ui.settings

import androidx.lifecycle.ViewModel
import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.prefs.PreferencesRepository
import kotlinx.coroutines.flow.StateFlow

/*
 * i50-b CONTRACT STUB. The types below are the contract the tests in ExcludedFoldersViewModelTest pin.
 * The ViewModel members throw until the implementer fills them in. Adjust freely as long as the tests hold.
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
 */
class ExcludedFoldersViewModel(
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    /** i50-b CONTRACT STUB. */
    val uiState: StateFlow<ExcludedFoldersUiState>
        get() = TODO("i50-b: not implemented yet")

    /** i50-b CONTRACT STUB: [excluded] is the checkbox's new state for [folder]. Add when true, remove when false. */
    fun onFolderExcludedChange(folder: String, excluded: Boolean): Unit = TODO("i50-b: not implemented yet")
}
