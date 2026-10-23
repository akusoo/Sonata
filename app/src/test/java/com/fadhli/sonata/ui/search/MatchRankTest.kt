package com.fadhli.sonata.ui.search

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Covers [matchRank] (3c-14 item 2): exact > prefix > word-prefix > contains > no match,
 * case-insensitive, trimmed query, blank query matches nothing. The canonical case is
 * "red": Red Velvet, then Simply Red, then Fred Again...
 */
class MatchRankTest {

    // ====== Each rank ======

    @Test
    fun `whole name equal to the query is an exact match`() {
        assertThat(matchRank("Red", "red")).isEqualTo(MatchRank.EXACT)
    }

    @Test
    fun `exact match ignores case`() {
        assertThat(matchRank("Red", "RED")).isEqualTo(MatchRank.EXACT)
        assertThat(matchRank("RED VELVET", "red velvet")).isEqualTo(MatchRank.EXACT)
    }

    @Test
    fun `name starting with the query is a prefix match`() {
        assertThat(matchRank("Red Velvet", "red")).isEqualTo(MatchRank.PREFIX)
        // A prefix need not be a whole word.
        assertThat(matchRank("Redd", "red")).isEqualTo(MatchRank.PREFIX)
    }

    @Test
    fun `a word inside the name starting with the query is a word-prefix match`() {
        assertThat(matchRank("Simply Red", "red")).isEqualTo(MatchRank.WORD_PREFIX)
        assertThat(matchRank("Mr. Red", "red")).isEqualTo(MatchRank.WORD_PREFIX)
        assertThat(matchRank("AC/DC Red", "dc")).isEqualTo(MatchRank.WORD_PREFIX)
    }

    @Test
    fun `query inside a word is a plain contains match`() {
        assertThat(matchRank("Fred Again..", "red")).isEqualTo(MatchRank.CONTAINS)
    }

    @Test
    fun `no match returns null`() {
        assertThat(matchRank("Coldplay", "red")).isNull()
    }

    // ====== Precedence and edge cases ======

    @Test
    fun `prefix beats word-prefix when both apply`() {
        // "Red Velvet" starts with "red" AND has a word starting with "red". Prefix wins.
        assertThat(matchRank("Red Velvet", "red")).isEqualTo(MatchRank.PREFIX)
    }

    @Test
    fun `exact beats prefix`() {
        assertThat(matchRank("Red", "red")).isEqualTo(MatchRank.EXACT)
        assertThat(matchRank("Redd", "red")).isEqualTo(MatchRank.PREFIX)
    }

    @Test
    fun `multi-word query matches as a prefix of the name`() {
        assertThat(matchRank("Red Velvet", "red vel")).isEqualTo(MatchRank.PREFIX)
    }

    @Test
    fun `query is trimmed before matching`() {
        assertThat(matchRank("Red Velvet", "  red  ")).isEqualTo(MatchRank.PREFIX)
    }

    @Test
    fun `blank query matches nothing`() {
        assertThat(matchRank("Red Velvet", "")).isNull()
        assertThat(matchRank("Red Velvet", "   ")).isNull()
    }

    @Test
    fun `empty name matches nothing`() {
        assertThat(matchRank("", "red")).isNull()
    }

    // ====== Ordering the search sections depend on ======

    @Test
    fun `red ranks Red Velvet above Simply Red above Fred Again`() {
        val names = listOf("Fred Again..", "Simply Red", "Red Velvet")

        val ranked = names.sortedBy { matchRank(it, "red")!!.ordinal }

        assertThat(ranked).containsExactly("Red Velvet", "Simply Red", "Fred Again..").inOrder()
    }
}
