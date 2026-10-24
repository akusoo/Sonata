package com.fadhli.sonata.playback

import com.fadhli.sonata.data.listen.ListenSource
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The transition-time source rule: a USER tag (the track the user tapped) only counts for a
 * transition that is not AUTO or REPEAT, so a repeat-all loop back to a tapped track is QUEUE.
 * A SMART_SHUFFLE tag counts for any reason. No tag is QUEUE.
 */
class ResolveListenSourceTest {

    @Test
    fun `a USER tag on a non-automatic transition stays USER`() {
        assertThat(resolveListenSource(tag = ListenSource.USER, transitionReasonIsAutoOrRepeat = false))
            .isEqualTo(ListenSource.USER)
    }

    @Test
    fun `a USER tag reached by auto-advance becomes QUEUE`() {
        assertThat(resolveListenSource(tag = ListenSource.USER, transitionReasonIsAutoOrRepeat = true))
            .isEqualTo(ListenSource.QUEUE)
    }

    @Test
    fun `a SMART_SHUFFLE tag counts for a non-automatic transition`() {
        assertThat(resolveListenSource(tag = ListenSource.SMART_SHUFFLE, transitionReasonIsAutoOrRepeat = false))
            .isEqualTo(ListenSource.SMART_SHUFFLE)
    }

    @Test
    fun `a SMART_SHUFFLE tag counts even for an automatic or repeat transition`() {
        assertThat(resolveListenSource(tag = ListenSource.SMART_SHUFFLE, transitionReasonIsAutoOrRepeat = true))
            .isEqualTo(ListenSource.SMART_SHUFFLE)
    }

    @Test
    fun `a QUEUE tag stays QUEUE whatever the reason`() {
        assertThat(resolveListenSource(tag = ListenSource.QUEUE, transitionReasonIsAutoOrRepeat = false))
            .isEqualTo(ListenSource.QUEUE)
        assertThat(resolveListenSource(tag = ListenSource.QUEUE, transitionReasonIsAutoOrRepeat = true))
            .isEqualTo(ListenSource.QUEUE)
    }

    @Test
    fun `no tag is QUEUE whatever the reason`() {
        assertThat(resolveListenSource(tag = null, transitionReasonIsAutoOrRepeat = false))
            .isEqualTo(ListenSource.QUEUE)
        assertThat(resolveListenSource(tag = null, transitionReasonIsAutoOrRepeat = true))
            .isEqualTo(ListenSource.QUEUE)
    }
}
