package com.fadhli.sonata.data.library

import android.content.Context
import android.net.Uri
import com.fadhli.sonata.data.model.Track
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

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
 */
class TrackDetailsReader(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * Reads extended metadata for a track. Runs blocking MediaStore/file
     * access on [ioDispatcher]. Never crashes on missing/unreadable files;
     * returns null for any field that cannot be read.
     */
    suspend fun read(track: Track): TrackDetails = TODO("not implemented")
}

/**
 * Joins a relative directory path and filename into a full path.
 *
 * @param relativePath MediaStore RELATIVE_PATH (may have trailing slash, may be null/blank)
 * @param displayName MediaStore DISPLAY_NAME (file name, may be null)
 * @return joined path, or null if both inputs are null/blank or displayName is null
 */
internal fun joinRelativePathAndDisplayName(relativePath: String?, displayName: String?): String? =
    TODO("not implemented")

/**
 * Converts zero or negative integers to null, keeps positive values.
 * Used to normalize bitrate and sample rate fields that MediaExtractor
 * may return as 0 or negative when data is unavailable.
 */
internal fun normalizePositiveInt(value: Int): Int? = TODO("not implemented")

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
): TrackDetails = TODO("not implemented")
