package com.fadhli.sonata.ui.nowplaying

import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The play/pause touch target is bigger than the circle drawn in it, so the
 * circle's edge is `(target - circle) / 2` inside the target's. The offset must
 * put the CIRCLE's edge at the screen margin, and (unlike the padding it
 * replaces) may not be negative-padding: Modifier.padding throws on that.
 */
class PlayPauseOffsetTest {

    @Test
    fun `original 48dp target and 24dp circle shift 10dp left`() {
        // (48 - 24) / 2 = 12dp of air; 22dp margin - 12dp = 10dp inside the screen edge.
        assertThat(playPauseOffset(22.dp, 48.dp, 24.dp)).isEqualTo((-10).dp)
    }

    @Test
    fun `doubled 96dp target and 48dp circle shift 2dp right, past the screen edge`() {
        // (96 - 48) / 2 = 24dp of air, more than the 22dp margin: the target reaches 2dp past the edge.
        assertThat(playPauseOffset(22.dp, 96.dp, 48.dp)).isEqualTo(2.dp)
    }

    @Test
    fun `1_5x 72dp target and 36dp circle shift 4dp left, inside the margin`() {
        // (72 - 36) / 2 = 18dp of air; 22dp margin - 18dp = 4dp inside the screen edge.
        assertThat(playPauseOffset(22.dp, 72.dp, 36.dp)).isEqualTo((-4).dp)
    }

    @Test
    fun `1_4x 67_2dp target and 33_6dp circle shift 5_2dp left, inside the margin`() {
        // (67.2 - 33.6) / 2 = 16.8dp of air; 22dp margin - 16.8dp = 5.2dp inside the screen edge.
        // Fractional dp: compare with a tolerance, not exact float equality.
        assertThat(playPauseOffset(22.dp, 67.2.dp, 33.6.dp).value).isWithin(0.001f).of(-5.2f)
    }

    @Test
    fun `a target exactly as big as the circle sits the full margin inside the edge`() {
        assertThat(playPauseOffset(22.dp, 48.dp, 48.dp)).isEqualTo((-22).dp)
    }

    @Test
    fun `air equal to the margin needs no shift`() {
        // (70 - 26) / 2 = 22
        assertThat(playPauseOffset(22.dp, 70.dp, 26.dp)).isEqualTo(0.dp)
    }

    @Test
    fun `a zero margin puts the circle edge on the screen edge`() {
        assertThat(playPauseOffset(0.dp, 96.dp, 48.dp)).isEqualTo(24.dp)
    }
}
