package com.fadhli.sonata.data.library

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Covers [splitArtists]: the separators that turn one raw artist tag into
 * several artists (collaboration tracks), the standalone-word rules that stop
 * real names like "Xavier" or "Daft Punk" from being split, cleanup
 * (trim, drop empties, case-insensitive de-duplication), and the unknown
 * artist. `with` is deliberately NOT a separator (see 3c-14 handoff).
 */
class SplitArtistsTest {

    // ====== Single artists ======

    @Test
    fun `a single artist comes back unchanged`() {
        assertThat(splitArtists("Daniel Caesar")).containsExactly("Daniel Caesar")
    }

    // ====== Separators ======

    @Test
    fun `ampersand separates artists`() {
        assertThat(splitArtists("Daniel Caesar & Other Artist"))
            .containsExactly("Daniel Caesar", "Other Artist").inOrder()
    }

    @Test
    fun `comma separates artists`() {
        assertThat(splitArtists("Alpha, Beta")).containsExactly("Alpha", "Beta").inOrder()
    }

    @Test
    fun `semicolon separates artists`() {
        assertThat(splitArtists("Alpha; Beta")).containsExactly("Alpha", "Beta").inOrder()
    }

    @Test
    fun `slash separates artists`() {
        assertThat(splitArtists("Alpha / Beta")).containsExactly("Alpha", "Beta").inOrder()
    }

    @Test
    fun `standalone x separates artists in either case`() {
        assertThat(splitArtists("Alpha x Beta")).containsExactly("Alpha", "Beta").inOrder()
        assertThat(splitArtists("Alpha X Beta")).containsExactly("Alpha", "Beta").inOrder()
    }

    @Test
    fun `multiplication sign separates artists`() {
        assertThat(splitArtists("Alpha × Beta")).containsExactly("Alpha", "Beta").inOrder()
    }

    @Test
    fun `separators without surrounding spaces still split`() {
        assertThat(splitArtists("Alpha&Beta")).containsExactly("Alpha", "Beta").inOrder()
    }

    @Test
    fun `x inside a word is not a separator`() {
        assertThat(splitArtists("Xavier Rudd")).containsExactly("Xavier Rudd")
        assertThat(splitArtists("Mix Tape")).containsExactly("Mix Tape")
        assertThat(splitArtists("Sixx")).containsExactly("Sixx")
    }

    // ====== Feature markers ======

    @Test
    fun `feat with a dot splits`() {
        assertThat(splitArtists("Drake feat. Rihanna")).containsExactly("Drake", "Rihanna").inOrder()
    }

    @Test
    fun `feat without a dot splits`() {
        assertThat(splitArtists("Drake feat Rihanna")).containsExactly("Drake", "Rihanna").inOrder()
    }

    @Test
    fun `ft with and without a dot splits`() {
        assertThat(splitArtists("Drake ft. Rihanna")).containsExactly("Drake", "Rihanna").inOrder()
        assertThat(splitArtists("Drake ft Rihanna")).containsExactly("Drake", "Rihanna").inOrder()
    }

    @Test
    fun `featuring splits`() {
        assertThat(splitArtists("Drake featuring Rihanna")).containsExactly("Drake", "Rihanna").inOrder()
    }

    @Test
    fun `feature markers are case insensitive`() {
        assertThat(splitArtists("Drake FEAT. Rihanna")).containsExactly("Drake", "Rihanna").inOrder()
        assertThat(splitArtists("Drake Featuring Rihanna")).containsExactly("Drake", "Rihanna").inOrder()
    }

    @Test
    fun `ft inside a word is not a feature marker`() {
        assertThat(splitArtists("Daft Punk")).containsExactly("Daft Punk")
        assertThat(splitArtists("Featherstone")).containsExactly("Featherstone")
    }

    @Test
    fun `with is not a separator`() {
        assertThat(splitArtists("Tony Bennett with Lady Gaga")).containsExactly("Tony Bennett with Lady Gaga")
    }

    // ====== Parenthesised credits ======

    @Test
    fun `parenthesised feat credit is split out of the main artist`() {
        assertThat(splitArtists("Drake (feat. Rihanna)")).containsExactly("Drake", "Rihanna").inOrder()
    }

    @Test
    fun `parenthesised credit with several artists splits them all`() {
        assertThat(splitArtists("Drake (feat. Rihanna & Future)"))
            .containsExactly("Drake", "Rihanna", "Future").inOrder()
    }

    @Test
    fun `parenthesised ft and featuring forms split`() {
        assertThat(splitArtists("Drake (ft. Rihanna)")).containsExactly("Drake", "Rihanna").inOrder()
        assertThat(splitArtists("Drake (featuring Rihanna)")).containsExactly("Drake", "Rihanna").inOrder()
    }

    @Test
    fun `separators and feature markers combine in one tag`() {
        assertThat(splitArtists("Alpha feat. Beta & Gamma x Delta"))
            .containsExactly("Alpha", "Beta", "Gamma", "Delta").inOrder()
    }

    // ====== Cleanup ======

    @Test
    fun `surrounding whitespace is trimmed`() {
        assertThat(splitArtists("  Daniel Caesar  &   Other  ")).containsExactly("Daniel Caesar", "Other").inOrder()
    }

    @Test
    fun `empty entries between separators are dropped`() {
        assertThat(splitArtists("Alpha && Beta,")).containsExactly("Alpha", "Beta").inOrder()
        assertThat(splitArtists(", Alpha")).containsExactly("Alpha")
        assertThat(splitArtists("Alpha & ;")).containsExactly("Alpha")
    }

    @Test
    fun `duplicates are dropped case-insensitively keeping the first spelling`() {
        assertThat(splitArtists("daniel caesar & Daniel Caesar")).containsExactly("daniel caesar")
    }

    @Test
    fun `duplicate credited through a feature marker is dropped`() {
        assertThat(splitArtists("Drake feat. Rihanna & rihanna")).containsExactly("Drake", "Rihanna").inOrder()
    }

    @Test
    fun `artists keep their order of first appearance`() {
        assertThat(splitArtists("Beta & Alpha & Gamma")).containsExactly("Beta", "Alpha", "Gamma").inOrder()
    }

    // ====== Unknown artist ======

    @Test
    fun `blank input becomes the unknown artist`() {
        assertThat(splitArtists("")).containsExactly(UNKNOWN_TAG)
        assertThat(splitArtists("   ")).containsExactly(UNKNOWN_TAG)
    }

    @Test
    fun `input made only of separators becomes the unknown artist`() {
        assertThat(splitArtists("& , ;")).containsExactly(UNKNOWN_TAG)
    }

    @Test
    fun `the unknown tag stays one unknown artist`() {
        assertThat(splitArtists(UNKNOWN_TAG)).containsExactly(UNKNOWN_TAG)
    }

    // ====== Accepted trade-offs (Fadli's decision, 2026-10-18) ======

    @Test
    fun `band names containing a separator are split (accepted trade-off)`() {
        // "Simon & Garfunkel" is a real band name and is split anyway. Fadli accepted this.
        assertThat(splitArtists("Simon & Garfunkel")).containsExactly("Simon", "Garfunkel").inOrder()
        assertThat(splitArtists("AC/DC")).containsExactly("AC", "DC").inOrder()
    }
}
