package com.fadhli.sonata.ui.library

import androidx.annotation.StringRes
import com.fadhli.sonata.R
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Covers [showEntryLine] and [sortIndicatorSpec] pure logic.
 *
 * [showEntryLine] is true iff any non-default state is active: the favorites
 * filter is on, or the sort order is not TITLE, or the sort direction is not
 * DEFAULT. [sortIndicatorSpec] maps (SortOrder, SortDirection) pairs to the
 * string resource IDs for display.
 */
class LibraryFilterEntryTest {

    // ========== showEntryLine ==========

    @Test
    fun `showEntryLine returns false when all states are default`() {
        val result = showEntryLine(
            favoritesOnly = false,
            sortOrder = SortOrder.TITLE,
            sortDirection = SortDirection.DEFAULT,
            minRating = null,
        )

        assertThat(result).isFalse()
    }

    @Test
    fun `showEntryLine returns true when favoritesOnly is true`() {
        val result = showEntryLine(
            favoritesOnly = true,
            sortOrder = SortOrder.TITLE,
            sortDirection = SortDirection.DEFAULT,
            minRating = null,
        )

        assertThat(result).isTrue()
    }

    @Test
    fun `showEntryLine returns true when sortOrder is not TITLE`() {
        val result = showEntryLine(
            favoritesOnly = false,
            sortOrder = SortOrder.ARTIST,
            sortDirection = SortDirection.DEFAULT,
            minRating = null,
        )

        assertThat(result).isTrue()
    }

    @Test
    fun `showEntryLine returns true when sortDirection is REVERSED`() {
        val result = showEntryLine(
            favoritesOnly = false,
            sortOrder = SortOrder.TITLE,
            sortDirection = SortDirection.REVERSED,
            minRating = null,
        )

        assertThat(result).isTrue()
    }

    @Test
    fun `showEntryLine returns true when multiple non-defaults are active`() {
        val result = showEntryLine(
            favoritesOnly = true,
            sortOrder = SortOrder.DURATION,
            sortDirection = SortDirection.REVERSED,
            minRating = null,
        )

        assertThat(result).isTrue()
    }

    @Test
    fun `showEntryLine returns true for all SortOrder values except default`() {
        for (order in SortOrder.values()) {
            if (order == SortOrder.TITLE) continue // skip default
            val result = showEntryLine(
                favoritesOnly = false,
                sortOrder = order,
                sortDirection = SortDirection.DEFAULT,
                minRating = null,
            )
            assertThat(result).isTrue()
        }
    }

    @Test
    fun `showEntryLine returns true for REVERSED direction on all sort orders`() {
        for (order in SortOrder.values()) {
            val result = showEntryLine(
                favoritesOnly = false,
                sortOrder = order,
                sortDirection = SortDirection.REVERSED,
                minRating = null,
            )
            assertThat(result).isTrue()
        }
    }

    // ========== showEntryLine: minimum rating (i66-b) ==========

    @Test
    fun `showEntryLine returns true when a minimum rating is set`() {
        val result = showEntryLine(
            favoritesOnly = false,
            sortOrder = SortOrder.TITLE,
            sortDirection = SortDirection.DEFAULT,
            minRating = 3,
        )

        assertThat(result).isTrue()
    }

    @Test
    fun `showEntryLine returns true for every minimum rating from 1 to 5`() {
        for (rating in 1..5) {
            val result = showEntryLine(
                favoritesOnly = false,
                sortOrder = SortOrder.TITLE,
                sortDirection = SortDirection.DEFAULT,
                minRating = rating,
            )
            assertThat(result).isTrue()
        }
    }

    @Test
    fun `showEntryLine returns false when the minimum rating is off`() {
        val result = showEntryLine(
            favoritesOnly = false,
            sortOrder = SortOrder.TITLE,
            sortDirection = SortDirection.DEFAULT,
            minRating = null,
        )

        assertThat(result).isFalse()
    }

    // ========== sortIndicatorSpec ==========

    @Test
    fun `sortIndicatorSpec TITLE + DEFAULT returns title field + az direction`() {
        val result = sortIndicatorSpec(SortOrder.TITLE, SortDirection.DEFAULT)

        assertThat(result.fieldRes).isEqualTo(R.string.sort_indicator_field_title)
        assertThat(result.directionRes).isEqualTo(R.string.sort_indicator_dir_az)
    }

    @Test
    fun `sortIndicatorSpec TITLE + REVERSED returns title field + za direction`() {
        val result = sortIndicatorSpec(SortOrder.TITLE, SortDirection.REVERSED)

        assertThat(result.fieldRes).isEqualTo(R.string.sort_indicator_field_title)
        assertThat(result.directionRes).isEqualTo(R.string.sort_indicator_dir_za)
    }

    @Test
    fun `sortIndicatorSpec ARTIST + DEFAULT returns artist field + az direction`() {
        val result = sortIndicatorSpec(SortOrder.ARTIST, SortDirection.DEFAULT)

        assertThat(result.fieldRes).isEqualTo(R.string.sort_indicator_field_artist)
        assertThat(result.directionRes).isEqualTo(R.string.sort_indicator_dir_az)
    }

    @Test
    fun `sortIndicatorSpec ARTIST + REVERSED returns artist field + za direction`() {
        val result = sortIndicatorSpec(SortOrder.ARTIST, SortDirection.REVERSED)

        assertThat(result.fieldRes).isEqualTo(R.string.sort_indicator_field_artist)
        assertThat(result.directionRes).isEqualTo(R.string.sort_indicator_dir_za)
    }

    @Test
    fun `sortIndicatorSpec ALBUM + DEFAULT returns album field + az direction`() {
        val result = sortIndicatorSpec(SortOrder.ALBUM, SortDirection.DEFAULT)

        assertThat(result.fieldRes).isEqualTo(R.string.sort_indicator_field_album)
        assertThat(result.directionRes).isEqualTo(R.string.sort_indicator_dir_az)
    }

    @Test
    fun `sortIndicatorSpec ALBUM + REVERSED returns album field + za direction`() {
        val result = sortIndicatorSpec(SortOrder.ALBUM, SortDirection.REVERSED)

        assertThat(result.fieldRes).isEqualTo(R.string.sort_indicator_field_album)
        assertThat(result.directionRes).isEqualTo(R.string.sort_indicator_dir_za)
    }

    @Test
    fun `sortIndicatorSpec DATE_ADDED + DEFAULT returns date_added field + newest direction`() {
        val result = sortIndicatorSpec(SortOrder.DATE_ADDED, SortDirection.DEFAULT)

        assertThat(result.fieldRes).isEqualTo(R.string.sort_indicator_field_date_added)
        assertThat(result.directionRes).isEqualTo(R.string.sort_indicator_dir_newest)
    }

    @Test
    fun `sortIndicatorSpec DATE_ADDED + REVERSED returns date_added field + oldest direction`() {
        val result = sortIndicatorSpec(SortOrder.DATE_ADDED, SortDirection.REVERSED)

        assertThat(result.fieldRes).isEqualTo(R.string.sort_indicator_field_date_added)
        assertThat(result.directionRes).isEqualTo(R.string.sort_indicator_dir_oldest)
    }

    @Test
    fun `sortIndicatorSpec DURATION + DEFAULT returns duration field + shortest direction`() {
        val result = sortIndicatorSpec(SortOrder.DURATION, SortDirection.DEFAULT)

        assertThat(result.fieldRes).isEqualTo(R.string.sort_indicator_field_duration)
        assertThat(result.directionRes).isEqualTo(R.string.sort_indicator_dir_shortest)
    }

    @Test
    fun `sortIndicatorSpec DURATION + REVERSED returns duration field + longest direction`() {
        val result = sortIndicatorSpec(SortOrder.DURATION, SortDirection.REVERSED)

        assertThat(result.fieldRes).isEqualTo(R.string.sort_indicator_field_duration)
        assertThat(result.directionRes).isEqualTo(R.string.sort_indicator_dir_longest)
    }

    @Test
    fun `sortIndicatorSpec REVERSED differs from DEFAULT for every sort order`() {
        for (order in SortOrder.values()) {
            val defaultSpec = sortIndicatorSpec(order, SortDirection.DEFAULT)
            val reversedSpec = sortIndicatorSpec(order, SortDirection.REVERSED)

            assertThat(reversedSpec.directionRes)
                .isNotEqualTo(defaultSpec.directionRes)
        }
    }

    @Test
    fun `sortIndicatorSpec fieldRes is constant across directions for each sort order`() {
        for (order in SortOrder.values()) {
            val defaultSpec = sortIndicatorSpec(order, SortDirection.DEFAULT)
            val reversedSpec = sortIndicatorSpec(order, SortDirection.REVERSED)

            assertThat(reversedSpec.fieldRes)
                .isEqualTo(defaultSpec.fieldRes)
        }
    }

    // ========== sortIndicatorSpec: rating (i66-b) ==========

    @Test
    fun `sortIndicatorSpec RATING + DEFAULT returns rating field + highest direction`() {
        val result = sortIndicatorSpec(SortOrder.RATING, SortDirection.DEFAULT)

        assertThat(result.fieldRes).isEqualTo(R.string.sort_indicator_field_rating)
        assertThat(result.directionRes).isEqualTo(R.string.sort_indicator_dir_highest)
    }

    @Test
    fun `sortIndicatorSpec RATING + REVERSED returns rating field + lowest direction`() {
        val result = sortIndicatorSpec(SortOrder.RATING, SortDirection.REVERSED)

        assertThat(result.fieldRes).isEqualTo(R.string.sort_indicator_field_rating)
        assertThat(result.directionRes).isEqualTo(R.string.sort_indicator_dir_lowest)
    }
}
