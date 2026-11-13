package com.fadhli.sonata.data.online

import com.google.common.truth.Truth.assertThat
import java.net.URLDecoder
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The artist fallback match (i117-a, PM decision 1b) on RECORDED artist searches. A primary artist is accepted only
 * when exactly one result has score 100 and its normalized name equals ours, and no OTHER result has score >= 90.
 * Common names are ambiguous: the album then gets no genre.
 *
 * Recorded outcomes (see [OnlineGenreFixtures]):
 *  - Radiohead: one 100, runner-up 57 -> accepted.
 *  - Nirvana: 100 "Nirvana" (1980s-1990s US grunge band), runner-up 75 with the same name -> accepted (75 is below 90).
 *  - Sweet: 100 "Sweet", runner-up "Matthew Sweet" 87 -> accepted (87 is below 90).
 *  - Air: 100 "Air", runner-up "Air Supply" 97 -> rejected.
 *  - MONO: 100 "MONO", runner-ups "Mono Inc." 96 and "Mono" 90 -> rejected.
 *  - Eagles: 100 "Eagles", but our album artist is "The Eagles" -> rejected (the name must be equal).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnlineArtistMatcherTest {

    private val radiohead = "a74b1b7f-71a5-4011-9441-d0b5e4122711"
    private val nirvana = "5b11f4ce-a62d-471e-81fc-a69a8278c7da"
    private val sweet = "dc73bb40-b697-4df9-a2ec-0555bebdba75"

    private fun artists(file: String) = parseMusicBrainzArtists(OnlineFixtures.read(file))

    // ---- the recorded searches

    @Test
    fun `a single score-100 result with our name is accepted`() {
        assertThat(OnlineArtistMatcher.match("Radiohead", artists("search-artist-radiohead.json"))).isEqualTo(radiohead)
    }

    @Test
    fun `a same-named runner-up below 90 does not block the match`() {
        // The Nirvana search has a second "Nirvana" at 75 (a 1960s UK band).
        assertThat(OnlineArtistMatcher.match("Nirvana", artists("search-artist-nirvana.json"))).isEqualTo(nirvana)
    }

    @Test
    fun `a differently named runner-up at 87 does not block the match`() {
        // "Matthew Sweet" at 87 is under the 90 bar.
        assertThat(OnlineArtistMatcher.match("Sweet", artists("search-artist-sweet.json"))).isEqualTo(sweet)
    }

    @Test
    fun `a differently named runner-up at 97 makes the match ambiguous`() {
        // Recorded Air search: "Air" (100) and "Air Supply" (97). Rejected: we would guess otherwise.
        assertThat(OnlineArtistMatcher.match("Air", artists("search-artist-air.json"))).isNull()
    }

    @Test
    fun `a runner-up at 90 or more with another name makes the match ambiguous`() {
        // Recorded MONO search: "MONO" (100), "Mono Inc." (96) and "Mono" (90).
        assertThat(OnlineArtistMatcher.match("MONO", artists("search-artist-mono.json"))).isNull()
    }

    @Test
    fun `a score-100 result whose name is not ours is not a match`() {
        // Recorded Eagles search: "Eagles" (100), but our album artist is "The Eagles".
        assertThat(OnlineArtistMatcher.match("The Eagles", artists("search-artist-eagles.json"))).isNull()
    }

    @Test
    fun `the same search with our exact name is accepted`() {
        assertThat(OnlineArtistMatcher.match("Eagles", artists("search-artist-eagles.json")))
            .isEqualTo("f46bd570-5768-462e-b84c-c7c993bbf47e")
    }

    // ---- the rule on the parsed results, with the boundary and the tie varied by copying a recorded result

    @Test
    fun `a runner-up at exactly 90 blocks the match`() {
        val varied = artists("search-artist-nirvana.json").mapIndexed { i, a -> if (i == 1) a.copy(score = 90) else a }

        assertThat(OnlineArtistMatcher.match("Nirvana", varied)).isNull()
    }

    @Test
    fun `a runner-up at 89 does not block the match`() {
        val varied = artists("search-artist-nirvana.json").mapIndexed { i, a -> if (i == 1) a.copy(score = 89) else a }

        assertThat(OnlineArtistMatcher.match("Nirvana", varied)).isEqualTo(nirvana)
    }

    @Test
    fun `two score-100 results with our name are ambiguous`() {
        val varied = artists("search-artist-nirvana.json").mapIndexed { i, a -> if (i == 1) a.copy(score = 100) else a }

        assertThat(OnlineArtistMatcher.match("Nirvana", varied)).isNull()
    }

    @Test
    fun `no results gives no match`() {
        assertThat(OnlineArtistMatcher.match("Radiohead", emptyList())).isNull()
    }

    @Test
    fun `the name comparison ignores case and punctuation`() {
        assertThat(OnlineArtistMatcher.match("RADIOHEAD!", artists("search-artist-radiohead.json"))).isEqualTo(radiohead)
    }

    // ---- parsing the recorded JSON

    @Test
    fun `the search parses id, name and score of each result in order`() {
        val parsed = artists("search-artist-radiohead.json")

        assertThat(parsed.first()).isEqualTo(MusicBrainzArtist(id = radiohead, name = "Radiohead", score = 100))
        assertThat(parsed.map { it.score }).isInOrder(Comparator.reverseOrder<Int>())
    }

    @Test
    fun `a search with no artists block gives an empty list`() {
        assertThat(parseMusicBrainzArtists("""{"created":"x","count":0}""")).isEmpty()
    }

    @Test
    fun `the artist genre lookup parses every name with its vote count`() {
        val genres = parseMusicBrainzGenres(OnlineFixtures.read("artist-genres-radiohead.json"))

        assertThat(genres).containsAtLeast(
            MusicBrainzGenre("alternative rock", 43),
            MusicBrainzGenre("experimental", 3),
        )
    }

    @Test
    fun `the release group lookup parses its genres the same way`() {
        val genres = parseMusicBrainzGenres(OnlineFixtures.read("release-group-genres-abbey-road.json"))

        assertThat(genres).contains(MusicBrainzGenre("rock", 25))
    }

    // ---- request URLs (PM decision 1; the recorded shapes)

    @Test
    fun `the artist search asks for the name as an exact artist phrase, five results, json`() {
        val url = musicBrainzArtistSearchUrl("Radiohead")

        assertThat(url).startsWith("https://musicbrainz.org/ws/2/artist/?query=")
        assertThat(url).endsWith("&fmt=json&limit=5")
        assertThat(URLDecoder.decode(url.substringAfter("query=").substringBefore("&"), "UTF-8"))
            .isEqualTo("artist:\"Radiohead\"")
    }

    @Test
    fun `lucene special characters in the artist name are escaped in the search`() {
        val url = musicBrainzArtistSearchUrl("AC/DC")

        assertThat(URLDecoder.decode(url.substringAfter("query=").substringBefore("&"), "UTF-8"))
            .isEqualTo("artist:\"AC\\/DC\"")
    }

    @Test
    fun `the artist genre lookup is the artist id with inc=genres`() {
        assertThat(musicBrainzArtistGenresUrl(radiohead))
            .isEqualTo("https://musicbrainz.org/ws/2/artist/$radiohead?inc=genres&fmt=json")
    }

    @Test
    fun `the release group genre lookup is the release group id with inc=genres`() {
        assertThat(musicBrainzReleaseGroupGenresUrl("9162580e-5df4-32de-80cc-f45a8d8a9b1d"))
            .isEqualTo("https://musicbrainz.org/ws/2/release-group/9162580e-5df4-32de-80cc-f45a8d8a9b1d?inc=genres&fmt=json")
    }
}
