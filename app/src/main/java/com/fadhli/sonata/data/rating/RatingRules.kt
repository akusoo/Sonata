package com.fadhli.sonata.data.rating

/**
 * The one place that decides what tapping a star does to a track's rating (i66-a decision 2).
 * Pure, so it is tested with plain values.
 */
object RatingRules {

    const val MIN_STARS = 1
    const val MAX_STARS = 5

    /**
     * The rating after tapping [tapped] on a track whose rating is [current] (null when unrated).
     * A different star sets that star; the current star clears the rating (null).
     * Throws [IllegalArgumentException] for a [tapped] outside [MIN_STARS]..[MAX_STARS], whatever [current] is.
     */
    fun nextRating(current: Int?, tapped: Int): Int? {
        require(tapped in MIN_STARS..MAX_STARS) { "star must be $MIN_STARS..$MAX_STARS, was $tapped" }
        return if (tapped == current) null else tapped
    }
}
