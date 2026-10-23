package com.fadhli.sonata.ui.nowplaying

import com.google.common.truth.Truth.assertThat
import kotlin.math.abs
import org.junit.Test

/**
 * Pure tests for the artwork rock's phase-to-angle function (3c-13 item 5). The phase is seconds of playing
 * time, so pausing freezes it and resuming continues from the same angle.
 */
class ArtworkWobbleTest {

    private val tol = 1e-3f
    private val fullCycle = 2 * WOBBLE_HALF_CYCLE_SECONDS

    @Test
    fun `phase zero starts at minus two degrees`() {
        assertThat(wobbleAngle(0f)).isWithin(tol).of(-WOBBLE_DEGREES)
    }

    @Test
    fun `six seconds in it is at plus two degrees, the other end of the rock`() {
        assertThat(wobbleAngle(WOBBLE_HALF_CYCLE_SECONDS)).isWithin(tol).of(WOBBLE_DEGREES)
    }

    @Test
    fun `stays within plus or minus two degrees for any phase`() {
        var phase = -3 * fullCycle
        while (phase < 3 * fullCycle) {
            val angle = wobbleAngle(phase)
            assertThat(angle).isAtLeast(-WOBBLE_DEGREES - tol)
            assertThat(angle).isAtMost(WOBBLE_DEGREES + tol)
            phase += 0.05f
        }
    }

    @Test
    fun `reaches both ends of the rock in the first half cycle`() {
        var lowest = Float.MAX_VALUE
        var highest = -Float.MAX_VALUE
        var phase = 0f
        while (phase <= WOBBLE_HALF_CYCLE_SECONDS) {
            lowest = minOf(lowest, wobbleAngle(phase))
            highest = maxOf(highest, wobbleAngle(phase))
            phase += 0.05f
        }
        assertThat(lowest).isWithin(0.01f).of(-WOBBLE_DEGREES)
        assertThat(highest).isWithin(0.01f).of(WOBBLE_DEGREES)
    }

    @Test
    fun `is continuous, so small steps of phase give small steps of angle`() {
        // At full speed the rock moves about 1 degree per second; a 60fps frame is well under 0.05 degrees.
        var phase = -2f
        var previous = wobbleAngle(phase)
        while (phase < 2 * fullCycle) {
            phase += 1f / 60f
            val angle = wobbleAngle(phase)
            assertThat(abs(angle - previous)).isAtMost(0.05f)
            previous = angle
        }
    }

    @Test
    fun `repeats every twelve seconds, including for negative phases`() {
        for (phase in listOf(-5.5f, 0f, 1.3f, 4.7f, 6f, 9.9f)) {
            assertThat(wobbleAngle(phase + fullCycle)).isWithin(tol).of(wobbleAngle(phase))
            assertThat(wobbleAngle(phase - fullCycle)).isWithin(tol).of(wobbleAngle(phase))
        }
    }

    @Test
    fun `reverses symmetrically about the six second turn`() {
        for (x in listOf(0.5f, 1.7f, 3f, 5.2f)) {
            assertThat(wobbleAngle(WOBBLE_HALF_CYCLE_SECONDS - x))
                .isWithin(tol).of(wobbleAngle(WOBBLE_HALF_CYCLE_SECONDS + x))
        }
    }

    @Test
    fun `eases in and out, so it is slow at the turns and not a linear sweep`() {
        // A linear 4-degree sweep over 6s covers about 0.067 degrees in its first tenth of a second; the ease covers far less.
        assertThat(abs(wobbleAngle(0.1f) - (-WOBBLE_DEGREES))).isLessThan(0.01f)
        assertThat(abs(wobbleAngle(WOBBLE_HALF_CYCLE_SECONDS - 0.1f) - WOBBLE_DEGREES)).isLessThan(0.01f)
    }
}
