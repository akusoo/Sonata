package com.fadhli.sonata.data.rating

/**
 * STUB (i66-a, tests first). The one place that decides what tapping a star
 * does to a track's rating. Pure, so it is tested with plain values.
 *
 * Contract:
 *  - [nextRating] returns the rating after tapping [tapped] on a track whose
 *    current rating is [current] (null when unrated). Tapping a star other
 *    than the current one sets that star. Tapping the current star returns
 *    null (cleared).
 *  - A [tapped] outside [MIN_STARS]..[MAX_STARS] is rejected with
 *    [IllegalArgumentException], whatever [current] is. It never clears.
 */
object RatingRules {

    const val MIN_STARS = 1
    const val MAX_STARS = 5

    /** The rating after a tap; null means the rating is cleared. Throws [IllegalArgumentException] for an out-of-range star. */
    fun nextRating(current: Int?, tapped: Int): Int? = TODO("RatingRules.nextRating is not implemented yet (i66-a)")
}
