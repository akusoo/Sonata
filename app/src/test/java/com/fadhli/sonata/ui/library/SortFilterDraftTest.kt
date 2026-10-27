package com.fadhli.sonata.ui.library

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SortFilterDraftTest {

    @Test
    fun `the default draft is title, default direction, favorites off`() {
        val draft = SortFilterDraft()
        assertThat(draft.sortOrder).isEqualTo(SortOrder.TITLE)
        assertThat(draft.direction).isEqualTo(SortDirection.DEFAULT)
        assertThat(draft.favoritesOnly).isFalse()
    }

    @Test
    fun `reset puts everything back to the defaults`() {
        val draft = SortFilterDraft(SortOrder.DURATION, SortDirection.REVERSED, favoritesOnly = true)
        assertThat(draft.reset()).isEqualTo(SortFilterDraft())
    }

    @Test
    fun `reset of a default draft changes nothing`() {
        assertThat(SortFilterDraft().reset()).isEqualTo(SortFilterDraft())
    }

    @Test
    fun `a default draft is not modified`() {
        assertThat(SortFilterDraft().isModified()).isFalse()
    }

    @Test
    fun `changing any one choice makes the draft modified`() {
        assertThat(SortFilterDraft(sortOrder = SortOrder.ARTIST).isModified()).isTrue()
        assertThat(SortFilterDraft(direction = SortDirection.REVERSED).isModified()).isTrue()
        assertThat(SortFilterDraft(favoritesOnly = true).isModified()).isTrue()
    }

    // ========== Minimum rating (i66-b) ==========

    @Test
    fun `the default draft has no minimum rating`() {
        assertThat(SortFilterDraft().minRating).isNull()
    }

    @Test
    fun `reset clears a minimum rating`() {
        assertThat(SortFilterDraft(minRating = 3).reset()).isEqualTo(SortFilterDraft())
    }

    @Test
    fun `reset clears a minimum rating together with the other choices`() {
        val draft = SortFilterDraft(SortOrder.RATING, SortDirection.REVERSED, favoritesOnly = true, minRating = 4)

        assertThat(draft.reset()).isEqualTo(SortFilterDraft())
    }

    @Test
    fun `a minimum rating on its own makes the draft modified`() {
        assertThat(SortFilterDraft(minRating = 3).isModified()).isTrue()
    }

    @Test
    fun `a minimum rating of off is not a modification`() {
        assertThat(SortFilterDraft(minRating = null).isModified()).isFalse()
    }

    @Test
    fun `the rating sort order is a modification`() {
        assertThat(SortFilterDraft(sortOrder = SortOrder.RATING).isModified()).isTrue()
    }

    @Test
    fun `after reset a draft whose only change was a minimum rating is no longer modified`() {
        assertThat(SortFilterDraft(minRating = 2).reset().isModified()).isFalse()
    }
}
