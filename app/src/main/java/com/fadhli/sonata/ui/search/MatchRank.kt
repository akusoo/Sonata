package com.fadhli.sonata.ui.search

/**
 * How well a search result's name matches the query, best first. Sorting
 * ascending by [ordinal] puts the strongest match first.
 */
enum class MatchRank {
    /** The whole name equals the query (case-insensitive). */
    EXACT,

    /** The name starts with the query. */
    PREFIX,

    /** A word inside the name starts with the query. */
    WORD_PREFIX,

    /** The query appears somewhere inside the name. */
    CONTAINS,
}

/**
 * Rank of [query] within [text], or null when it does not match at all. Case-insensitive,
 * with the query trimmed. A blank query matches nothing. A "word" starts after any
 * character that is not a letter or digit ("AC/DC" has words "AC" and "DC").
 */
internal fun matchRank(text: String, query: String): MatchRank? {
    val q = query.trim()
    if (q.isEmpty()) return null
    if (text.equals(q, ignoreCase = true)) return MatchRank.EXACT
    if (text.startsWith(q, ignoreCase = true)) return MatchRank.PREFIX
    var index = text.indexOf(q, ignoreCase = true)
    if (index < 0) return null
    while (index >= 0) {
        if (!text[index - 1].isLetterOrDigit()) return MatchRank.WORD_PREFIX
        index = text.indexOf(q, index + 1, ignoreCase = true)
    }
    return MatchRank.CONTAINS
}
