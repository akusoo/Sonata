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
}
