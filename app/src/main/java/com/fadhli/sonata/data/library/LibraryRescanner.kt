package com.fadhli.sonata.data.library

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/** Outcome of one rescan: how many paths were handed to the scanner, and whether it finished or timed out. */
data class RescanResult(val pathsSent: Int, val timedOut: Boolean)

/**
 * Asks the system media scanner to index the public Music folder.
 *
 * [musicDir] returns the folder to scan (null means there is no such folder: nothing is sent).
 * [scan] wraps `MediaScannerConnection.scanFile`: it is handed the paths and calls [onScanned] once per path.
 */
class LibraryRescanner(
    private val musicDir: () -> File?,
    private val scan: (paths: Array<String>, onScanned: (path: String) -> Unit) -> Unit,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val timeoutMs: Long = 30_000L,
) {
    suspend fun rescan(): RescanResult = withContext(ioDispatcher) {
        val dir = musicDir() ?: return@withContext RescanResult(pathsSent = 0, timedOut = false)
        // Fall back to the folder itself when the walk finds nothing or cannot list it (e.g. scoped storage).
        val paths = findAudioFiles(dir).ifEmpty { listOf(dir.absolutePath) }

        val allScanned = CompletableDeferred<Unit>()
        val remaining = AtomicInteger(paths.size)
        // Callbacks arrive on a binder thread, and may arrive after the timeout: completing an already
        // finished deferred is a harmless no-op.
        scan(paths.toTypedArray()) {
            if (remaining.decrementAndGet() <= 0) allScanned.complete(Unit)
        }
        val finished = withTimeoutOrNull(timeoutMs) { allScanned.await() } != null
        RescanResult(pathsSent = paths.size, timedOut = !finished)
    }

    private fun findAudioFiles(dir: File): List<String> =
        dir.walkTopDown()
            .filter { it.isFile && it.extension.lowercase() in AUDIO_EXTENSIONS }
            .map { it.absolutePath }
            .toList()

    private companion object {
        val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav")
    }
}
