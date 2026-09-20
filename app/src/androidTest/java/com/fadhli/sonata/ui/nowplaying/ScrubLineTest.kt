package com.fadhli.sonata.ui.nowplaying

import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.test.platform.app.InstrumentationRegistry
import com.fadhli.sonata.ui.theme.SonataTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test

/**
 * On-device checks for the declarative half of [ScrubLine]: gestures reach
 * the right callbacks the right number of times, the semantics TalkBack needs
 * are present (including the real accessibility-service path, not just
 * Compose's own test actions), and the line coexists with a vertical scroll.
 * The pure math behind it is unit-tested in `ScrubModelTest`.
 */
class ScrubLineTest {

    @get:Rule
    val rule = createComposeRule()

    private val duration = 200_000L
    private val label = "Playback position"

    private val scrubs = mutableListOf<Long>()
    private val finishes = mutableListOf<Long>()
    private var cancels = 0

    private fun setLine(
        positionMs: Long = 83_000L,
        durationMs: Long = this.duration,
        scrollState: ScrollState? = null,
    ) {
        rule.setContent {
            SonataTheme {
                val line: @androidx.compose.runtime.Composable () -> Unit = {
                    ScrubLine(
                        positionMs = positionMs,
                        durationMs = durationMs,
                        onScrub = { scrubs += it },
                        onScrubFinished = { finishes += it },
                        onScrubCancelled = { cancels++ },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (scrollState == null) {
                    line()
                } else {
                    Column(Modifier.height(200.dp).verticalScroll(scrollState)) {
                        line()
                        Spacer(Modifier.height(800.dp))
                    }
                }
            }
        }
    }

    @Test
    fun dragPreviewsEveryFrameButSeeksOnceOnRelease() {
        setLine()
        rule.onNodeWithContentDescription(label).performTouchInput {
            down(Offset(width * 0.1f, centerY))
            moveTo(Offset(width * 0.3f, centerY))
            moveTo(Offset(width * 0.5f, centerY))
            moveTo(Offset(width * 0.75f, centerY))
            up()
        }
        rule.waitForIdle()

        assertThat(scrubs.size).isAtLeast(3)
        assertThat(finishes).hasSize(1)
        assertThat(finishes.single().toDouble()).isWithin(1_500.0).of(0.75 * duration)
        assertThat(cancels).isEqualTo(0)
    }

    @Test
    fun tapSeeksOnceToTheTappedPoint() {
        setLine()
        rule.onNodeWithContentDescription(label).performTouchInput {
            click(Offset(width * 0.25f, centerY))
        }
        rule.waitForIdle()

        assertThat(finishes).hasSize(1)
        assertThat(finishes.single().toDouble()).isWithin(1_500.0).of(0.25 * duration)
        assertThat(scrubs).isEmpty()
    }

    @Test
    fun dragPastTheEndsPinsToStartAndEnd() {
        setLine()
        rule.onNodeWithContentDescription(label).performTouchInput {
            down(Offset(width * 0.5f, centerY))
            moveTo(Offset(width * 0.9f, centerY))
            moveTo(Offset(width + 300f, centerY))
            up()
        }
        rule.waitForIdle()
        assertThat(finishes.single()).isEqualTo(duration)
    }

    @Test
    fun unknownDurationIsDisabledAndIgnoresTouch() {
        setLine(durationMs = C.TIME_UNSET)
        val node = rule.onNodeWithContentDescription(label)
        node.assertIsNotEnabled()
        node.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Duration unknown"),
        )
        node.performTouchInput { click(Offset(width * 0.5f, centerY)) }
        node.performTouchInput {
            down(Offset(width * 0.2f, centerY))
            moveTo(Offset(width * 0.6f, centerY))
            up()
        }
        rule.waitForIdle()
        assertThat(finishes).isEmpty()
        assertThat(scrubs).isEmpty()
    }

    @Test
    fun exposesRangeInfoStateDescriptionAndSetProgress() {
        setLine(positionMs = 83_000L, durationMs = 225_000L)
        val node = rule.onNodeWithContentDescription(label)

        node.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1:23 of 3:45"))
        node.assert(
            SemanticsMatcher("range info 0..225000 at 83000, 44 steps") {
                val info = it.config[SemanticsProperties.ProgressBarRangeInfo]
                info.current == 83_000f && info.range == 0f..225_000f && info.steps == 44
            },
        )

        node.performSemanticsAction(SemanticsActions.SetProgress) { it(120_000f) }
        rule.waitForIdle()
        assertThat(finishes).containsExactly(120_000L)
    }

    @Test
    fun setProgressBeyondTheTrackIsClamped() {
        setLine(durationMs = 225_000L)
        rule.onNodeWithContentDescription(label)
            .performSemanticsAction(SemanticsActions.SetProgress) { it(999_999f) }
        rule.waitForIdle()
        assertThat(finishes).containsExactly(225_000L)
    }

    @Test
    fun setProgressAtTheEdgesReportsNoChangeInsteadOfSeeking() {
        // Swipe back at 0:00 / forward at the very end: no seek, so the track
        // isn't restarted or skipped and TalkBack can give edge feedback.
        setLine(positionMs = 0L, durationMs = 225_000L)
        rule.onNodeWithContentDescription(label)
            .performSemanticsAction(SemanticsActions.SetProgress) { it(-5_000f) }
        rule.waitForIdle()
        assertThat(finishes).isEmpty()
    }

    @Test
    fun setProgressAtTheEndDoesNotSeekPastIt() {
        setLine(positionMs = 225_000L, durationMs = 225_000L)
        rule.onNodeWithContentDescription(label)
            .performSemanticsAction(SemanticsActions.SetProgress) { it(230_000f) }
        rule.waitForIdle()
        assertThat(finishes).isEmpty()
    }

    @Test
    fun talkBackAdjustableGestureStepsByAboutFiveSeconds() {
        // The path TalkBack's swipe up/down takes: the platform accessibility
        // tree, ACTION_SCROLL_FORWARD/BACKWARD, which Compose maps onto
        // setProgress(current ± range / (steps + 1)).
        setLine(positionMs = 83_000L, durationMs = 225_000L)
        rule.waitForIdle()

        // The accessibility tree fills in lazily once the service connection
        // turns accessibility on, so poll instead of reading it once.
        val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
        var node: AccessibilityNodeInfo? = null
        val deadline = System.currentTimeMillis() + 5_000
        while (node == null && System.currentTimeMillis() < deadline) {
            val active = uiAutomation.rootInActiveWindow
            node = findByContentDescription(active, label)
            if (node == null) {
                // On 16 KB-page emulator images the system puts an "app
                // compatibility" dialog over the test activity (mockk's agent
                // library isn't 16 KB aligned); dismiss it and look again.
                findByText(active, "OK")?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                Thread.sleep(200)
            }
        }
        assertThat(node).isNotNull()
        assertThat(node!!.className.toString()).isEqualTo("android.widget.SeekBar")
        assertThat(node.rangeInfo.current).isEqualTo(83_000f)
        assertThat(node.rangeInfo.max).isEqualTo(225_000f)

        assertThat(node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)).isTrue()
        assertThat(node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)).isTrue()
        rule.waitForIdle()

        assertThat(finishes).hasSize(2)
        assertThat(finishes[0].toDouble()).isWithin(50.0).of(88_000.0) // 83 s + 5 s
        assertThat(finishes[1].toDouble()).isWithin(50.0).of(78_000.0) // 83 s - 5 s
    }

    @Test
    fun verticalSwipeOnTheLineScrollsTheParentAndDoesNotSeek() {
        val scroll = ScrollState(0)
        setLine(scrollState = scroll)
        rule.onNodeWithContentDescription(label).performTouchInput {
            swipe(Offset(centerX, centerY), Offset(centerX, centerY - 250f), durationMillis = 250)
        }
        rule.waitForIdle()

        assertThat(scroll.value).isGreaterThan(0)
        assertThat(finishes).isEmpty()
    }

    @Test
    fun horizontalDragOnTheLineSeeksAndDoesNotScrollTheParent() {
        val scroll = ScrollState(0)
        setLine(scrollState = scroll)
        rule.onNodeWithContentDescription(label).performTouchInput {
            swipe(Offset(width * 0.2f, centerY), Offset(width * 0.8f, centerY + 10f), durationMillis = 250)
        }
        rule.waitForIdle()

        assertThat(scroll.value).isEqualTo(0)
        assertThat(finishes).hasSize(1)
    }

    private fun findByText(root: AccessibilityNodeInfo?, text: String): AccessibilityNodeInfo? {
        if (root == null) return null
        if (root.text?.toString() == text) return root
        for (i in 0 until root.childCount) {
            findByText(root.getChild(i), text)?.let { return it }
        }
        return null
    }

    private fun findByContentDescription(root: AccessibilityNodeInfo?, text: String): AccessibilityNodeInfo? {
        if (root == null) return null
        if (root.contentDescription?.toString() == text) return root
        for (i in 0 until root.childCount) {
            findByContentDescription(root.getChild(i), text)?.let { return it }
        }
        return null
    }
}
