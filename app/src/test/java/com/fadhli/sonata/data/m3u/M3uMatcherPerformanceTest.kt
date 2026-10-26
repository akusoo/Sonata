package com.fadhli.sonata.data.m3u

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/**
 * Matching stays fast at the size the handoff names: a 2000-line playlist against a 10 000-track library
 * (i55-a). The lookup maps are built once, so this must not be a scan per entry. The timing is printed to
 * stdout (in the JUnit XML report) so the status file can quote it; the bound is generous enough not to flake.
 */
class M3uMatcherPerformanceTest {

    @Test
    fun `2000 entries against a 10000 track library match well under a second`() {
        val library = (0 until LIBRARY_SIZE).map { i ->
            m3uTrack(
                id = i.toLong(),
                title = "Song $i",
                folder = "Music/Album ${i % 500}/",
                fileName = "Song $i.mp3",
            )
        }
        // Entries 0..1999: three in four resolve (absolute, relative, bare file name), one in four does not.
        val entries = (0 until ENTRY_COUNT).map { i ->
            when (i % 4) {
                0 -> m3uEntry("/storage/emulated/0/Music/Album ${i % 500}/Song $i.mp3")
                1 -> m3uEntry("Music/Album ${i % 500}/Song $i.mp3")
                2 -> m3uEntry("Song $i.mp3")
                else -> m3uEntry("/old/phone/Missing $i.mp3")
            }
        }

        // Warm-up run so class loading and JIT are not what gets timed.
        M3uMatcher.match(entries, library)

        val startedAt = System.nanoTime()
        val result = M3uMatcher.match(entries, library)
        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L
        println("M3uMatcher: $ENTRY_COUNT entries x $LIBRARY_SIZE tracks matched in $elapsedMs ms")

        assertThat(result.matched).hasSize(1_500)
        assertThat(result.notFound).hasSize(500)
        assertThat(result.duplicates).isEqualTo(0)
        assertWithMessage("matching took $elapsedMs ms").that(elapsedMs).isLessThan(1_000L)
    }

    private companion object {
        const val LIBRARY_SIZE = 10_000
        const val ENTRY_COUNT = 2_000
    }
}
