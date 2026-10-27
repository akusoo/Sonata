package com.fadhli.sonata.ui.collection

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The [AutoCollection] declarations (i53-b). The Lists "auto" section draws one row per entry in declaration order, so
 * the order is part of the contract: recently added, never played, most played. The route key is the `{kind}` segment
 * of `autoCollection/{kind}`, matched exactly.
 *
 * These pin a declaration, so they pass as soon as the enum has the value in the right place. They are not
 * behavior tests: the red tests for this slice are in `SelectNeverPlayedTest` and `AutoCollectionViewModelTest`.
 */
class AutoCollectionTest {

    @Test
    fun `the Lists order is recently added, never played, most played`() {
        assertThat(AutoCollection.entries)
            .containsExactly(AutoCollection.RECENTLY_ADDED, AutoCollection.NEVER_PLAYED, AutoCollection.MOST_PLAYED)
            .inOrder()
    }

    @Test
    fun `never played has the neverPlayed route key`() {
        assertThat(AutoCollection.NEVER_PLAYED.routeKey).isEqualTo("neverPlayed")
    }

    @Test
    fun `fromRouteKey finds never played and matches the key exactly`() {
        assertThat(AutoCollection.fromRouteKey("neverPlayed")).isEqualTo(AutoCollection.NEVER_PLAYED)
        assertThat(AutoCollection.fromRouteKey("neverplayed")).isNull()
        assertThat(AutoCollection.fromRouteKey(null)).isNull()
    }

    @Test
    fun `route keys are unique`() {
        val keys = AutoCollection.entries.map { it.routeKey }
        assertThat(keys).containsNoDuplicates()
    }
}
