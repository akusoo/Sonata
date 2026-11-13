package com.fadhli.sonata.ui.detail

import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Track

/**
 * State of the Album Detail screen. Distinguishes between the initial loading state,
 * loaded state with the album and its tracks, and the not-found state.
 */
sealed interface AlbumDetailUiState {

    /** Loading state, before the first emission from the repository. */
    data object Loading : AlbumDetailUiState

    /** Album was not found in the repository. */
    data object NotFound : AlbumDetailUiState

    /**
     * Loaded state with the album and its tracks. [coverActions] offers "more" with "change cover" and "remove
     * online cover" (i116-c); [coverPicker] is the change-cover sheet, null while it is closed.
     */
    data class Loaded(
        val album: Album,
        val tracks: List<Track>,
        val favoriteTrackIds: Set<Long>,
        val coverActions: Boolean = false,
        val coverPicker: CoverPickerState? = null,
    ) : AlbumDetailUiState
}

/**
 * The change-cover sheet (i116-c). [candidates] are the thumbnails that loaded so far, in rank order; [loading] is
 * true until every candidate has been tried. [pickFailed] is set when a tapped candidate could not be downloaded.
 */
data class CoverPickerState(
    val candidates: List<CoverCandidate> = emptyList(),
    val loading: Boolean = true,
    val pickFailed: Boolean = false,
)

/** One offered release: its release id and the halftone-ready image bytes (500 px front cover). */
data class CoverCandidate(val releaseId: String, val thumbnail: ByteArray)
