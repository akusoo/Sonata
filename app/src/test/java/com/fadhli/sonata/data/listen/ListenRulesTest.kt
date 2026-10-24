package com.fadhli.sonata.data.listen

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The listened/skipped split is derived, never stored: a play counts as LISTENED when
 * `listenedMs >= min(30_000, durationMs / 2)`, and an unknown or zero duration uses the 30 s cap.
 * [ListenDaoTest] proves the SQL threshold agrees with these same boundaries.
 */
class ListenRulesTest {

    @Test
    fun `the cap is 30 seconds`() {
        assertThat(ListenRules.LISTENED_CAP_MS).isEqualTo(30_000L)
    }

    @Test
    fun `on a long track the 30 second cap applies`() {
        // 180 s track: half is 90 s, so the cap (30 s) is the bar.
        assertThat(ListenRules.isListened(listenedMs = 29_999L, durationMs = 180_000L)).isFalse()
        assertThat(ListenRules.isListened(listenedMs = 30_000L, durationMs = 180_000L)).isTrue()
    }

    @Test
    fun `on a 40 second track half of the duration applies (20 s)`() {
        assertThat(ListenRules.isListened(listenedMs = 19_999L, durationMs = 40_000L)).isFalse()
        assertThat(ListenRules.isListened(listenedMs = 20_000L, durationMs = 40_000L)).isTrue()
    }

    @Test
    fun `on a 10 second track half of the duration applies (5 s), not the cap`() {
        assertThat(ListenRules.isListened(listenedMs = 4_999L, durationMs = 10_000L)).isFalse()
        assertThat(ListenRules.isListened(listenedMs = 5_000L, durationMs = 10_000L)).isTrue()
    }

    @Test
    fun `an odd duration uses integer half (41_001 ms gives 20_500 ms)`() {
        assertThat(ListenRules.isListened(listenedMs = 20_499L, durationMs = 41_001L)).isFalse()
        assertThat(ListenRules.isListened(listenedMs = 20_500L, durationMs = 41_001L)).isTrue()
    }

    @Test
    fun `a 60 second track has half equal to the cap`() {
        assertThat(ListenRules.isListened(listenedMs = 29_999L, durationMs = 60_000L)).isFalse()
        assertThat(ListenRules.isListened(listenedMs = 30_000L, durationMs = 60_000L)).isTrue()
    }

    @Test
    fun `an unknown duration uses the 30 second cap`() {
        assertThat(ListenRules.isListened(listenedMs = 29_999L, durationMs = null)).isFalse()
        assertThat(ListenRules.isListened(listenedMs = 30_000L, durationMs = null)).isTrue()
    }

    @Test
    fun `a zero duration uses the 30 second cap`() {
        assertThat(ListenRules.isListened(listenedMs = 29_999L, durationMs = 0L)).isFalse()
        assertThat(ListenRules.isListened(listenedMs = 30_000L, durationMs = 0L)).isTrue()
    }

    @Test
    fun `a negative duration is treated like an unknown one and uses the cap`() {
        assertThat(ListenRules.isListened(listenedMs = 29_999L, durationMs = -1L)).isFalse()
        assertThat(ListenRules.isListened(listenedMs = 30_000L, durationMs = -1L)).isTrue()
    }

    @Test
    fun `zero listened time is never listened on a real track`() {
        assertThat(ListenRules.isListened(listenedMs = 0L, durationMs = 180_000L)).isFalse()
        assertThat(ListenRules.isListened(listenedMs = 0L, durationMs = null)).isFalse()
    }
}
