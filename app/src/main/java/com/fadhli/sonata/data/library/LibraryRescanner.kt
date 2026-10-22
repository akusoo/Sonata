package com.fadhli.sonata.data.library

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.io.File

// CONTRACT STUB (i14, test-first): signatures only. Bodies throw until the
// implementation lands. Free to adjust as long as LibraryRescannerTest and
// LibraryViewModelTest still hold.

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
    suspend fun rescan(): RescanResult = TODO("i14: LibraryRescanner.rescan not implemented yet")
}
