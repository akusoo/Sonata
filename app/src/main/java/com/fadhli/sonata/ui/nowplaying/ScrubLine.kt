package com.fadhli.sonata.ui.nowplaying

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors

/**
 * Flat scrub line for Now Playing: a 2dp line with an `accent` fill up to the
 * current position, a small filled triangle playhead sitting on it, and tick
 * marks below (see [SCRUB_TICK_INTERVALS]). No thumb dot, no rounded shapes.
 *
 * Stateless: the caller owns what position to show ([positionMs] already
 * accounts for dragging and the post-release hold, see
 * [resolveDisplayedPositionMs]) and what to do with the gestures.
 *
 * Interaction:
 * - dragging horizontally calls [onScrub] with the finger's position on every
 *   frame (preview only — nothing seeks);
 * - releasing a drag calls [onScrubFinished] once with the final position,
 *   and so does a tap on the line (which seeks to the tapped point);
 * - a vertical swipe never starts a drag (the parent's scroll wins before
 *   there is any horizontal slop), so it neither previews nor seeks;
 *   [onScrubCancelled] is only for a pointer cancel mid-drag, and does not seek;
 * - when [durationMs] is unknown or zero the line is drawn empty, ignores
 *   touch, and is exposed as disabled.
 *
 * [gestureKey] restarts the gesture handling when it changes (Now Playing
 * passes the track id), so a drag in flight when the track changes is dropped
 * instead of seeking the new track on release.
 *
 * The touch target is [TOUCH_TARGET_HEIGHT] (48dp) tall and full width around
 * the 2dp line. The line stops at the component's edges; only the playhead
 * triangle overhangs them by half its width when the position is at either
 * end, into the screen's side padding.
 *
 * Accessibility (this replaces what `Slider` provided for free):
 * - `progressBarRangeInfo` in milliseconds, so the node is announced as a seek
 *   control with "current of max";
 * - a `setProgress` action, which is what TalkBack's adjustable gestures
 *   (swipe up/down when focused) drive: Compose turns each swipe into
 *   `setProgress(current ± (max - min) / (steps + 1))`. The range info's
 *   `steps` come from [scrubSteps], which makes one swipe about 5 seconds
 *   ([SCRUB_STEP_MS], Media3's default seek increment); a 3:45 track takes
 *   exactly 5 s per swipe, and tracks under 10 s fall back to Compose's own
 *   1/20th. Each swipe seeks immediately (no release to wait for);
 * - a `stateDescription` like "1:23 of 3:45", or "Duration unknown" when
 *   disabled, plus `disabled()` in that case.
 */
@Composable
internal fun ScrubLine(
    positionMs: Long,
    durationMs: Long,
    onScrub: (positionMs: Long) -> Unit,
    onScrubFinished: (positionMs: Long) -> Unit,
    onScrubCancelled: () -> Unit,
    modifier: Modifier = Modifier,
    gestureKey: Any? = null,
) {
    val scrubbable = isScrubbable(durationMs)
    val fraction = positionToFraction(positionMs, durationMs)

    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant
    val shock = LocalSonataExtraColors.current.shock
    val ticks = remember { tickFractions() }

    // pointerInput blocks only restart when their key changes, so read the
    // latest duration and callbacks through State instead of capturing them.
    val latestDuration by rememberUpdatedState(durationMs)
    val latestOnScrub by rememberUpdatedState(onScrub)
    val latestOnScrubFinished by rememberUpdatedState(onScrubFinished)
    val latestOnScrubCancelled by rememberUpdatedState(onScrubCancelled)

    val label = stringResource(R.string.now_playing_scrub_content_description)
    val stateText = if (scrubbable) {
        stringResource(
            R.string.now_playing_scrub_state_description,
            formatDuration(positionMs),
            formatDuration(durationMs),
        )
    } else {
        stringResource(R.string.now_playing_scrub_unavailable_state_description)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(TOUCH_TARGET_HEIGHT)
            // The line runs to 24dp from the screen edge but the system back
            // gesture zone is ~30dp wide, so without this a touch on the
            // outer few dp of either end would go back instead of seeking.
            // Only this 48dp band is excluded, and a drag that started on the
            // line is never taken over by back anyway (checked on device).
            .systemGestureExclusion()
            .semantics {
                contentDescription = label
                stateDescription = stateText
                if (scrubbable) {
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = positionMs.coerceIn(0L, durationMs).toFloat(),
                        range = 0f..durationMs.toFloat(),
                        steps = scrubSteps(durationMs),
                    )
                    setProgress { target ->
                        // False (no change) at the ends so TalkBack gives edge
                        // feedback instead of restarting or skipping the track.
                        val seekTo = progressSeekOrNull(target, positionMs, latestDuration)
                        if (seekTo != null) latestOnScrubFinished(seekTo)
                        seekTo != null
                    }
                } else {
                    disabled()
                }
            }
            .then(
                if (scrubbable) {
                    Modifier
                        .pointerInput(gestureKey) {
                            detectTapGestures { offset ->
                                latestOnScrubFinished(
                                    fractionToPositionMs(
                                        xToFraction(offset.x, size.width.toFloat()),
                                        latestDuration,
                                    ),
                                )
                            }
                        }
                        .pointerInput(gestureKey) {
                            var lastPositionMs = 0L
                            fun positionAt(x: Float): Long =
                                fractionToPositionMs(xToFraction(x, size.width.toFloat()), latestDuration)
                                    .also { lastPositionMs = it }
                            detectHorizontalDragGestures(
                                onDragStart = { offset -> latestOnScrub(positionAt(offset.x)) },
                                onDragEnd = { latestOnScrubFinished(lastPositionMs) },
                                onDragCancel = { latestOnScrubCancelled() },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    latestOnScrub(positionAt(change.position.x))
                                },
                            )
                        }
                } else {
                    Modifier
                },
            ),
    ) {
        drawScrubLine(
            fraction = fraction,
            ticks = ticks,
            lineColor = lineColor,
            fillColor = shock, // decorative accent: progress fill + playhead
        )
    }
}

private fun DrawScope.drawScrubLine(
    fraction: Float,
    ticks: List<Float>,
    lineColor: Color,
    fillColor: Color,
) {
    val lineThickness = LINE_THICKNESS.toPx()
    val playheadWidth = PLAYHEAD_WIDTH.toPx()
    val playheadHeight = PLAYHEAD_HEIGHT.toPx()
    val tickGap = TICK_GAP.toPx()
    val tickHeight = TICK_HEIGHT.toPx()
    val tickWidth = TICK_WIDTH.toPx()

    // Playhead sits on top of the line, ticks hang below it; centre the whole
    // stack in the touch target.
    val stackHeight = playheadHeight + lineThickness + tickGap + tickHeight
    val top = (size.height - stackHeight) / 2f
    val lineTop = top + playheadHeight
    val lineCentre = lineTop + lineThickness / 2f
    val playheadX = fraction * size.width

    // Unplayed line, then the accent fill up to the playhead over it.
    drawLine(
        color = lineColor,
        start = Offset(0f, lineCentre),
        end = Offset(size.width, lineCentre),
        strokeWidth = lineThickness,
    )
    if (playheadX > 0f) {
        drawLine(
            color = fillColor,
            start = Offset(0f, lineCentre),
            end = Offset(playheadX, lineCentre),
            strokeWidth = lineThickness,
        )
    }

    // Ticks: centred on their fraction, but the two end ticks are kept fully
    // inside the line so they don't hang half outside its ends.
    val tickTop = lineTop + lineThickness + tickGap
    ticks.forEach { tick ->
        val x = (tick * size.width).coerceIn(tickWidth / 2f, size.width - tickWidth / 2f)
        drawLine(
            color = lineColor,
            start = Offset(x, tickTop),
            end = Offset(x, tickTop + tickHeight),
            strokeWidth = tickWidth,
        )
    }

    // Filled triangle playhead, pointing down onto the line.
    val playhead = Path().apply {
        moveTo(playheadX - playheadWidth / 2f, top)
        lineTo(playheadX + playheadWidth / 2f, top)
        lineTo(playheadX, lineTop)
        close()
    }
    drawPath(path = playhead, color = fillColor)
}

/** Full-width, at least 48dp tall touch target around the 2dp line. */
private val TOUCH_TARGET_HEIGHT = 48.dp
private val LINE_THICKNESS = 2.dp
private val PLAYHEAD_WIDTH = 12.dp
private val PLAYHEAD_HEIGHT = 9.dp
private val TICK_GAP = 3.dp
private val TICK_HEIGHT = 6.dp
private val TICK_WIDTH = 1.dp
