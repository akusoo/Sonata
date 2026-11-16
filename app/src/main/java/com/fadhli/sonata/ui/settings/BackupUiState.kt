package com.fadhli.sonata.ui.settings

import com.fadhli.sonata.data.backup.BackupPreview

/**
 * State of the backup restore dialogs on the Settings screen (i99). The create flow has no dialog of its own: it
 * is the system "save as" picker, then a snackbar.
 */
sealed interface BackupUiState {

    /** Nothing open. */
    data object Idle : BackupUiState

    /** A picked file is being read and matched. */
    data object Reading : BackupUiState

    /** The preview: what the file would restore, with "Merge", "Replace" and "Cancel". Nothing is written yet. */
    data class Preview(val preview: BackupPreview) : BackupUiState

    /** "Replace" was pressed: the confirmation that names what will be deleted. Nothing is written yet. */
    data class ConfirmReplace(val preview: BackupPreview) : BackupUiState

    /** The restore is being written. Not dismissable; the dialog closes when it finishes. */
    data object Restoring : BackupUiState
}
