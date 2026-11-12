package com.fadhli.sonata.data.online

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Whether a track file carries embedded art, probed the same way `ui/common/AlbumArtFetcher` loads it (thumbnail on
 * API 29+, then `MediaMetadataRetriever`), at a tiny size and always off the main thread. Used by the sweep only, to
 * skip albums that already have art.
 */
class EmbeddedArtProbe(context: Context) {
    private val appContext = context.applicationContext

    suspend fun hasEmbeddedArt(trackUri: Uri): Boolean = withContext(Dispatchers.IO) {
        thumbnailExists(trackUri) || embeddedPictureExists(trackUri)
    }

    private fun thumbnailExists(uri: Uri): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return try {
            appContext.contentResolver.loadThumbnail(uri, Size(PROBE_PX, PROBE_PX), null).recycle()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun embeddedPictureExists(uri: Uri): Boolean {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(appContext, uri)
            retriever.embeddedPicture != null
        } catch (_: Exception) {
            false
        } finally {
            retriever.release()
        }
    }

    private companion object {
        const val PROBE_PX = 32
    }
}
