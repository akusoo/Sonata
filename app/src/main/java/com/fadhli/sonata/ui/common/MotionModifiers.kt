package com.fadhli.sonata.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * First-load gate for one list's row intro (see [rowFadeUp]). Open while the list is shown for the first time,
 * closed by [rememberRowIntroGate] after the first frame. Plain, not `State`: reading it never recomposes a row.
 */
@Stable
internal class RowIntroGate {
    var firstLoad: Boolean = true
        internal set
}

/** Creates the [RowIntroGate] for a list. Call it once per list, above any tab or branch that hosts the list. */
@Composable
internal fun rememberRowIntroGate(): RowIntroGate {
    val gate = remember { RowIntroGate() }
    LaunchedEffect(gate) {
        withFrameNanos { }
        gate.firstLoad = false
    }
    return gate
}

/**
 * First-load fade-up for a list row, using `graphicsLayer` only (alpha and a short rise, read in the draw phase, so
 * nothing recomposes per frame). Rows [Motion.ROW_STAGGER_MAX_ROWS] and above, and every row after the first load,
 * get no modifier at all: no layer, no animation. Reduced motion (animations off): fade only, no stagger, no rise.
 *
 * Whether a row animates is decided once, on its first composition, so a row that scrolls back into view later
 * stays at rest. [index] is the row's position in its list, which must be stable for the row's key.
 */
@Composable
internal fun Modifier.rowFadeUp(index: Int, gate: RowIntroGate): Modifier {
    val animate = rememberAnimationsEnabled()
    val delayMs = remember {
        val staggerMs = rowStaggerDelayMs(index, gate.firstLoad)
        when {
            staggerMs == null -> null
            animate -> staggerMs
            else -> 0
        }
    }
    if (delayMs == null) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (delayMs > 0) delay(delayMs.toLong())
        progress.animateTo(1f, tween(Motion.CROSSFADE_MS))
    }
    return this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = if (animate) (1f - p) * Motion.ROW_RISE_DP.dp.toPx() else 0f
    }
}
