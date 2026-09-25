package com.fadhli.sonata.data.library

import android.content.Context
import android.database.Cursor
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import com.fadhli.sonata.data.model.Track
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * Detailed metadata about a track that is not in MediaStore's main query
 * (bitrate, sample rate, file size from metadata, actual file path).
 *
 * @property trackId MediaStore track ID (matches [Track.id])
 * @property mimeType MIME type (e.g. "audio/mpeg"), or null if unavailable
 * @property bitrateBps Bitrate in bits per second, or null if unavailable
 * @property sampleRateHz Sample rate in Hz, or null if unavailable
 * @property sizeBytes File size in bytes, or null if unavailable
 * @property dateAddedSeconds Epoch seconds when track was added (from MediaStore)
 * @property path Absolute or relative file path, or null if unavailable
 */
data class TrackDetails(
    val trackId: Long,
    val mimeType: String?,
    val bitrateBps: Int?,
    val sampleRateHz: Int?,
    val sizeBytes: Long?,
    val dateAddedSeconds: Long,
    val path: String?,
)

/**
 * Reads extended track metadata (bitrate, sample rate, file path) from
 * MediaStore and MediaExtractor. Device-only: requires real media files
 * to query (cannot be unit-tested on JVM, needs instrumented test).
 * The pure parsing/assembly it delegates to is unit-tested separately
 * ([joinRelativePathAndDisplayName], [normalizePositiveInt], [assembleTrackDetails]).
 */
class TrackDetailsReader(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    // The application context: this reader may outlive the screen that created it.
    private val context: Context = context.applicationContext

    /**
     * Reads extended metadata for a track. Runs blocking MediaStore/file
     * access on [ioDispatcher]. Never crashes on missing/unreadable files;
     * returns null for any field that cannot be read. Device-only: the
     * MediaStore query and [MediaExtractor] calls need a real device.
     */
    suspend fun read(track: Track): TrackDetails = withContext(ioDispatcher) {
        // The two sources are independent: a failure (or missing file) in one
        // must not throw away what the other could still provide.
        val row = try {
            queryMediaStoreRow(track.contentUri)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "MediaStore query failed for track ${track.id}", e)
            null
        }
        val audioFormat = try {
            readAudioFormat(track.contentUri)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "MediaExtractor failed for track ${track.id}", e)
            null
        }

        assembleTrackDetails(
            trackId = track.id,
            mimeType = row?.mimeType,
            sizeBytes = row?.sizeBytes,
            dateAddedSeconds = row?.dateAddedSeconds ?: track.dateAddedSeconds,
            path = row?.path,
            bitrateBps = audioFormat?.bitrateBps,
            sampleRateHz = audioFormat?.sampleRateHz,
        )
    }

    private fun queryMediaStoreRow(uri: Uri): MediaStoreRow? {
        val useRelativePath = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val projection = arrayOf(
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DISPLAY_NAME,
            if (useRelativePath) MediaStore.MediaColumns.RELATIVE_PATH else LEGACY_DATA_COLUMN,
        )
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return null
            val path = if (useRelativePath) {
                joinRelativePathAndDisplayName(cursor.stringOrNull(COL_PATH), cursor.stringOrNull(COL_DISPLAY_NAME))
            } else {
                cursor.stringOrNull(COL_PATH)?.takeIf { it.isNotBlank() }
            }
            return MediaStoreRow(
                mimeType = cursor.stringOrNull(COL_MIME_TYPE),
                sizeBytes = cursor.longOrNull(COL_SIZE),
                dateAddedSeconds = cursor.longOrNull(COL_DATE_ADDED),
                path = path,
            )
        }
        return null
    }

    /** Bitrate/sample rate of the first audio track in the file, or null if it has none or can't be opened. */
    private fun readAudioFormat(uri: Uri): AudioFormatInfo? {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                if (format.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    return AudioFormatInfo(
                        bitrateBps = format.intOrNull(MediaFormat.KEY_BIT_RATE),
                        sampleRateHz = format.intOrNull(MediaFormat.KEY_SAMPLE_RATE),
                    )
                }
            }
            return null
        } finally {
            extractor.release()
        }
    }

    private class MediaStoreRow(
        val mimeType: String?,
        val sizeBytes: Long?,
        val dateAddedSeconds: Long?,
        val path: String?,
    )

    private class AudioFormatInfo(val bitrateBps: Int?, val sampleRateHz: Int?)

    private companion object {
        const val TAG = "TrackDetailsReader"

        // Positions in the projection built by queryMediaStoreRow; keep both in step.
        const val COL_MIME_TYPE = 0
        const val COL_SIZE = 1
        const val COL_DATE_ADDED = 2
        const val COL_DISPLAY_NAME = 3
        const val COL_PATH = 4

        // MediaColumns.DATA is deprecated from API 29 (scoped storage) but is the only
        // way to get a path below that, where RELATIVE_PATH does not exist (minSdk is 26).
        @Suppress("DEPRECATION")
        const val LEGACY_DATA_COLUMN = MediaStore.MediaColumns.DATA
    }
}

private fun Cursor.stringOrNull(index: Int): String? = if (isNull(index)) null else getString(index)

private fun Cursor.longOrNull(index: Int): Long? = if (isNull(index)) null else getLong(index)

private fun MediaFormat.intOrNull(key: String): Int? = if (containsKey(key)) getInteger(key) else null

/**
 * Joins a relative directory path and filename into a full path.
 *
 * @param relativePath MediaStore RELATIVE_PATH (may have trailing slash, may be null/blank)
 * @param displayName MediaStore DISPLAY_NAME (file name, may be null)
 * @return joined path, or null if displayName is null/blank
 */
internal fun joinRelativePathAndDisplayName(relativePath: String?, displayName: String?): String? {
    if (displayName.isNullOrBlank()) return null
    if (relativePath.isNullOrBlank()) return displayName
    return if (relativePath.endsWith('/')) relativePath + displayName else "$relativePath/$displayName"
}

/**
 * Converts zero or negative integers to null, keeps positive values.
 * Used to normalize bitrate and sample rate fields that MediaExtractor
 * may return as 0 or negative when data is unavailable.
 */
internal fun normalizePositiveInt(value: Int): Int? = value.takeIf { it > 0 }

/**
 * Assembles raw MediaStore/MediaExtractor values into a [TrackDetails].
 * Applies normalization rules: blank mimeType -> null, size <= 0 -> null,
 * bitrate/sample rate via [normalizePositiveInt].
 */
internal fun assembleTrackDetails(
    trackId: Long,
    mimeType: String?,
    sizeBytes: Long?,
    dateAddedSeconds: Long,
    path: String?,
    bitrateBps: Int?,
    sampleRateHz: Int?,
): TrackDetails = TrackDetails(
    trackId = trackId,
    mimeType = mimeType?.takeIf { it.isNotBlank() },
    bitrateBps = bitrateBps?.let(::normalizePositiveInt),
    sampleRateHz = sampleRateHz?.let(::normalizePositiveInt),
    sizeBytes = sizeBytes?.takeIf { it > 0L },
    dateAddedSeconds = dateAddedSeconds,
    path = path,
)
