package com.fadhli.sonata.data.online

import com.google.common.truth.Truth.assertWithMessage
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The album detail's cover actions (i116-c, decision 1): "change cover" and "remove online cover" appear only when the
 * Online sources switch is on AND the album has no embedded art. An album with its own art never shows them.
 *
 * CONTRACT (stub in data/online/OnlineCoverActions.kt): shouldShowCoverActions(switchOn, hasEmbeddedArt).
 */
class OnlineCoverActionsTest {

    @Test
    fun switchOn_andNoEmbeddedArt_showsTheActions() {
        assertThat(shouldShowCoverActions(switchOn = true, hasEmbeddedArt = false)).isTrue()
    }

    @Test
    fun switchOn_andEmbeddedArt_hidesTheActions_becauseTheAlbumHasItsOwnArt() {
        assertThat(shouldShowCoverActions(switchOn = true, hasEmbeddedArt = true)).isFalse()
    }

    @Test
    fun switchOff_hidesTheActions_whateverTheArt() {
        assertThat(shouldShowCoverActions(switchOn = false, hasEmbeddedArt = false)).isFalse()
        assertThat(shouldShowCoverActions(switchOn = false, hasEmbeddedArt = true)).isFalse()
    }

    @Test
    fun truthTable_onlySwitchOnWithoutEmbeddedArtShowsThem() {
        listOf(false, true).forEach { switchOn ->
            listOf(false, true).forEach { hasEmbeddedArt ->
                assertWithMessage("switch=$switchOn embedded=$hasEmbeddedArt")
                    .that(shouldShowCoverActions(switchOn, hasEmbeddedArt))
                    .isEqualTo(switchOn && !hasEmbeddedArt)
            }
        }
    }
}
