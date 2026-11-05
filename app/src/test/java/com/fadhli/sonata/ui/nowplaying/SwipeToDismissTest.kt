package com.fadhli.sonata.ui.nowplaying

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SwipeToDismissTest {
    private val threshold = 200f
    private val flingVelocity = 1500f

    @Test
    fun `a drag below the threshold and slow does not dismiss`() {
        assertThat(shouldDismiss(199f, 0f, threshold, flingVelocity)).isFalse()
    }

    @Test
    fun `a drag at the threshold dismisses`() {
        assertThat(shouldDismiss(200f, 0f, threshold, flingVelocity)).isTrue()
    }

    @Test
    fun `a short but fast downward fling dismisses`() {
        assertThat(shouldDismiss(30f, 1500f, threshold, flingVelocity)).isTrue()
    }

    @Test
    fun `a slow short drag does not dismiss`() {
        assertThat(shouldDismiss(30f, 1499f, threshold, flingVelocity)).isFalse()
    }

    @Test
    fun `a fast fling with no downward drag does not dismiss`() {
        assertThat(shouldDismiss(0f, 5000f, threshold, flingVelocity)).isFalse()
    }

    @Test
    fun `an upward drag never dismisses`() {
        assertThat(shouldDismiss(-300f, 5000f, threshold, flingVelocity)).isFalse()
    }

    @Test
    fun `zero does nothing`() {
        assertThat(shouldDismiss(0f, 0f, threshold, flingVelocity)).isFalse()
    }

    @Test
    fun `drag accumulation never goes above zero`() {
        assertThat(clampDismissDrag(-50f)).isEqualTo(0f)
        assertThat(clampDismissDrag(80f)).isEqualTo(80f)
    }

    @Test
    fun `threshold is a quarter of the height but at least the minimum`() {
        assertThat(dismissThresholdPx(heightPx = 2000f, minPx = 150f)).isEqualTo(500f)
        assertThat(dismissThresholdPx(heightPx = 400f, minPx = 150f)).isEqualTo(150f)
    }
}
