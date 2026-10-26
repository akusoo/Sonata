package com.fadhli.sonata.ui.playlist

import com.fadhli.sonata.data.m3u.ImportPreview

/**
 * State of the import dialogs on the Lists screen (i55-b). The import name is NOT in here: it is text-field input,
 * kept as snapshot state on [M3uViewModel.nameText] (see `docs/CONVENTIONS.md`).
 *
 */
sealed interface M3uUiState {

    /** No import dialog open. */
    data object Idle : M3uUiState

    /** A picked file is being read and matched. */
    data object Reading : M3uUiState

    /**
     * The preview dialog: "N songs found", "M not found", and the import / cancel buttons.
     * [preview] is the picked file's preview, with the name it had when it was read.
     */
    data class Preview(val preview: ImportPreview) : M3uUiState {

        /** The first 20 not-found lines, in file order (the list the "show" toggle reveals). */
        val notFoundShown: List<String>
            get() = preview.notFound.take(NOT_FOUND_SHOWN)

        /** How many not-found lines are past the first 20 ("+K more"); 0 when there are 20 or fewer. */
        val notFoundMore: Int
            get() = (preview.notFound.size - NOT_FOUND_SHOWN).coerceAtLeast(0)
    }

    /** N = 0: the dialog says "no songs from this file are on your phone" with "close". No import button. */
    data class NoSongs(val preview: ImportPreview) : M3uUiState

    /**
     * A playlist already has the name. [preview] carries the typed name (trimmed) and the existing playlist's id
     * in `existingPlaylistId`, which replace needs.
     */
    data class NameConflict(val preview: ImportPreview) : M3uUiState
}

/** How many not-found lines the preview dialog lists before "+K more". */
private const val NOT_FOUND_SHOWN = 20
