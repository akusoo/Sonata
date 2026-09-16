package com.fadhli.sonata.playback

import androidx.media3.common.Player
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Covers [RepeatMode]'s cycle order and its mapping to/from Media3's `@Player.RepeatMode` ints. */
class RepeatModeTest {

    @Test
    fun `next cycles off to all to one and back to off`() {
        assertThat(RepeatMode.OFF.next()).isEqualTo(RepeatMode.ALL)
        assertThat(RepeatMode.ALL.next()).isEqualTo(RepeatMode.ONE)
        assertThat(RepeatMode.ONE.next()).isEqualTo(RepeatMode.OFF)
    }

    @Test
    fun `toPlayerRepeatMode maps each value to its Media3 constant`() {
        assertThat(RepeatMode.OFF.toPlayerRepeatMode()).isEqualTo(Player.REPEAT_MODE_OFF)
        assertThat(RepeatMode.ALL.toPlayerRepeatMode()).isEqualTo(Player.REPEAT_MODE_ALL)
        assertThat(RepeatMode.ONE.toPlayerRepeatMode()).isEqualTo(Player.REPEAT_MODE_ONE)
    }

    @Test
    fun `fromPlayerRepeatMode maps each Media3 constant back`() {
        assertThat(RepeatMode.fromPlayerRepeatMode(Player.REPEAT_MODE_OFF)).isEqualTo(RepeatMode.OFF)
        assertThat(RepeatMode.fromPlayerRepeatMode(Player.REPEAT_MODE_ALL)).isEqualTo(RepeatMode.ALL)
        assertThat(RepeatMode.fromPlayerRepeatMode(Player.REPEAT_MODE_ONE)).isEqualTo(RepeatMode.ONE)
    }
}
