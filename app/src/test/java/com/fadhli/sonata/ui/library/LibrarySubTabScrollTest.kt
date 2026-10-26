package com.fadhli.sonata.ui.library

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The sub-tab row scrolls horizontally when its labels do not fit. [subTabRevealScroll] decides where the
 * row goes so the selected tab is fully on screen after a programmatic select. All values are px in the
 * row's content coordinates.
 */
class LibrarySubTabScrollTest {

    @Test
    fun `a fully visible tab leaves the scroll where it is`() {
        assertThat(subTabRevealScroll(tabStart = 100, tabEnd = 150, currentScroll = 0, viewportWidth = 390, maxScroll = 200))
            .isEqualTo(0)
    }

    @Test
    fun `a tab that ends exactly at the viewport edge is visible`() {
        assertThat(subTabRevealScroll(tabStart = 340, tabEnd = 390, currentScroll = 0, viewportWidth = 390, maxScroll = 200))
            .isEqualTo(0)
    }

    @Test
    fun `a tab cut off on the right scrolls just far enough to show its end`() {
        assertThat(subTabRevealScroll(tabStart = 350, tabEnd = 420, currentScroll = 0, viewportWidth = 390, maxScroll = 100))
            .isEqualTo(30)
    }

    @Test
    fun `the right-hand reveal is clamped to the maximum scroll`() {
        assertThat(subTabRevealScroll(tabStart = 350, tabEnd = 420, currentScroll = 0, viewportWidth = 390, maxScroll = 20))
            .isEqualTo(20)
    }

    @Test
    fun `a tab scrolled off on the left scrolls back so its start is the left edge`() {
        assertThat(subTabRevealScroll(tabStart = 40, tabEnd = 90, currentScroll = 100, viewportWidth = 390, maxScroll = 300))
            .isEqualTo(40)
    }

    @Test
    fun `a tab whose start is exactly at the left edge is visible`() {
        assertThat(subTabRevealScroll(tabStart = 100, tabEnd = 150, currentScroll = 100, viewportWidth = 390, maxScroll = 300))
            .isEqualTo(100)
    }

    @Test
    fun `a tab wider than the viewport does not move while its start is on screen`() {
        assertThat(subTabRevealScroll(tabStart = 10, tabEnd = 500, currentScroll = 0, viewportWidth = 390, maxScroll = 300))
            .isEqualTo(0)
        assertThat(subTabRevealScroll(tabStart = 300, tabEnd = 700, currentScroll = 0, viewportWidth = 390, maxScroll = 400))
            .isEqualTo(0)
    }

    @Test
    fun `a tab wider than the viewport whose start is off screen brings its start to the left edge`() {
        assertThat(subTabRevealScroll(tabStart = 400, tabEnd = 800, currentScroll = 0, viewportWidth = 390, maxScroll = 500))
            .isEqualTo(400)
    }

    @Test
    fun `an unmeasured viewport (0 px) leaves the scroll alone`() {
        assertThat(subTabRevealScroll(tabStart = 350, tabEnd = 420, currentScroll = 7, viewportWidth = 0, maxScroll = 100))
            .isEqualTo(7)
    }

    @Test
    fun `a row that fits (no maximum scroll) never moves`() {
        assertThat(subTabRevealScroll(tabStart = 0, tabEnd = 120, currentScroll = 0, viewportWidth = 390, maxScroll = 0))
            .isEqualTo(0)
    }
}
