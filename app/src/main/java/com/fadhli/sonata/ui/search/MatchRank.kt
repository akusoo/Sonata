package com.fadhli.sonata.ui.search

// 3c-14 CONTRACT STUB. The enum is the contract (declared best-first, so
// `ordinal` sorts best to worst); the function body throws until implemented.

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
 * with the query trimmed. A blank query matches nothing.
 */
internal fun matchRank(text: String, query: String): MatchRank? =
    throw NotImplementedError("3c-14 stub: matchRank")
