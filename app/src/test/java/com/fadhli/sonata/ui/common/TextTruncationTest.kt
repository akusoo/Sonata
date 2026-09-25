package com.fadhli.sonata.ui.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Covers [truncateWithEllipsis]'s behavior: preserving text that fits,
 * truncating and ellipsizing that doesn't, trimming trailing whitespace,
 * handling surrogate pairs, and respecting the exact character limits for
 * the two use cases (24 for search no-results query, 32 for playlist name
 * in delete dialog).
 */
class TextTruncationTest {

    // ==================== Within limit ====================

    @Test
    fun `text exactly at limit is returned unchanged`() {
        val text = "a".repeat(24)
        assertThat(truncateWithEllipsis(text, 24)).isEqualTo(text)
    }

    @Test
    fun `text under limit is returned unchanged`() {
        val text = "hello"
        assertThat(truncateWithEllipsis(text, 24)).isEqualTo(text)
    }

    @Test
    fun `empty string returns empty`() {
        assertThat(truncateWithEllipsis("", 24)).isEqualTo("")
    }

    // ==================== Over limit ====================

    @Test
    fun `text one over limit gets truncated and ellipsized`() {
        val text = "a".repeat(25)
        // First 24 chars are "a" * 24, then trim trailing space (no trailing space here),
        // then add ellipsis: result is "a" * 24 + "…"
        val result = truncateWithEllipsis(text, 24)
        assertThat(result.length).isEqualTo(25) // 24 chars + 1 ellipsis
        assertThat(result).endsWith("…")
        assertThat(result).startsWith("aaaaaa")
    }

    @Test
    fun `text way over limit gets truncated and ellipsized`() {
        val text = "hello world this is a long string that should be truncated"
        val result = truncateWithEllipsis(text, 24)
        assertThat(result).endsWith("…")
        assertThat(result.length).isEqualTo(25) // 24 chars + ellipsis, after trimming trailing space
    }

    // ==================== Trailing whitespace ====================

    @Test
    fun `trailing space at the cut is trimmed before ellipsis`() {
        // "hello world" is 11 chars. At maxChars=6, first 6 chars are "hello ", which ends with space.
        // After trimming: "hello", then add ellipsis: "hello…"
        val result = truncateWithEllipsis("hello world", 6)
        assertThat(result).isEqualTo("hello…")
    }

    @Test
    fun `multiple trailing spaces are trimmed`() {
        val result = truncateWithEllipsis("hello     world", 10)
        // First 10 chars: "hello     " (five spaces). Trim trailing spaces: "hello". Add ellipsis: "hello…"
        assertThat(result).isEqualTo("hello…")
    }

    // ==================== Query with quotes ====================

    @Test
    fun `query with double quotes is preserved`() {
        val query = "\"hello\""
        val result = truncateWithEllipsis(query, 24)
        assertThat(result).contains("\"")
    }

    @Test
    fun `query with curly quotes is preserved`() {
        val query = "“hello world”" // U+201C (") and U+201D (")
        val result = truncateWithEllipsis(query, 24)
        assertThat(result).contains("“")
        assertThat(result).contains("”")
    }

    // ==================== Surrogate pairs (emoji) ====================

    @Test
    fun `emoji (surrogate pair) at boundary is not cut in half`() {
        // "😀" is a single emoji but takes 2 chars in Java (high and low surrogate).
        // Cutting between the two surrogates would leave half an emoji, so the high surrogate is dropped.
        val text = "abc😀def"
        // At maxChars=4: "abc😀" (3 chars 'a','b','c' + 2 chars emoji = 5 actual chars in UTF-16)
        // But we only want 4, so we can't fit the emoji. Result is "abc" + trim + "…" = "abc…"
        val result = truncateWithEllipsis(text, 4)
        assertThat(result).isEqualTo("abc…")
    }

    @Test
    fun `cut landing exactly after a whole emoji keeps it`() {
        assertThat(truncateWithEllipsis("😀abc", 2)).isEqualTo("😀…")
    }

    @Test
    fun `emoji fits within limit`() {
        val emoji = "😀"
        val text = "$emoji hello"
        // Emoji takes 2 chars, so at maxChars=8 we can include "😀 hello" (2 + 1 + 5 = 8)
        val result = truncateWithEllipsis(text, 8)
        assertThat(result).isEqualTo("😀 hello")
    }

    // ==================== Edge cases ====================

    @Test
    fun `maxChars 0 with non-empty text returns just ellipsis`() {
        val result = truncateWithEllipsis("hello", 0)
        assertThat(result).isEqualTo("…")
    }

    @Test
    fun `maxChars 0 with empty text returns empty`() {
        val result = truncateWithEllipsis("", 0)
        assertThat(result).isEqualTo("")
    }

    @Test
    fun `negative maxChars throws IllegalArgumentException`() {
        try {
            truncateWithEllipsis("hello", -1)
            throw AssertionError("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            // Expected
        }
    }

    // ==================== Real-world limits ====================

    @Test
    fun `24 chars (search no-results query limit) at boundary stays unchanged`() {
        val query = "a".repeat(24)
        assertThat(truncateWithEllipsis(query, 24)).isEqualTo(query)
    }

    @Test
    fun `25 chars (search no-results query limit) becomes 24 plus ellipsis`() {
        val query = "a".repeat(25)
        val result = truncateWithEllipsis(query, 24)
        assertThat(result.length).isEqualTo(25) // 24 + ellipsis
        assertThat(result).endsWith("…")
    }

    @Test
    fun `32 chars (playlist name delete body limit) at boundary stays unchanged`() {
        val name = "a".repeat(32)
        assertThat(truncateWithEllipsis(name, 32)).isEqualTo(name)
    }

    @Test
    fun `33 chars (playlist name delete body limit) becomes 32 plus ellipsis`() {
        val name = "a".repeat(33)
        val result = truncateWithEllipsis(name, 32)
        assertThat(result.length).isEqualTo(33) // 32 + ellipsis
        assertThat(result).endsWith("…")
    }

    @Test
    fun `long query with trailing space at 24-char boundary`() {
        val query = "the quick brown fox jump" // exactly 24 chars with trailing space
        val result = truncateWithEllipsis(query, 24)
        // "the quick brown fox jump" has 24 chars, no truncation needed
        assertThat(result).isEqualTo("the quick brown fox jump")
    }

    @Test
    fun `long query over 24-char boundary with space that needs trimming`() {
        val query = "the quick brown fox jumps" // 25 chars
        val result = truncateWithEllipsis(query, 24)
        // First 24 chars: "the quick brown fox jump", last char is 'p' (no space), no trim needed
        assertThat(result).endsWith("…")
        assertThat(result).startsWith("the quick brown fox jump")
    }
}
