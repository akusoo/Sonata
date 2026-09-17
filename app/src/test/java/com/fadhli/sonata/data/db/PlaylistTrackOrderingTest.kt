package com.fadhli.sonata.data.db

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlaylistTrackOrderingTest {

    // --- nextAppendPosition ---

    @Test
    fun `nextAppendPosition returns 0 for an empty playlist`() {
        assertThat(nextAppendPosition(emptyList())).isEqualTo(0)
    }

    @Test
    fun `nextAppendPosition returns one past the highest existing position`() {
        assertThat(nextAppendPosition(listOf(0, 1, 2))).isEqualTo(3)
    }

    @Test
    fun `nextAppendPosition ignores list order and uses the max, not the count`() {
        // Out-of-order and with a gap — still one past the true max, not
        // one past the count (which would collide with position 5).
        assertThat(nextAppendPosition(listOf(5, 1, 0))).isEqualTo(6)
    }

    @Test
    fun `nextAppendPosition handles a single existing track`() {
        assertThat(nextAppendPosition(listOf(0))).isEqualTo(1)
    }

    // --- reordered ---

    @Test
    fun `reordered moves an item forward`() {
        val result = reordered(listOf("a", "b", "c", "d"), fromIndex = 0, toIndex = 2)
        assertThat(result).containsExactly("b", "c", "a", "d").inOrder()
    }

    @Test
    fun `reordered moves an item backward`() {
        val result = reordered(listOf("a", "b", "c", "d"), fromIndex = 3, toIndex = 1)
        assertThat(result).containsExactly("a", "d", "b", "c").inOrder()
    }

    @Test
    fun `reordered is a no-op when fromIndex equals toIndex`() {
        val original = listOf("a", "b", "c")
        // isSameInstanceAs, not isEqualTo: the kdoc specifically promises the
        // no-op paths return the input unchanged, not a copy — worth locking
        // that identity, not just equal contents, so a future refactor that
        // adds needless allocation on this hot no-op path gets caught.
        assertThat(reordered(original, fromIndex = 1, toIndex = 1)).isSameInstanceAs(original)
    }

    @Test
    fun `reordered is a no-op when fromIndex is out of bounds`() {
        val original = listOf("a", "b", "c")
        assertThat(reordered(original, fromIndex = 5, toIndex = 0)).isSameInstanceAs(original)
    }

    @Test
    fun `reordered is a no-op when toIndex is out of bounds`() {
        val original = listOf("a", "b", "c")
        assertThat(reordered(original, fromIndex = 0, toIndex = -1)).isSameInstanceAs(original)
    }

    @Test
    fun `reordered handles a single-element list`() {
        val original = listOf("only")
        assertThat(reordered(original, fromIndex = 0, toIndex = 0)).isEqualTo(original)
    }

    @Test
    fun `reordered moving first to last preserves the rest in order`() {
        val result = reordered(listOf(1, 2, 3, 4, 5), fromIndex = 0, toIndex = 4)
        assertThat(result).containsExactly(2, 3, 4, 5, 1).inOrder()
    }
}
