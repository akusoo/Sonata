package com.fadhli.sonata.ui.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Tests the pure motion helpers in [Motion.kt] (issue #125, slice i125-f):
 * the phone motion values from `docs/design/identity-2026-11/README.md`
 * section "Motion (phone values)".
 *
 * Contract under test:
 * - [Motion] holds the named duration/spring/sway constants in one place.
 * - [rowStaggerDelayMs]: first-load-only fade-up stagger, first 12 rows only.
 */
class MotionTest {

    // ====== Motion constants (design values, pinned) ======

    @Test
    fun `Motion constants match the phone motion values in the identity design`() {
        assertThat(Motion.SCREEN_PUSH_MS).isEqualTo(260)
        assertThat(Motion.CONTAINER_TRANSFORM_MS).isEqualTo(380)
        assertThat(Motion.ROW_STAGGER_MS).isEqualTo(20)
        assertThat(Motion.ROW_STAGGER_MAX_ROWS).isEqualTo(12)
        assertThat(Motion.CROSSFADE_MS).isEqualTo(160)
    }

    // ====== rowStaggerDelayMs ======

    @Test
    fun `rowStaggerDelayMs gives 0 for the first row on first load`() {
        assertThat(rowStaggerDelayMs(index = 0, firstLoad = true)).isEqualTo(0)
    }

    @Test
    fun `rowStaggerDelayMs steps by 20 ms per row on first load`() {
        assertThat(rowStaggerDelayMs(index = 1, firstLoad = true)).isEqualTo(20)
        assertThat(rowStaggerDelayMs(index = 2, firstLoad = true)).isEqualTo(40)
        assertThat(rowStaggerDelayMs(index = 5, firstLoad = true)).isEqualTo(100)
        assertThat(rowStaggerDelayMs(index = 10, firstLoad = true)).isEqualTo(200)
    }

    @Test
    fun `rowStaggerDelayMs caps at 220 ms for row 11, the last staggered row`() {
        assertThat(rowStaggerDelayMs(index = 11, firstLoad = true)).isEqualTo(220)
    }

    @Test
    fun `rowStaggerDelayMs has no delay from row 12 on, so later rows do not animate`() {
        assertThat(rowStaggerDelayMs(index = 12, firstLoad = true)).isNull()
        assertThat(rowStaggerDelayMs(index = 13, firstLoad = true)).isNull()
        assertThat(rowStaggerDelayMs(index = 500, firstLoad = true)).isNull()
    }

    @Test
    fun `rowStaggerDelayMs returns null for a negative index`() {
        assertThat(rowStaggerDelayMs(index = -1, firstLoad = true)).isNull()
        assertThat(rowStaggerDelayMs(index = -20, firstLoad = true)).isNull()
    }

    @Test
    fun `rowStaggerDelayMs returns null for every row after the first load`() {
        assertThat(rowStaggerDelayMs(index = 0, firstLoad = false)).isNull()
        assertThat(rowStaggerDelayMs(index = 1, firstLoad = false)).isNull()
        assertThat(rowStaggerDelayMs(index = 11, firstLoad = false)).isNull()
        assertThat(rowStaggerDelayMs(index = 12, firstLoad = false)).isNull()
    }

    @Test
    fun `rowStaggerDelayMs equals index times ROW_STAGGER_MS for every staggered row`() {
        for (index in 0 until Motion.ROW_STAGGER_MAX_ROWS) {
            assertThat(rowStaggerDelayMs(index = index, firstLoad = true))
                .isEqualTo(index * Motion.ROW_STAGGER_MS)
        }
    }
}
