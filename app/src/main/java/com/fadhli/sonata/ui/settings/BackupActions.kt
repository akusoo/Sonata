package com.fadhli.sonata.ui.settings

import com.fadhli.sonata.data.backup.BackupPreview
import com.fadhli.sonata.data.backup.BackupPreviewResult
import com.fadhli.sonata.data.backup.BackupRepository
import com.fadhli.sonata.data.backup.BackupRestoreMode

/** The MIME type of the backup file, for the "save as" picker (i99). */
internal const val BACKUP_MIME_TYPE = "application/json"

/**
 * What the "open" picker offers for a restore (i99). Some file managers label a .json file as generic bytes, so the
 * list also takes any type; the file is checked by its content anyway, not its label.
 */
internal val BACKUP_RESTORE_MIME_TYPES: Array<String> = arrayOf(BACKUP_MIME_TYPE, "*/*")

/**
 * The data-layer calls [BackupViewModel] makes (i99). The ViewModel depends on this seam, not on the repository, so
 * its tests mock it. Production is [BackupRepositoryActions].
 */
interface BackupActions {
    /** Snapshots everything into backup bytes. Writes nothing to the device. */
    suspend fun export(): ByteArray

    /** Parses and matches a picked file. Writes nothing. */
    suspend fun preview(bytes: ByteArray): BackupPreviewResult

    /** Applies a previewed file in [mode]. Throws on failure, leaving the data as it was. */
    suspend fun apply(preview: BackupPreview, mode: BackupRestoreMode)
}

/**
 * Production [BackupActions]: [BackupRepository] with the app's version code, and the creation time read at each
 * export (so a backup is stamped with the moment it was made, not the moment the app started).
 */
class BackupRepositoryActions(
    private val repository: BackupRepository,
    private val appVersionCode: Int,
    private val now: () -> Long = System::currentTimeMillis,
) : BackupActions {
    override suspend fun export(): ByteArray =
        repository.exportBackup(createdAt = now(), appVersionCode = appVersionCode)

    override suspend fun preview(bytes: ByteArray): BackupPreviewResult = repository.preview(bytes)

    override suspend fun apply(preview: BackupPreview, mode: BackupRestoreMode) {
        repository.apply(preview, mode)
    }
}
