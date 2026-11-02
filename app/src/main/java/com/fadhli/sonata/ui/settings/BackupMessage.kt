package com.fadhli.sonata.ui.settings

import com.fadhli.sonata.data.backup.BackupReadError
import com.fadhli.sonata.data.backup.BackupRestoreMode

/**
 * One-shot snackbar messages from [BackupViewModel] (i99). Plain data, no Android resources: the UI maps each one
 * to its Indonesian text (see [text]).
 */
sealed interface BackupMessage {

    /** The backup file was written. */
    data object Exported : BackupMessage

    /** The backup could not be built or written to the chosen place. */
    data object ExportFailed : BackupMessage

    /** A restore finished in [mode]. */
    data class Restored(val mode: BackupRestoreMode) : BackupMessage

    /** The picked file is not a backup this app can read; [error] says why. */
    data class PreviewFailed(val error: BackupReadError) : BackupMessage

    /** The picked file could not be read, or the restore failed while writing (nothing was changed). */
    data object RestoreFailed : BackupMessage
}
