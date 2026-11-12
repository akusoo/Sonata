package com.fadhli.sonata.data.online

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Text folding before a local album and a MusicBrainz release are compared (i116-a, decision 6). */
class OnlineMatchTextTest {

    @Test
    fun `normalize lowercases, trims and collapses spaces`() {
        assertThat(normalizeMatchText("  Abbey   ROAD ")).isEqualTo("abbey road")
    }

    @Test
    fun `apostrophes are dropped, straight or curly, so Whos and Who's match`() {
        assertThat(normalizeMatchText("Who's Next")).isEqualTo("whos next")
        assertThat(normalizeMatchText("Who’s Next")).isEqualTo("whos next")
        assertThat(normalizeMatchText("Whos Next")).isEqualTo(normalizeMatchText("Who's Next"))
    }

    @Test
    fun `other punctuation becomes a space, so hyphens and exclamation marks fold away`() {
        assertThat(normalizeMatchText("Rock-n-Roll!")).isEqualTo("rock n roll")
        assertThat(normalizeMatchText("Rock n' Roll")).isEqualTo("rock n roll")
    }

    @Test
    fun `letters beyond ASCII and digits are kept`() {
        assertThat(normalizeMatchText("Motörhead")).isEqualTo("motörhead")
        assertThat(normalizeMatchText("Sigur Rós")).isEqualTo("sigur rós")
        assertThat(normalizeMatchText("1989")).isEqualTo("1989")
    }

    @Test
    fun `blank or punctuation-only text normalizes to empty`() {
        assertThat(normalizeMatchText("   ")).isEmpty()
        assertThat(normalizeMatchText("!!!")).isEmpty()
    }

    @Test
    fun `a trailing edition bracket is ignored for titles, round and square`() {
        assertThat(normalizeAlbumTitleForMatch("Abbey Road (Deluxe Edition)")).isEqualTo("abbey road")
        assertThat(normalizeAlbumTitleForMatch("Abbey Road [Remastered]")).isEqualTo("abbey road")
        assertThat(normalizeAlbumTitleForMatch("Abbey Road (2019 Remaster)")).isEqualTo("abbey road")
    }

    @Test
    fun `repeated trailing edition brackets are all ignored`() {
        assertThat(normalizeAlbumTitleForMatch("Abbey Road (Deluxe Edition) [Remastered]")).isEqualTo("abbey road")
    }

    @Test
    fun `a trailing bracket that is not an edition word is kept, so Live is a different album`() {
        assertThat(normalizeAlbumTitleForMatch("Abbey Road (Live)")).isEqualTo("abbey road live")
    }

    @Test
    fun `only a trailing edition bracket is ignored, not one in the middle`() {
        assertThat(normalizeAlbumTitleForMatch("Abbey (Deluxe) Road")).isEqualTo("abbey deluxe road")
    }

    @Test
    fun `an edition suffix on one side matches the plain title on the other`() {
        assertThat(normalizeAlbumTitleForMatch("Thriller (Deluxe Edition)"))
            .isEqualTo(normalizeAlbumTitleForMatch("Thriller"))
    }

    @Test
    fun `punctuation folding and edition stripping combine`() {
        assertThat(normalizeAlbumTitleForMatch("Who's Next (Remastered)")).isEqualTo("whos next")
    }
}
