package com.fadhli.sonata.ui.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Covers [showsDividerAfter] logic: determining whether a dashed divider
 * should be drawn after a given row index.
 *
 * A divider is shown between all rows except after the last one. Out-of-range
 * indices (>= itemCount, or negative) and empty lists all return false.
 */
class LedgerRowDividerTest {

    // ========== Standard behavior ==========

    @Test
    fun `showsDividerAfter returns true for index 0 when itemCount=2`() {
        val result = showsDividerAfter(index = 0, itemCount = 2)
        assertThat(result).isTrue()
    }

    @Test
    fun `showsDividerAfter returns false for last index when itemCount=2`() {
        val result = showsDividerAfter(index = 1, itemCount = 2)
        assertThat(result).isFalse()
    }

    @Test
    fun `showsDividerAfter returns true for all non-last indices in a list of 5`() {
        for (i in 0..3) {
            val result = showsDividerAfter(index = i, itemCount = 5)
            assertThat(result).isTrue()
        }
    }

    @Test
    fun `showsDividerAfter returns false for last index in a list of 5`() {
        val result = showsDividerAfter(index = 4, itemCount = 5)
        assertThat(result).isFalse()
    }

    @Test
    fun `showsDividerAfter returns true for first item in a list of 10`() {
        val result = showsDividerAfter(index = 0, itemCount = 10)
        assertThat(result).isTrue()
    }

    // ========== Edge cases ==========

    @Test
    fun `showsDividerAfter returns false for empty list`() {
        val result = showsDividerAfter(index = 0, itemCount = 0)
        assertThat(result).isFalse()
    }

    @Test
    fun `showsDividerAfter returns false for single-item list`() {
        val result = showsDividerAfter(index = 0, itemCount = 1)
        assertThat(result).isFalse()
    }

    @Test
    fun `showsDividerAfter returns false for out-of-range index at itemCount`() {
        val result = showsDividerAfter(index = 5, itemCount = 5)
        assertThat(result).isFalse()
    }

    @Test
    fun `showsDividerAfter returns false for out-of-range index beyond itemCount`() {
        val result = showsDividerAfter(index = 100, itemCount = 5)
        assertThat(result).isFalse()
    }

    @Test
    fun `showsDividerAfter returns false for negative index`() {
        val result = showsDividerAfter(index = -1, itemCount = 5)
        assertThat(result).isFalse()
    }

    @Test
    fun `showsDividerAfter returns false for large negative index`() {
        val result = showsDividerAfter(index = -100, itemCount = 5)
        assertThat(result).isFalse()
    }

    // ========== Boundary tests ==========

    @Test
    fun `showsDividerAfter returns true for index itemCount-2 with any itemCount`() {
        for (itemCount in 2..10) {
            val result = showsDividerAfter(index = itemCount - 2, itemCount = itemCount)
            assertThat(result).isTrue()
        }
    }

    @Test
    fun `showsDividerAfter returns false for index itemCount-1 with any itemCount`() {
        for (itemCount in 1..10) {
            val result = showsDividerAfter(index = itemCount - 1, itemCount = itemCount)
            assertThat(result).isFalse()
        }
    }
}
