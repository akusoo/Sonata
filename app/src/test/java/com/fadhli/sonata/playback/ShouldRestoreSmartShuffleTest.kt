package com.fadhli.sonata.playback

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ShouldRestoreSmartShuffleTest {

    @Test
    fun `restores only when smart shuffle was on and the Media3 flag was off`() {
        assertThat(shouldRestoreSmartShuffle(smartShuffleEnabled = true, media3ShuffleEnabled = false)).isTrue()
        assertThat(shouldRestoreSmartShuffle(smartShuffleEnabled = true, media3ShuffleEnabled = true)).isFalse()
        assertThat(shouldRestoreSmartShuffle(smartShuffleEnabled = false, media3ShuffleEnabled = false)).isFalse()
        assertThat(shouldRestoreSmartShuffle(smartShuffleEnabled = false, media3ShuffleEnabled = true)).isFalse()
    }
}
