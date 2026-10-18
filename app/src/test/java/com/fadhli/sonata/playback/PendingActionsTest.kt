package com.fadhli.sonata.playback

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PendingActionsTest {

    @Test
    fun `nothing pending runs nothing and returns false`() {
        assertThat(PendingActions().runAndClear()).isFalse()
    }

    @Test
    fun `several appended actions all run once, in order`() {
        val pending = PendingActions()
        val log = mutableListOf<String>()
        pending.append { log += "a" }
        pending.append { log += "b" }
        pending.append { log += "c" }

        assertThat(pending.runAndClear()).isTrue()

        assertThat(log).containsExactly("a", "b", "c").inOrder()
    }

    @Test
    fun `replaceAll drops earlier appends and later appends still run after it`() {
        val pending = PendingActions()
        val log = mutableListOf<String>()
        pending.append { log += "dropped-1" }
        pending.append { log += "dropped-2" }

        pending.replaceAll { log += "replace" }
        pending.append { log += "after" }

        pending.runAndClear()

        assertThat(log).containsExactly("replace", "after").inOrder()
    }

    @Test
    fun `two replaceAll calls leave only the last one to run`() {
        val pending = PendingActions()
        val log = mutableListOf<String>()
        pending.replaceAll { log += "first" }
        pending.replaceAll { log += "second" }

        pending.runAndClear()

        assertThat(log).containsExactly("second")
    }

    @Test
    fun `clear forgets everything without running it`() {
        val pending = PendingActions()
        var runs = 0
        pending.append { runs++ }
        pending.replaceAll { runs++ }
        pending.append { runs++ }

        pending.clear()

        assertThat(pending.runAndClear()).isFalse()
        assertThat(runs).isEqualTo(0)
    }

    @Test
    fun `each action runs exactly once across two runAndClear calls`() {
        val pending = PendingActions()
        val log = mutableListOf<String>()
        pending.append { log += "a" }
        pending.append { log += "b" }

        assertThat(pending.runAndClear()).isTrue()
        assertThat(pending.runAndClear()).isFalse()

        assertThat(log).containsExactly("a", "b").inOrder()
    }

    @Test
    fun `an action appended while the queue runs is kept for the next run and not run twice`() {
        val pending = PendingActions()
        val log = mutableListOf<String>()
        pending.append {
            log += "outer"
            pending.append { log += "inner" }
        }

        pending.runAndClear()
        assertThat(log).containsExactly("outer")

        assertThat(pending.runAndClear()).isTrue()
        assertThat(log).containsExactly("outer", "inner").inOrder()

        assertThat(pending.runAndClear()).isFalse()
        assertThat(log).containsExactly("outer", "inner").inOrder()
    }

    @Test
    fun `replaceAll during a run is kept for the next run and not run in this one`() {
        val pending = PendingActions()
        val log = mutableListOf<String>()
        pending.append {
            log += "outer"
            pending.replaceAll { log += "replacement" }
        }
        pending.append { log += "sibling" }

        pending.runAndClear()
        assertThat(log).containsExactly("outer", "sibling").inOrder()

        pending.runAndClear()
        assertThat(log).containsExactly("outer", "sibling", "replacement").inOrder()
    }
}
