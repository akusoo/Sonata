package com.fadhli.sonata.playback

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/**
 * [familyOf] maps a genre string to a coarse family for smart shuffle (i67-a). Keywords are checked family by
 * family in [SmartShuffleFamily]'s declaration order, and the first family that matches wins.
 */
class SmartShuffleFamiliesTest {

    @Test
    fun `rock names are rock`() {
        assertThat(familyOf("Rock")).isEqualTo(SmartShuffleFamily.ROCK)
        assertThat(familyOf("Alternative Rock")).isEqualTo(SmartShuffleFamily.ROCK)
        assertThat(familyOf("Heavy Metal")).isEqualTo(SmartShuffleFamily.ROCK)
    }

    @Test
    fun `k-pop and j-pop are pop`() {
        assertThat(familyOf("K-Pop")).isEqualTo(SmartShuffleFamily.POP)
        assertThat(familyOf("J-Pop")).isEqualTo(SmartShuffleFamily.POP)
    }

    @Test
    fun `synthpop lands on pop because pop is checked before electronic`() {
        // "synthpop" contains "pop" (POP) and "synth" (ELECTRONIC). The fixed family order decides.
        assertThat(familyOf("synthpop")).isEqualTo(SmartShuffleFamily.POP)
    }

    @Test
    fun `j-rock is rock`() {
        assertThat(familyOf("j-rock")).isEqualTo(SmartShuffleFamily.ROCK)
    }

    @Test
    fun `an earlier family in the fixed order wins over a later one`() {
        // "Lo-Fi Hip Hop" contains "hip hop" (HIPHOP_RNB) and "lo-fi" (ELECTRONIC). HIPHOP_RNB is checked first.
        assertThat(familyOf("Lo-Fi Hip Hop")).isEqualTo(SmartShuffleFamily.HIPHOP_RNB)
    }

    @Test
    fun `hip-hop and r and b are hip-hop and rnb`() {
        assertThat(familyOf("Hip-Hop")).isEqualTo(SmartShuffleFamily.HIPHOP_RNB)
        assertThat(familyOf("R&B")).isEqualTo(SmartShuffleFamily.HIPHOP_RNB)
    }

    @Test
    fun `soundtrack is classical and soundtrack`() {
        assertThat(familyOf("Soundtrack")).isEqualTo(SmartShuffleFamily.CLASSICAL_SOUNDTRACK)
    }

    @Test
    fun `keroncong is folk and acoustic`() {
        assertThat(familyOf("Keroncong")).isEqualTo(SmartShuffleFamily.FOLK_ACOUSTIC)
    }

    @Test
    fun `an unlisted genre is OTHER`() {
        assertThat(familyOf("Gamelan")).isEqualTo(SmartShuffleFamily.OTHER)
        assertThat(familyOf("Qawwali")).isEqualTo(SmartShuffleFamily.OTHER)
    }

    @Test
    fun `game is a whole-word keyword, so Gamelan does not match it`() {
        assertThat(familyOf("Gamelan")).isNotEqualTo(SmartShuffleFamily.CLASSICAL_SOUNDTRACK)
        assertThat(familyOf("Video Game Music")).isEqualTo(SmartShuffleFamily.CLASSICAL_SOUNDTRACK)
    }

    @Test
    fun `a missing or blank genre has no family`() {
        assertThat(familyOf(null)).isNull()
        assertThat(familyOf("")).isNull()
        assertThat(familyOf("   ")).isNull()
    }

    @Test
    fun `matching ignores case`() {
        assertThat(familyOf("ROCK")).isEqualTo(SmartShuffleFamily.ROCK)
        assertThat(familyOf("k-POP")).isEqualTo(SmartShuffleFamily.POP)
    }

    @Test
    fun `every listed keyword maps to its family`() {
        val listed = listOf(
            "rock" to SmartShuffleFamily.ROCK,
            "metal" to SmartShuffleFamily.ROCK,
            "punk" to SmartShuffleFamily.ROCK,
            "alternative" to SmartShuffleFamily.ROCK,
            "grunge" to SmartShuffleFamily.ROCK,
            "indie" to SmartShuffleFamily.ROCK,
            "emo" to SmartShuffleFamily.ROCK,
            "hardcore" to SmartShuffleFamily.ROCK,
            "shoegaze" to SmartShuffleFamily.ROCK,
            "post-rock" to SmartShuffleFamily.ROCK,
            "pop" to SmartShuffleFamily.POP,
            "k-pop" to SmartShuffleFamily.POP,
            "kpop" to SmartShuffleFamily.POP,
            "j-pop" to SmartShuffleFamily.POP,
            "jpop" to SmartShuffleFamily.POP,
            "c-pop" to SmartShuffleFamily.POP,
            "mandopop" to SmartShuffleFamily.POP,
            "dance-pop" to SmartShuffleFamily.POP,
            "idol" to SmartShuffleFamily.POP,
            "dangdut" to SmartShuffleFamily.POP,
            "hip hop" to SmartShuffleFamily.HIPHOP_RNB,
            "hip-hop" to SmartShuffleFamily.HIPHOP_RNB,
            "hiphop" to SmartShuffleFamily.HIPHOP_RNB,
            "rap" to SmartShuffleFamily.HIPHOP_RNB,
            "trap" to SmartShuffleFamily.HIPHOP_RNB,
            "r&b" to SmartShuffleFamily.HIPHOP_RNB,
            "rnb" to SmartShuffleFamily.HIPHOP_RNB,
            "soul" to SmartShuffleFamily.HIPHOP_RNB,
            "funk" to SmartShuffleFamily.HIPHOP_RNB,
            "electronic" to SmartShuffleFamily.ELECTRONIC,
            "electronica" to SmartShuffleFamily.ELECTRONIC,
            "edm" to SmartShuffleFamily.ELECTRONIC,
            "house" to SmartShuffleFamily.ELECTRONIC,
            "techno" to SmartShuffleFamily.ELECTRONIC,
            "trance" to SmartShuffleFamily.ELECTRONIC,
            "dubstep" to SmartShuffleFamily.ELECTRONIC,
            "drum and bass" to SmartShuffleFamily.ELECTRONIC,
            "dnb" to SmartShuffleFamily.ELECTRONIC,
            "synth" to SmartShuffleFamily.ELECTRONIC,
            "ambient" to SmartShuffleFamily.ELECTRONIC,
            "lo-fi" to SmartShuffleFamily.ELECTRONIC,
            "lofi" to SmartShuffleFamily.ELECTRONIC,
            "jazz" to SmartShuffleFamily.JAZZ_BLUES,
            "blues" to SmartShuffleFamily.JAZZ_BLUES,
            "swing" to SmartShuffleFamily.JAZZ_BLUES,
            "bossa nova" to SmartShuffleFamily.JAZZ_BLUES,
            "classical" to SmartShuffleFamily.CLASSICAL_SOUNDTRACK,
            "soundtrack" to SmartShuffleFamily.CLASSICAL_SOUNDTRACK,
            "score" to SmartShuffleFamily.CLASSICAL_SOUNDTRACK,
            "ost" to SmartShuffleFamily.CLASSICAL_SOUNDTRACK,
            "orchestral" to SmartShuffleFamily.CLASSICAL_SOUNDTRACK,
            "opera" to SmartShuffleFamily.CLASSICAL_SOUNDTRACK,
            "anime" to SmartShuffleFamily.CLASSICAL_SOUNDTRACK,
            "game" to SmartShuffleFamily.CLASSICAL_SOUNDTRACK,
            "folk" to SmartShuffleFamily.FOLK_ACOUSTIC,
            "acoustic" to SmartShuffleFamily.FOLK_ACOUSTIC,
            "singer-songwriter" to SmartShuffleFamily.FOLK_ACOUSTIC,
            "country" to SmartShuffleFamily.FOLK_ACOUSTIC,
            "keroncong" to SmartShuffleFamily.FOLK_ACOUSTIC,
        )
        for ((genre, family) in listed) {
            assertWithMessage("familyOf(%s)", genre).that(familyOf(genre)).isEqualTo(family)
        }
    }
}
