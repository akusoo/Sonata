package com.fadhli.sonata.screenshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.fadhli.sonata.ui.crash.CrashReportDialog
import com.fadhli.sonata.ui.theme.SonataPaper
import com.fadhli.sonata.ui.theme.SonataTheme
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The "Sonata stopped unexpectedly" dialog (i97-b) at phone size, 390x844dp, default font scale. Two cases: a
 * realistic sample report, and a long one (the 32 KB cap's trace-truncated shape) that must scroll inside its box
 * rather than grow the dialog. Same capture rules as [ScreenshotTest]: paused clock, one settled frame, same
 * threshold. The sample text is fake and holds no song titles, playlist names or file paths.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xhdpi", application = android.app.Application::class)
class CrashReportScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val options = RoborazziOptions(
        compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.01f),
    )

    private fun shoot(name: String, content: @Composable () -> Unit) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1f)) {
                SonataTheme {
                    Box(Modifier.fillMaxSize().background(SonataPaper)) { content() }
                }
            }
        }
        // Fixed virtual time so the dialog's enter animation has landed, as in ScreenshotTest.
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/$name.png", roborazziOptions = options)
    }

    @Test
    fun crashReport_sample() = shoot("crash_report_sample") {
        CrashReportDialog(report = SAMPLE_REPORT, onCopy = {}, onClose = {})
    }

    @Test
    fun crashReport_long() = shoot("crash_report_long") {
        CrashReportDialog(report = LONG_REPORT, onCopy = {}, onClose = {})
    }

    private companion object {
        // Shaped like buildCrashReport's output: header, then class names and frames only, no exception messages.
        val SAMPLE_REPORT = """
            Sonata crash report
            time: 2026-10-30T21:14:05+07:00
            version: 1.4.2 (142)
            device: Google Pixel 7
            android: 14 (API 34)
            database: 9
            thread: main

            java.lang.IllegalStateException: message removed
            	at com.fadhli.sonata.playback.PlaybackController.onQueueChanged(PlaybackController.kt:412)
            	at com.fadhli.sonata.playback.PlaybackController${'$'}queueListener${'$'}1.invoke(PlaybackController.kt:98)
            	at com.fadhli.sonata.data.queue.QueueStore.commit(QueueStore.kt:57)
            	at kotlinx.coroutines.DispatchedTask.run(DispatchedTask.kt:108)
            	at android.os.Handler.handleCallback(Handler.java:958)
            Caused by: java.lang.NullPointerException: message removed
            	at com.fadhli.sonata.data.queue.QueueStore.commit(QueueStore.kt:61)
            	... 4 more
        """.trimIndent() + "\n"

        // Header plus a deep stack, ending in the truncation marker that buildCrashReport appends at the cap.
        val LONG_REPORT: String = buildString {
            append(SAMPLE_REPORT.substringBefore("java.lang.IllegalStateException"))
            append("java.lang.OutOfMemoryError: message removed\n")
            for (i in 0 until 180) {
                val pkg = if (i % 3 == 0) "com.fadhli.sonata.ui.library" else "kotlinx.coroutines.internal"
                append("\tat $pkg.Frame$i.invoke(Frame$i.kt:${20 + i})\n")
            }
            append("... (truncated)\n")
        }
    }
}
