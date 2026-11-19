package com.fadhli.sonata.data.backup

/** The `format` value every Sonata backup file declares. */
internal const val BACKUP_FORMAT = "sonata-backup"

/** The newest backup version this build reads and the one it writes. Older versions stay readable. */
internal const val BACKUP_VERSION = 1

/**
 * One track as the backup file knows it. Other sections point at it by [ref] so the metadata is stored once.
 * [mediaStoreId] is only a hint: it is device-specific, which is why the metadata rides along for matching
 * (see [BackupTrackMatcher]).
 */
data class BackupTrackRef(
    val ref: String,
    val mediaStoreId: Long,
    val title: String,
    val artist: String,
    val fileName: String,
    val durationMs: Long,
)

data class BackupFavorite(val ref: String, val addedAt: Long)

/** [tracks] are refs in playlist order. */
data class BackupPlaylist(
    val name: String,
    val createdAt: Long,
    val pinnedAt: Long?,
    val tracks: List<String>,
)

data class BackupRating(val ref: String, val rating: Int, val updatedAt: Long)

data class BackupPlayCount(val ref: String, val count: Int, val lastTappedAt: Long)

/** Raw listen row: [source] is the stored `ListenSource` name. */
data class BackupListen(
    val ref: String,
    val startedAt: Long,
    val listenedMs: Long,
    val durationMs: Long?,
    val source: String,
)

/**
 * The user-chosen preferences a backup carries (never the queue or last position, whose ids are
 * device-specific). Enum values are stored by name. On restore a null field, an unknown enum name or an
 * out-of-range value leaves that setting untouched, with one exception: a null [minRating] in a block that
 * has settings turns the rating filter off, since that is what a snapshot with the filter off holds.
 * [excludedFolders] is always replaced.
 */
data class BackupSettings(
    val sortOrder: String?,
    val sortDirection: String?,
    val replayGainMode: String?,
    val smartShuffleSimilarity: String?,
    val autoPlayOnHeadset: Boolean?,
    val favoritesOnly: Boolean?,
    val minRating: Int?,
    val minDurationSeconds: Int?,
    val excludedFolders: List<String>,
    /**
     * The Theme choice (i125-b), stored `ThemeMode` name. Optional in the file: a file without the field reads as
     * null, which restores as untouched like every other null field.
     */
    val themeMode: String? = null,
) {
    /** True when the file carried no settings at all (nothing to restore). */
    fun isEmpty(): Boolean = sortOrder == null && sortDirection == null && replayGainMode == null &&
        smartShuffleSimilarity == null && autoPlayOnHeadset == null && favoritesOnly == null &&
        minRating == null && minDurationSeconds == null && excludedFolders.isEmpty() && themeMode == null
}

data class BackupData(
    val createdAt: Long,
    val appVersionCode: Int,
    val tracks: List<BackupTrackRef>,
    val favorites: List<BackupFavorite>,
    val playlists: List<BackupPlaylist>,
    val ratings: List<BackupRating>,
    val playCounts: List<BackupPlayCount>,
    val listens: List<BackupListen>,
    val settings: BackupSettings,
    /**
     * CONTRACT (i116-c): album keys (`onlineAlbumKey`) whose online cover the user removed (REMOVED rows). Optional
     * in the file: a v1 file without the field reads as empty. FOUND and NOT_FOUND cache rows are never backed up.
     */
    val removedOnlineCovers: List<String> = emptyList(),
)

enum class BackupReadError { MALFORMED, NOT_A_BACKUP, NEWER_VERSION }

sealed interface BackupReadResult {
    data class Success(val data: BackupData) : BackupReadResult

    /** [message] is user-facing (Indonesian). */
    data class Failure(val error: BackupReadError, val message: String) : BackupReadResult
}

/**
 * The user-facing settings snapshot/restore boundary of the backup, implemented by `PreferencesRepository`.
 * [restore] must throw on failure (it runs as the last step of the restore transaction).
 */
interface BackupPreferences {
    suspend fun snapshot(): BackupSettings

    suspend fun restore(settings: BackupSettings)
}
