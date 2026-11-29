package com.fadhli.sonata.ui.common

/**
 * The single place for Sonata's phone motion values (issue #125, slice i125-f).
 *
 * Source: `docs/design/identity-2026-11/README.md`, section "Motion (phone values)".
 * Change a value here, not at the call site. Pure helpers live in this file so
 * they can be unit-tested on the JVM; the Compose modifiers that use them are in
 * `MotionModifiers.kt`.
 *
 * Left on purpose where the existing motion already matches the design (3c-13): the Now Playing cover
 * wobble (+/-2 degrees, 6 s each way; see `wobbleAngle`). Sheet and snackbar enter specs are owned by
 * Material3 and not overridden (see docs/status/i125-f.md).
 */
internal object Motion {
    /** Screen push, shared axis X. */
    const val SCREEN_PUSH_MS = 260

    /** Mini player to Now Playing (container transform); back is the same. */
    const val CONTAINER_TRANSFORM_MS = 380

    /** First-load list row fade-up: [ROW_STAGGER_MS] per row, first [ROW_STAGGER_MAX_ROWS] rows only. */
    const val ROW_STAGGER_MS = 20
    const val ROW_STAGGER_MAX_ROWS = 12
    /** How far a row rises (dp) as it fades up. Not in the design README; a small value chosen here. */
    const val ROW_RISE_DP = 8

    /** Tabs and toggles cross-fade. */
    const val CROSSFADE_MS = 160
}

/**
 * Delay before row [index] fades up, or null when the row should not animate.
 *
 * Only the first load staggers, and only the first [Motion.ROW_STAGGER_MAX_ROWS] rows.
 * Null means "no intro": the row is shown at rest.
 */
internal fun rowStaggerDelayMs(index: Int, firstLoad: Boolean): Int? {
    if (!firstLoad || index < 0 || index >= Motion.ROW_STAGGER_MAX_ROWS) return null
    return index * Motion.ROW_STAGGER_MS
}
