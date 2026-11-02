package com.fadhli.sonata.ui.settings

import android.content.res.Resources
import com.fadhli.sonata.R
import com.fadhli.sonata.data.backup.BackupReadError
import com.fadhli.sonata.data.backup.BackupRestoreMode

/**
 * The snackbar text for one [BackupMessage] (i99). [Resources] is the only Android type here; the caller passes it
 * in, so nothing in `ui/` reaches for a context.
 */
internal fun BackupMessage.text(resources: Resources): String = when (this) {
    BackupMessage.Exported -> resources.getString(R.string.backup_exported)
    BackupMessage.ExportFailed -> resources.getString(R.string.backup_export_failed)
    is BackupMessage.Restored -> resources.getString(
        when (mode) {
            BackupRestoreMode.MERGE -> R.string.backup_restored_merge
            BackupRestoreMode.REPLACE -> R.string.backup_restored_replace
        },
    )
    is BackupMessage.PreviewFailed -> resources.getString(
        when (error) {
            BackupReadError.NOT_A_BACKUP -> R.string.backup_preview_failed_not_backup
            BackupReadError.NEWER_VERSION -> R.string.backup_preview_failed_newer_version
            BackupReadError.MALFORMED -> R.string.backup_preview_failed_malformed
        },
    )
    BackupMessage.RestoreFailed -> resources.getString(R.string.backup_restore_failed)
}
