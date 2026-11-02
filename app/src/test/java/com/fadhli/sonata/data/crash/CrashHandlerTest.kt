package com.fadhli.sonata.data.crash

import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.time.ZoneOffset
import java.time.ZonedDateTime

/**
 * [CrashHandler] is the `UncaughtExceptionHandler` installed as the process
 * default. On a crash it must write the report to the store and then ALWAYS
 * call the previous handler with the same thread and throwable, so Android's
 * normal crash behaviour is unchanged. Nothing it does may throw out of
 * `uncaughtException` before the previous handler has run.
 *
 * The store is real (on a temp folder) so the tests can read back what was
 * written; the previous handler is a mock at the handler boundary.
 */
class CrashHandlerTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val originalDefaultHandler = Thread.getDefaultUncaughtExceptionHandler()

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

    @After
    fun restoreDefaultHandler() {
        Thread.setDefaultUncaughtExceptionHandler(originalDefaultHandler)
    }

    @Test
    fun `writes the report and then calls the previous handler with the same thread and throwable`() {
        val store = CrashReportStore(temporaryFolder.root.resolve("crash"))
        val previous = mockk<Thread.UncaughtExceptionHandler>(relaxed = true)
        val handler = CrashHandler(store, { environment }, { now }, previous)
        val thread = Thread("playback-thread")
        val throwable = IllegalStateException("boom")

        handler.uncaughtException(thread, throwable)

        assertThat(store.read()).contains("java.lang.IllegalStateException")
        assertThat(store.read()).contains("thread: playback-thread")
        verify(exactly = 1) { previous.uncaughtException(thread, throwable) }
    }

    @Test
    fun `the report is already on disk when the previous handler runs`() {
        val store = CrashReportStore(temporaryFolder.root.resolve("crash"))
        var readByPrevious: String? = null
        val previous = Thread.UncaughtExceptionHandler { _, _ -> readByPrevious = store.read() }
        val handler = CrashHandler(store, { environment }, { now }, previous)

        handler.uncaughtException(Thread("main"), IllegalStateException("boom"))

        assertThat(readByPrevious).contains("java.lang.IllegalStateException")
    }

    @Test
    fun `clock is read at crash time, not at construction`() {
        val store = CrashReportStore(temporaryFolder.root.resolve("crash"))
        var currentTime = now
        val laterCrashTime = now.plusHours(3)
        val handler = CrashHandler(store, { environment }, { currentTime }, previous = null)

        currentTime = laterCrashTime
        handler.uncaughtException(Thread("main"), IllegalStateException("boom"))

        assertThat(store.read()).contains("time: 2026-11-02T17:03:21+07:00")
    }

    @Test
    fun `still calls the previous handler when the store throws`() {
        val store = mockk<CrashReportStore>()
        every { store.write(any()) } throws IOException("disk full")
        val previous = mockk<Thread.UncaughtExceptionHandler>(relaxed = true)
        val handler = CrashHandler(store, { environment }, { now }, previous)
        val thread = Thread("main")
        val throwable = IllegalStateException("boom")

        handler.uncaughtException(thread, throwable)

        verify(exactly = 1) { previous.uncaughtException(thread, throwable) }
    }

    @Test
    fun `still calls the previous handler when building the report throws`() {
        val store = CrashReportStore(temporaryFolder.root.resolve("crash"))
        val previous = mockk<Thread.UncaughtExceptionHandler>(relaxed = true)
        val handler = CrashHandler(
            store,
            { error("environment unavailable") },
            { now },
            previous,
        )
        val thread = Thread("main")
        val throwable = IllegalStateException("boom")

        handler.uncaughtException(thread, throwable)

        verify(exactly = 1) { previous.uncaughtException(thread, throwable) }
    }

    @Test
    fun `with no previous handler it writes the report and does not throw`() {
        val store = CrashReportStore(temporaryFolder.root.resolve("crash"))
        val handler = CrashHandler(store, { environment }, { now }, previous = null)

        handler.uncaughtException(Thread("main"), IllegalStateException("boom"))

        assertThat(store.read()).isNotNull()
    }

    @Test
    fun `a crash raised again while the handler runs does not re-enter it`() {
        val store = CrashReportStore(temporaryFolder.root.resolve("crash"))
        var previousCalls = 0
        lateinit var handler: CrashHandler
        val previous = Thread.UncaughtExceptionHandler { thread, throwable ->
            previousCalls++
            // Simulates the previous handler crashing back into us. Bounded so a
            // missing guard fails the assertion below instead of hanging the test.
            if (previousCalls < 10) handler.uncaughtException(thread, throwable)
        }
        handler = CrashHandler(store, { environment }, { now }, previous)

        handler.uncaughtException(Thread("main"), IllegalStateException("boom"))

        assertThat(previousCalls).isEqualTo(1)
    }

    @Test
    fun `install makes the handler the process default and wraps the previous default`() {
        val previous = mockk<Thread.UncaughtExceptionHandler>(relaxed = true)
        Thread.setDefaultUncaughtExceptionHandler(previous)
        val store = CrashReportStore(temporaryFolder.root.resolve("crash"))

        val installed = CrashHandler.install(store, { environment }, { now })

        assertThat(Thread.getDefaultUncaughtExceptionHandler()).isSameInstanceAs(installed)

        val thread = Thread("ui-thread")
        val throwable = IllegalStateException("boom")
        Thread.getDefaultUncaughtExceptionHandler().uncaughtException(thread, throwable)

        assertThat(store.read()).contains("thread: ui-thread")
        verify(exactly = 1) { previous.uncaughtException(thread, throwable) }
    }
}
