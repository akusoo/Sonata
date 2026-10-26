package com.fadhli.sonata.ui.detail

import com.fadhli.sonata.data.model.Folder
import com.fadhli.sonata.data.model.Track

/**
 * State of the Folder detail screen (i54-b): loading, loaded (the folder row, the songs directly in it and the
 * favorited ids), or not found when no folder has the route's id any more (the screen then backs out).
 */
sealed interface FolderDetailUiState {

    /** Loading state, before the first emission from the repository. */
    data object Loading : FolderDetailUiState

    /** No folder has the requested id. */
    data object NotFound : FolderDetailUiState

    /** Loaded state with the folder, its direct tracks (in `tracksForFolder` order) and the favorited track ids. */
    data class Loaded(
        val folder: Folder,
        val tracks: List<Track>,
        val favoriteTrackIds: Set<Long>,
    ) : FolderDetailUiState
}
