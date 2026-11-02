package com.fadhli.sonata.data.crash

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.IOException
import java.time.ZoneOffset
import java.time.ZonedDateTime

/**
 * [buildCrashReport] is pure: it turns a throwable, the crashing thread's name,
 * a snapshot of the app/device environment and a timestamp into the text that
 * gets written to disk. These tests pin the header layout, the privacy rule
 * (exception messages never appear, class names and frames always do), the
 * cause-cycle guard and the 32,000-character cap.
 */
class CrashReportTest {

    private val environment = CrashEnvironment(
        versionName = "1.4.2",
        versionCode = 142L,
        manufacturer = "Google",
        model = "Pixel 7",
        androidRelease = "14",
        sdkInt = 34,
        databaseVersion = 5,
    )

    private val now: ZonedDateTime =
        ZonedDateTime.of(2026, 11, 2, 14, 3, 21, 0, ZoneOffset.ofHours(7))

    @Test
    fun `header carries every field in order with the given values`() {
        val report = buildCrashReport(IllegalStateException("boom"), "playback-thread", environment, now)
        val lines = report.lines()

        assertThat(lines[0]).isEqualTo("Sonata crash report")
        assertThat(lines[1]).isEqualTo("time: 2026-11-02T14:03:21+07:00")
        assertThat(lines[2]).startsWith("version:")
        assertThat(lines[2]).contains("1.4.2")
        assertThat(lines[2]).contains("142")
        assertThat(lines[3]).startsWith("device:")
        assertThat(lines[3]).contains("Google")
        assertThat(lines[3]).contains("Pixel 7")
        assertThat(lines[4]).isEqualTo("android: 14 (API 34)")
        assertThat(lines[5]).isEqualTo("database: 5")
        assertThat(lines[6]).isEqualTo("thread: playback-thread")
    }

    @Test
    fun `a blank line separates the header from the trace`() {
        val report = buildCrashReport(IllegalStateException("boom"), "main", environment, now)
        val lines = report.lines()

        assertThat(lines[7]).isEmpty()
        assertThat(lines[8]).startsWith("java.lang.IllegalStateException")
    }

    @Test
    fun `trace lists the exception class and the stack frames of the top throwable`() {
        val throwable = IllegalStateException("boom")
        val topFrame = throwable.stackTrace.first()

        val report = buildCrashReport(throwable, "main", environment, now)

        assertThat(report.lines()).contains("\tat $topFrame")
    }

    @Test
    fun `cause appears as a Caused by line with its own frames, after the top throwable`() {
        val cause = IOException("file vanished")
        val top = IllegalStateException("player failed", cause)

        val report = buildCrashReport(top, "main", environment, now)
        val lines = report.lines()

        val topIndex = lines.indexOfFirst { it.startsWith("java.lang.IllegalStateException") }
        val causeIndex = lines.indexOfFirst { it.startsWith("Caused by: java.io.IOException") }
        assertThat(topIndex).isAtLeast(0)
        assertThat(causeIndex).isGreaterThan(topIndex)
        assertThat(lines).contains("\tat ${cause.stackTrace.first()}")
    }

    @Test
    fun `exception messages are dropped for the top throwable, its causes and its suppressed exceptions`() {
        val songTitle = "Bohemian Rhapsody Live"
        val playlistName = "Roadtrip Mix 2026"
        val filePath = "/storage/emulated/0/Music/Queen/Bohemian.mp3"

        val cause = IOException("could not open $filePath")
        val suppressed = IllegalArgumentException("row for playlist '$playlistName' title '$songTitle'")
        val top = IllegalStateException("cannot play $songTitle from $filePath", cause)
            .apply { addSuppressed(suppressed) }

        val report = buildCrashReport(top, "main", environment, now)

        assertThat(report).doesNotContain(songTitle)
        assertThat(report).doesNotContain(playlistName)
        assertThat(report).doesNotContain("/storage/emulated/0/Music")
        assertThat(report).doesNotContain("Bohemian.mp3")
        assertThat(report).contains("(message removed)")
    }

    @Test
    fun `class names of causes and suppressed exceptions are kept even though their messages are dropped`() {
        val cause = IOException("gone")
        val suppressed = IllegalArgumentException("bad")
        val top = IllegalStateException("boom", cause).apply { addSuppressed(suppressed) }

        val report = buildCrashReport(top, "main", environment, now)

        assertThat(report).contains("java.io.IOException")
        assertThat(report).contains("java.lang.IllegalArgumentException")
        assertThat(report).contains("java.lang.IllegalStateException")
    }

    @Test(timeout = 5_000)
    fun `a cause chain that refers back to itself terminates`() {
        val a = RuntimeException("a")
        val b = IllegalStateException("b")
        a.initCause(b)
        b.initCause(a)

        val report = buildCrashReport(a, "main", environment, now)

        assertThat(report).contains("java.lang.RuntimeException")
        assertThat(report).contains("java.lang.IllegalStateException")
        assertThat(report.length).isLessThan(32_001)
    }

    @Test
    fun `short report is not truncated`() {
        val report = buildCrashReport(IllegalStateException("boom"), "main", environment, now)

        assertThat(report).doesNotContain("(truncated)")
        assertThat(report.length).isLessThan(32_000)
    }

    @Test
    fun `very deep trace is capped at 32000 characters, keeps the header, and ends with a truncated line`() {
        val deep = deepThrow(1_500)
        val topFrame = deep.stackTrace.first()

        val report = buildCrashReport(deep, "main", environment, now)

        assertThat(report.length).isAtMost(32_000)
        assertThat(report.length).isAtLeast(31_000)
        assertThat(report.lines()).contains("Sonata crash report")
        assertThat(report.lines()).contains("time: 2026-11-02T14:03:21+07:00")
        assertThat(report.lines()).contains("database: 5")
        assertThat(report.lines()).contains("thread: main")
        assertThat(report.lines()).contains("\tat $topFrame")
        assertThat(report.trimEnd()).endsWith("... (truncated)")
    }

    private fun deepThrow(depth: Int): Throwable {
        if (depth == 0) return IllegalStateException("bottom")
        return deepThrow(depth - 1)
    }
}
