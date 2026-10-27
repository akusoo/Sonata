package com.fadhli.sonata.playback

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Covers [shouldAutoPlay] (i51-a): the auto-play-on-headset decision. The baseline is a real
 * none -> headset transition with every other rule satisfied; each test flips exactly one input,
 * so the answer flips because of that one rule.
 */
class ShouldAutoPlayTest {

    @Test
    fun `plays on a none to headset transition when every rule is satisfied`() {
        assertThat(allRulesSatisfied().decide()).isTrue()
    }

    @Test
    fun `does not play when the preference is off`() {
        assertThat(allRulesSatisfied().copy(enabled = false).decide()).isFalse()
    }

    @Test
    fun `does not play when no headset is connected now`() {
        // Nothing connected before or after: no transition, nothing to resume onto.
        assertThat(allRulesSatisfied().copy(headsetWasConnected = false, headsetIsConnected = false).decide()).isFalse()
    }

    @Test
    fun `does not play when a headset was already connected, so a second device is not a transition`() {
        // Bluetooth or a second headset added while one is already connected.
        assertThat(allRulesSatisfied().copy(headsetWasConnected = true, headsetIsConnected = true).decide()).isFalse()
    }

    @Test
    fun `does not play on a headset disconnect`() {
        assertThat(allRulesSatisfied().copy(headsetWasConnected = true, headsetIsConnected = false).decide()).isFalse()
    }

    @Test
    fun `does not play when the queue is empty`() {
        assertThat(allRulesSatisfied().copy(queueSize = 0).decide()).isFalse()
    }

    @Test
    fun `plays when the queue has exactly one item`() {
        assertThat(allRulesSatisfied().copy(queueSize = 1).decide()).isTrue()
    }

    @Test
    fun `does not play when Sonata is already playing`() {
        assertThat(allRulesSatisfied().copy(isPlaying = true).decide()).isFalse()
    }

    @Test
    fun `does not play when another app is playing audio`() {
        assertThat(allRulesSatisfied().copy(otherAppPlaying = true).decide()).isFalse()
    }

    private data class Inputs(
        val enabled: Boolean,
        val headsetWasConnected: Boolean,
        val headsetIsConnected: Boolean,
        val queueSize: Int,
        val isPlaying: Boolean,
        val otherAppPlaying: Boolean,
    ) {
        fun decide(): Boolean = shouldAutoPlay(
            enabled = enabled,
            headsetWasConnected = headsetWasConnected,
            headsetIsConnected = headsetIsConnected,
            queueSize = queueSize,
            isPlaying = isPlaying,
            otherAppPlaying = otherAppPlaying,
        )
    }

    private fun allRulesSatisfied() = Inputs(
        enabled = true,
        headsetWasConnected = false,
        headsetIsConnected = true,
        queueSize = 5,
        isPlaying = false,
        otherAppPlaying = false,
    )
}
