package com.fadhli.sonata.playback

/**
 * Coarse genre families for weighted smart shuffle (i67-a). CONTRACT STUB: the declaration order below is the match
 * order of the keyword table (the first family whose keyword matches wins), and [familyOf] is TODO.
 *
 * Keyword table (to be written in `familyOf`'s implementation, see docs/handoffs/i67-a-weighted-smart-shuffle.md):
 * ROCK, POP, HIPHOP_RNB, ELECTRONIC, JAZZ_BLUES, CLASSICAL_SOUNDTRACK, FOLK_ACOUSTIC; anything else is OTHER.
 */
internal enum class SmartShuffleFamily {
    ROCK,
    POP,
    HIPHOP_RNB,
    ELECTRONIC,
    JAZZ_BLUES,
    CLASSICAL_SOUNDTRACK,
    FOLK_ACOUSTIC,
    OTHER,
}

/**
 * The family of [genre] (case-insensitive). Null when the track has no genre, where blank counts as no genre.
 * OTHER when the genre matches no keyword. STUB: TODO.
 */
internal fun familyOf(genre: String?): SmartShuffleFamily? = TODO("i67-a: keyword table, first family in enum order wins")
