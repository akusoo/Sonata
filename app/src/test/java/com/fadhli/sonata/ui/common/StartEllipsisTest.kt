package com.fadhli.sonata.ui.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Covers [startEllipsize]: the path line of a folder row keeps its END visible and drops the start behind
 * an ellipsis. The fit check is injected here (the real one measures text), so these run on the JVM.
 */
class StartEllipsisTest {

    private val fitsWithin12 = { s: String -> s.length <= 12 }

    @Test
    fun `text that fits is returned unchanged`() {
        assertThat(startEllipsize("Music/Rock/", fitsWithin12)).isEqualTo("Music/Rock/")
    }

    @Test
    fun `empty text stays empty`() {
        assertThat(startEllipsize("", fitsWithin12)).isEqualTo("")
    }

    @Test
    fun `too long text keeps the longest suffix that fits behind a leading ellipsis`() {
        // 12 characters including the ellipsis: 11 characters of tail.
        assertThat(startEllipsize("Music/Albums/Rock/Live/", fitsWithin12)).isEqualTo("…/Rock/Live/")
    }

    @Test
    fun `the end of the path is always the end of the result`() {
        val path = "Downloads/Sort me later/Some Very Long Folder Name/Disc 2/"
        val shown = startEllipsize(path, fitsWithin12)
        assertThat(shown).startsWith("…")
        assertThat(path).endsWith(shown.removePrefix("…"))
        assertThat(shown.length).isAtMost(12)
    }

    @Test
    fun `when not even a tail fits, only the ellipsis is left`() {
        assertThat(startEllipsize("abc", { it.length <= 1 })).isEqualTo("…")
    }
}
