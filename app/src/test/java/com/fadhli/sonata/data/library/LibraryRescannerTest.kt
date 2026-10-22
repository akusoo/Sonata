package com.fadhli.sonata.data.library

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * [LibraryRescanner.rescan]: finds the audio files under the Music folder, hands them to the
 * system scanner, and returns once the scanner has called back for every one (or gives up after
 * the timeout).
 *
 * Uses a real temporary folder for the walk (plain JVM `File` I/O, no mocking) and a
 * [RecordingScanner] standing in for `MediaScannerConnection.scanFile`. Timeouts run on virtual
 * time: the rescanner is given [StandardTestDispatcher] over the test's own scheduler, so the 30 s
 * timeout is skipped instantly rather than waited for.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LibraryRescannerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    /**
     * Stands in for `MediaScannerConnection.scanFile(context, paths, null, callback)`. Records what it
     * was handed. With [acknowledgeImmediately] it calls back for every path synchronously, like a fast
     * scanner; otherwise the test calls back for each path itself via [acknowledge].
     */
    private class RecordingScanner(private val acknowledgeImmediately: Boolean = true) {
        val sentBatches = mutableListOf<List<String>>()
        val sentPaths: List<String> get() = sentBatches.flatten()
        private var onScanned: ((String) -> Unit)? = null

        fun scan(paths: Array<String>, onScanned: (String) -> Unit) {
            sentBatches += paths.toList()
            this.onScanned = onScanned
            if (acknowledgeImmediately) paths.forEach(onScanned)
        }

        /** Simulates the scanner calling back for one [path]. */
        fun acknowledge(path: String) {
            val callback = checkNotNull(onScanned) { "scanner was never called" }
            callback(path)
        }

        fun acknowledgeAll() = sentPaths.forEach(::acknowledge)
    }

    private fun musicFolder(): File = tempFolder.newFolder("Music")

    private fun File.touch(relativePath: String): File =
        File(this, relativePath).apply {
            parentFile?.mkdirs()
            writeText("")
        }

    private fun TestScope.newRescanner(
        folder: File?,
        scanner: RecordingScanner,
        timeoutMs: Long = 30_000L,
    ): LibraryRescanner = LibraryRescanner(
        musicDir = { folder },
        scan = scanner::scan,
        ioDispatcher = StandardTestDispatcher(testScheduler),
        timeoutMs = timeoutMs,
    )

    // --- which files get sent ---

    @Test
    fun `sends each audio file found, matching extensions case-insensitively`() = runTest {
        val folder = musicFolder()
        val expected = listOf("a.mp3", "b.M4A", "c.aac", "d.FLAC", "e.ogg", "f.Opus", "g.wav")
            .map { folder.touch(it).absolutePath }
        val scanner = RecordingScanner()

        val result = newRescanner(folder, scanner).rescan()

        assertThat(scanner.sentPaths).containsExactlyElementsIn(expected)
        assertThat(result).isEqualTo(RescanResult(pathsSent = 7, timedOut = false))
    }

    @Test
    fun `ignores files that are not audio`() = runTest {
        val folder = musicFolder()
        folder.touch("cover.jpg")
        folder.touch("notes.txt")
        folder.touch("playlist.m3u")
        folder.touch("song.mp3.bak") // ends in .bak, not .mp3
        val song = folder.touch("song.mp3")
        val scanner = RecordingScanner()

        val result = newRescanner(folder, scanner).rescan()

        assertThat(scanner.sentPaths).containsExactly(song.absolutePath)
        assertThat(result).isEqualTo(RescanResult(pathsSent = 1, timedOut = false))
    }

    @Test
    fun `includes audio files in subfolders`() = runTest {
        val folder = musicFolder()
        val root = folder.touch("root.mp3")
        val nested = folder.touch("Album/Disc 1/track.flac")
        val scanner = RecordingScanner()

        val result = newRescanner(folder, scanner).rescan()

        assertThat(scanner.sentPaths).containsExactly(root.absolutePath, nested.absolutePath)
        assertThat(result.pathsSent).isEqualTo(2)
    }

    // --- fallback to the folder path ---

    @Test
    fun `falls back to the folder path when the folder has no audio files`() = runTest {
        val folder = musicFolder()
        folder.touch("cover.jpg")
        val scanner = RecordingScanner()

        val result = newRescanner(folder, scanner).rescan()

        assertThat(scanner.sentPaths).containsExactly(folder.absolutePath)
        assertThat(result).isEqualTo(RescanResult(pathsSent = 1, timedOut = false))
    }

    @Test
    fun `falls back to the folder path when the folder is empty`() = runTest {
        val folder = musicFolder()
        val scanner = RecordingScanner()

        val result = newRescanner(folder, scanner).rescan()

        assertThat(scanner.sentPaths).containsExactly(folder.absolutePath)
        assertThat(result).isEqualTo(RescanResult(pathsSent = 1, timedOut = false))
    }

    // --- waiting for the scanner ---

    @Test
    fun `returns only after the scanner has called back for every path`() = runTest {
        val folder = musicFolder()
        val a = folder.touch("a.mp3")
        val b = folder.touch("b.mp3")
        val scanner = RecordingScanner(acknowledgeImmediately = false)
        val rescanner = newRescanner(folder, scanner)

        val result = async { rescanner.rescan() }
        runCurrent()
        assertThat(scanner.sentPaths).containsExactly(a.absolutePath, b.absolutePath)
        assertThat(result.isCompleted).isFalse()

        scanner.acknowledge(a.absolutePath)
        runCurrent()
        assertThat(result.isCompleted).isFalse()

        scanner.acknowledge(b.absolutePath)
        runCurrent()
        assertThat(result.await()).isEqualTo(RescanResult(pathsSent = 2, timedOut = false))
    }

    @Test
    fun `times out instead of hanging when the scanner never calls back`() = runTest {
        val folder = musicFolder()
        folder.touch("a.mp3")
        val scanner = RecordingScanner(acknowledgeImmediately = false)

        val result = newRescanner(folder, scanner).rescan()

        assertThat(result).isEqualTo(RescanResult(pathsSent = 1, timedOut = true))
        assertThat(testScheduler.currentTime).isEqualTo(30_000L)
    }

    @Test
    fun `a timeout reports every path sent, not only the acknowledged ones`() = runTest {
        val folder = musicFolder()
        val a = folder.touch("a.mp3")
        folder.touch("b.mp3")
        val scanner = RecordingScanner(acknowledgeImmediately = false)
        val rescanner = newRescanner(folder, scanner, timeoutMs = 5_000L)

        val result = async { rescanner.rescan() }
        runCurrent()
        scanner.acknowledge(a.absolutePath) // only one of the two comes back

        assertThat(result.await()).isEqualTo(RescanResult(pathsSent = 2, timedOut = true))
    }

    @Test
    fun `a callback arriving after the timeout does not crash`() = runTest {
        val folder = musicFolder()
        folder.touch("a.mp3")
        val scanner = RecordingScanner(acknowledgeImmediately = false)
        val result = newRescanner(folder, scanner).rescan()
        assertThat(result.timedOut).isTrue()

        // A MediaScanner callback can still arrive late, after the rescanner gave up.
        scanner.acknowledgeAll()
    }

    // --- missing or unlistable folder ---

    @Test
    fun `does not crash when the music folder does not exist`() = runTest {
        val missing = File(tempFolder.root, "Music-missing")
        val scanner = RecordingScanner()

        val result = newRescanner(missing, scanner).rescan()

        assertThat(scanner.sentPaths).containsExactly(missing.absolutePath)
        assertThat(result).isEqualTo(RescanResult(pathsSent = 1, timedOut = false))
    }

    @Test
    fun `does not crash when the music path is a file that cannot be listed`() = runTest {
        val notAFolder = tempFolder.newFile("Music")
        val scanner = RecordingScanner()

        val result = newRescanner(notAFolder, scanner).rescan()

        assertThat(scanner.sentPaths).containsExactly(notAFolder.absolutePath)
        assertThat(result).isEqualTo(RescanResult(pathsSent = 1, timedOut = false))
    }

    @Test
    fun `sends nothing when there is no music folder at all`() = runTest {
        val scanner = RecordingScanner()

        val result = newRescanner(folder = null, scanner = scanner).rescan()

        assertThat(scanner.sentBatches).isEmpty()
        assertThat(result).isEqualTo(RescanResult(pathsSent = 0, timedOut = false))
    }
}
