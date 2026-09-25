package com.fadhli.sonata.ui.library

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Covers [isRightColumnTile] logic: determining which tile indices in a
 * grid belong to the right-hand column, given a fixed column count.
 *
 * In a 2-column grid (0=left, 1=right, 2=left, 3=right...), isRightColumnTile
 * is true for 1, 3, 5, etc. With columns=3, it's 2, 5, 8, etc. With columns=1,
 * it's always false (can't be "right" when there's only one column).
 */
class AlbumGridMathTest {

    // ========== Default columns=2 ==========

    @Test
    fun `isRightColumnTile returns false for index 0 with columns=2`() {
        val result = isRightColumnTile(index = 0, columns = 2)
        assertThat(result).isFalse()
    }

    @Test
    fun `isRightColumnTile returns true for index 1 with columns=2`() {
        val result = isRightColumnTile(index = 1, columns = 2)
        assertThat(result).isTrue()
    }

    @Test
    fun `isRightColumnTile returns false for index 2 with columns=2`() {
        val result = isRightColumnTile(index = 2, columns = 2)
        assertThat(result).isFalse()
    }

    @Test
    fun `isRightColumnTile returns true for index 3 with columns=2`() {
        val result = isRightColumnTile(index = 3, columns = 2)
        assertThat(result).isTrue()
    }

    @Test
    fun `isRightColumnTile returns true for all odd indices with columns=2`() {
        for (i in 0..99 step 2) {
            val result = isRightColumnTile(index = i + 1, columns = 2)
            assertThat(result).isTrue()
        }
    }

    @Test
    fun `isRightColumnTile returns false for all even indices with columns=2`() {
        for (i in 0..99 step 2) {
            val result = isRightColumnTile(index = i, columns = 2)
            assertThat(result).isFalse()
        }
    }

    // ========== columns=3 ==========

    @Test
    fun `isRightColumnTile returns false for index 0 with columns=3`() {
        val result = isRightColumnTile(index = 0, columns = 3)
        assertThat(result).isFalse()
    }

    @Test
    fun `isRightColumnTile returns false for index 1 with columns=3`() {
        val result = isRightColumnTile(index = 1, columns = 3)
        assertThat(result).isFalse()
    }

    @Test
    fun `isRightColumnTile returns true for index 2 with columns=3`() {
        val result = isRightColumnTile(index = 2, columns = 3)
        assertThat(result).isTrue()
    }

    @Test
    fun `isRightColumnTile returns false for index 3 with columns=3`() {
        val result = isRightColumnTile(index = 3, columns = 3)
        assertThat(result).isFalse()
    }

    @Test
    fun `isRightColumnTile returns true for indices 2, 5, 8, 11 with columns=3`() {
        val rightIndices = listOf(2, 5, 8, 11, 14, 17, 20)
        for (index in rightIndices) {
            val result = isRightColumnTile(index = index, columns = 3)
            assertThat(result).isTrue()
        }
    }

    // ========== columns=1 ==========

    @Test
    fun `isRightColumnTile returns false for any index with columns=1`() {
        for (i in 0..10) {
            val result = isRightColumnTile(index = i, columns = 1)
            assertThat(result).isFalse()
        }
    }

    // ========== Edge cases and validation ==========

    @Test
    fun `isRightColumnTile throws IllegalArgumentException for columns=0`() {
        val exception = kotlin.runCatching {
            isRightColumnTile(index = 0, columns = 0)
        }.exceptionOrNull()

        assertThat(exception).isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `isRightColumnTile throws IllegalArgumentException for negative columns`() {
        val exception = kotlin.runCatching {
            isRightColumnTile(index = 0, columns = -1)
        }.exceptionOrNull()

        assertThat(exception).isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `isRightColumnTile throws IllegalArgumentException for negative index`() {
        val exception = kotlin.runCatching {
            isRightColumnTile(index = -1, columns = 2)
        }.exceptionOrNull()

        assertThat(exception).isInstanceOf(IllegalArgumentException::class.java)
    }

    // ========== Large column counts ==========

    @Test
    fun `isRightColumnTile returns true for index columns-1 regardless of column count`() {
        for (columns in 2..10) {
            val result = isRightColumnTile(index = columns - 1, columns = columns)
            assertThat(result).isTrue()
        }
    }

    @Test
    fun `isRightColumnTile returns false for index 0 regardless of column count`() {
        for (columns in 2..10) {
            val result = isRightColumnTile(index = 0, columns = columns)
            assertThat(result).isFalse()
        }
    }
}
