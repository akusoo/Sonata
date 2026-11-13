package com.fadhli.sonata.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size as AndroidSize
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options
import coil3.size.pxOrElse
import com.fadhli.sonata.data.online.OnlineArtQueue
import com.fadhli.sonata.data.online.requestOnlineArtIfNoEmbedded
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Coil model for an album art request. Deliberately not a plain [Uri] — Coil
 * ships a built-in fetcher for `content://` URIs, and requesting through it
 * would go straight at [AlbumArtModel.contentUri] as if it were an image
 * file, which it isn't (it's a playable audio URI). Wrapping it in a
 * dedicated type keys [AlbumArtFetcher] in without touching how any other
 * `content://` image load in the app resolves.
 */
data class AlbumArtModel(val contentUri: Uri, val online: OnlineArtTarget? = null)

/**
 * Coil [Keyer] for [AlbumArtModel] — a custom data type needs one of these to
 * be memory-cacheable at all (see Coil's "Extending the image pipeline"
 * docs). The content URI is already a stable per-track cache key.
 *
 * Online art (i116-b) gets its own key: while the album's online image is available the key also carries
 * `onlineArtCacheKey` (album key plus the clear-data epoch), so a bitmap decoded from the online file is never stored
 * under the plain embedded-art key. With the switch off, or after a clear, the model has no online part, the key is the
 * plain one again and the online bitmap is simply unreachable (that is how a stale bitmap is avoided).
 */
class AlbumArtKeyer : Keyer<AlbumArtModel> {
    override fun key(data: AlbumArtModel, options: Options): String {
        val onlineKey = data.online?.cacheKey ?: return data.contentUri.toString()
        return data.contentUri.toString() + "|" + onlineKey
    }
}

/**
 * Loads album art for a track's playable [AlbumArtModel.contentUri] —
 * deliberately not MediaStore's legacy `content://media/external/audio/albumart`
 * authority (see `Track.albumArtUri`'s kdoc): that authority is deprecated
 * since API 29 and can fail to resolve even when the track genuinely has
 * embedded art.
 *
 * Fallback chain:
 * 1. API 29+: [android.content.ContentResolver.loadThumbnail] — the modern
 *    replacement, and it already accepts a target size.
 * 2. [MediaMetadataRetriever.getEmbeddedPicture] — works on any API level
 *    (the only option below API 29), downsampled to the requested size since
 *    it hands back full-resolution art.
 * 3. Online sources (i116-b), only when the model carries an [OnlineArtTarget] (switch on): the album's cached online
 *    image file, when FOUND. If the album has no cached image yet, ask the queue for it first
 *    ([requestOnlineArtIfNoEmbedded]) and return null; the tile is rebuilt with the file once it arrives.
 * 4. Nothing produced anything: return null so Coil falls through to
 *    whatever `error`/placeholder the call site set up.
 */
class AlbumArtFetcher(
    private val model: AlbumArtModel,
    private val options: Options,
    private val context: Context,
    private val onlineQueue: (() -> OnlineArtQueue)? = null,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val targetSize = options.targetPixelSize()
        val embedded = loadThumbnailOrNull(targetSize) ?: embeddedPictureOrNull(targetSize)
        val bitmap = embedded ?: onlineBitmapOrRequest(targetSize)
        return bitmap?.let {
            ImageFetchResult(
                image = it.asImage(),
                isSampled = true,
                dataSource = DataSource.DISK,
            )
        }
    }

    private suspend fun onlineBitmapOrRequest(targetSize: AndroidSize): Bitmap? {
        val target = model.online ?: return null
        val file = target.file
        if (file == null) {
            // No embedded art, switch on, nothing cached yet: this album is on screen, so look it up first.
            onlineQueue?.let { queue ->
                requestOnlineArtIfNoEmbedded(switchOn = true, hasEmbeddedArt = false, album = target.album, queue = queue())
            }
            return null
        }
        return withContext(Dispatchers.IO) { decodeSampledFile(file, targetSize.width, targetSize.height) }
    }

    private fun loadThumbnailOrNull(targetSize: AndroidSize): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            context.contentResolver.loadThumbnail(model.contentUri, targetSize, null)
        } catch (_: Exception) {
            null
        }
    }

    private fun embeddedPictureOrNull(targetSize: AndroidSize): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, model.contentUri)
            val bytes = retriever.embeddedPicture ?: return null
            decodeSampledBitmap(bytes, targetSize.width, targetSize.height)
        } catch (_: Exception) {
            null
        } finally {
            retriever.release()
        }
    }

    /** [onlineQueue] is only invoked for a model with an online target, i.e. while the switch is on. */
    class Factory(private val onlineQueue: (() -> OnlineArtQueue)? = null) : Fetcher.Factory<AlbumArtModel> {
        override fun create(data: AlbumArtModel, options: Options, imageLoader: ImageLoader): Fetcher =
            AlbumArtFetcher(data, options, options.context, onlineQueue)
    }
}

/** Coil's requested output size, falling back to a sane default when unset (e.g. `Size.ORIGINAL`). */
private fun Options.targetPixelSize(): AndroidSize {
    val width = size.width.pxOrElse { DEFAULT_TARGET_PX }
    val height = size.height.pxOrElse { DEFAULT_TARGET_PX }
    return AndroidSize(width, height)
}

/**
 * Decodes [bytes] downsampled to roughly [reqWidth]x[reqHeight] instead of at
 * full embedded-art resolution — this path (unlike `loadThumbnail`, which
 * downsamples itself) hands back the art as-embedded, which for many files is
 * far larger than any row/player thumbnail actually needs.
 */
private fun decodeSampledBitmap(bytes: ByteArray, reqWidth: Int, reqHeight: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val decodeOptions = BitmapFactory.Options().apply {
        inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
}

private fun decodeSampledFile(file: File, reqWidth: Int, reqHeight: Int): Bitmap? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    val decodeOptions = BitmapFactory.Options().apply {
        inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight)
    }
    BitmapFactory.decodeFile(file.path, decodeOptions)
} catch (_: Exception) {
    null
}

/** Internal (not private) so a unit test can call this pure function directly. */
internal fun calculateInSampleSize(rawWidth: Int, rawHeight: Int, reqWidth: Int, reqHeight: Int): Int {
    // A zero/negative requested dimension would otherwise make the loop
    // below's `>= reqHeight`/`>= reqWidth` checks trivially true forever
    // (halved sizes never go negative), doubling inSampleSize until it
    // overflows — 1 (no downsampling) is a safe fallback for a nonsensical request.
    if (reqWidth <= 0 || reqHeight <= 0) return 1

    var inSampleSize = 1
    if (rawHeight > reqHeight || rawWidth > reqWidth) {
        val halfHeight = rawHeight / 2
        val halfWidth = rawWidth / 2
        while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
            inSampleSize *= 2
        }
    }
    return inSampleSize
}

private const val DEFAULT_TARGET_PX = 512
