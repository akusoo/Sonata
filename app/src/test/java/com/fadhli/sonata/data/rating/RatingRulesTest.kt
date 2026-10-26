package com.fadhli.sonata.data.rating

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/**
 * [RatingRules.nextRating] is the whole tap rule (i66-a decision 2), pure, so these
 * run on plain values with no Room, no MockK and no Robolectric.
 */
class RatingRulesTest {

    @Test
    fun `the star range is one to five`() {
        assertThat(RatingRules.MIN_STARS).isEqualTo(1)
        assertThat(RatingRules.MAX_STARS).isEqualTo(5)
    }

    @Test
    fun `tapping a star on an unrated track sets that star`() {
        assertThat(RatingRules.nextRating(current = null, tapped = 3)).isEqualTo(3)
    }

    @Test
    fun `tapping a different star replaces the rating, up or down`() {
        assertThat(RatingRules.nextRating(current = 3, tapped = 5)).isEqualTo(5)
        assertThat(RatingRules.nextRating(current = 5, tapped = 1)).isEqualTo(1)
        assertThat(RatingRules.nextRating(current = 1, tapped = 4)).isEqualTo(4)
    }

    @Test
    fun `tapping the current star clears the rating`() {
        assertThat(RatingRules.nextRating(current = 3, tapped = 3)).isNull()
    }

    @Test
    fun `tapping the current star clears it at the ends of the range too`() {
        assertThat(RatingRules.nextRating(current = 1, tapped = 1)).isNull()
        assertThat(RatingRules.nextRating(current = 5, tapped = 5)).isNull()
    }

    @Test
    fun `an out-of-range star is rejected, whatever the current rating`() {
        val outOfRange = listOf(0, -1, 6, Int.MAX_VALUE, Int.MIN_VALUE)
        // A rejected tap must throw. It must not clear a rating that happens to share the value.
        val currents: List<Int?> = listOf(null, 1, 3, 5)

        outOfRange.forEach { star ->
            currents.forEach { current ->
                // A non-throwing call gives a null exception, which fails isInstanceOf with a clear message.
                assertWithMessage("current=$current, tapped=$star")
                    .that(runCatching { RatingRules.nextRating(current, star) }.exceptionOrNull())
                    .isInstanceOf(IllegalArgumentException::class.java)
            }
        }
    }
}
