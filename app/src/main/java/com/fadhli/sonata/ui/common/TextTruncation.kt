package com.fadhli.sonata.ui.common

/**
 * Truncates text to fit within a character limit, appending an ellipsis if truncation occurs.
 *
 * Behavior:
 * - If text length <= maxChars, returns text unchanged.
 * - If text length > maxChars, returns the first maxChars characters with trailing whitespace
 *   trimmed, then the ellipsis character U+2026 ("…") appended.
 * - Never cuts a surrogate pair (e.g., an emoji) in half; if the cut would fall between
 *   a high and low surrogate, the high surrogate is dropped.
 * - Empty string returns empty string.
 * - maxChars = 0 with non-empty text returns just "…"; with empty text returns "".
 * - Negative maxChars throws IllegalArgumentException.
 *
 * @param text the string to truncate
 * @param maxChars the maximum number of characters (not including the ellipsis)
 * @return the truncated text, or the original text if it fits
 * @throws IllegalArgumentException if maxChars < 0
 */
internal fun truncateWithEllipsis(text: String, maxChars: Int): String {
    require(maxChars >= 0) { "maxChars must not be negative, got $maxChars" }
    if (text.length <= maxChars) return text

    // Cutting between a high and a low surrogate would leave half an emoji.
    val cut = if (maxChars > 0 && text[maxChars - 1].isHighSurrogate()) maxChars - 1 else maxChars
    return text.substring(0, cut).trimEnd() + ELLIPSIS
}

private const val ELLIPSIS = "\u2026"
