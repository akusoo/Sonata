package com.fadhli.sonata.playback

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PendingActionTest {

    @Test
    fun `nothing offered runs nothing`() {
        assertThat(PendingAction().runAndClear()).isFalse()
    }

    @Test
    fun `an offered action runs once`() {
        val pending = PendingAction()
        var runs = 0
        pending.offer { runs++ }

        assertThat(pending.runAndClear()).isTrue()
        assertThat(pending.runAndClear()).isFalse()
        assertThat(runs).isEqualTo(1)
    }

    @Test
    fun `the latest offer wins`() {
        val pending = PendingAction()
        val log = mutableListOf<String>()
        pending.offer { log += "first" }
        pending.offer { log += "second" }

        pending.runAndClear()

        assertThat(log).containsExactly("second")
    }

    @Test
    fun `clear forgets the action without running it`() {
        val pending = PendingAction()
        var runs = 0
        pending.offer { runs++ }

        pending.clear()

        assertThat(pending.runAndClear()).isFalse()
        assertThat(runs).isEqualTo(0)
    }

    @Test
    fun `an action may offer another while it runs and that one is kept`() {
        val pending = PendingAction()
        val log = mutableListOf<String>()
        pending.offer {
            log += "outer"
            pending.offer { log += "inner" }
        }

        pending.runAndClear()
        assertThat(log).containsExactly("outer")
        pending.runAndClear()
        assertThat(log).containsExactly("outer", "inner").inOrder()
    }
}
