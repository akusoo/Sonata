package com.fadhli.sonata.data.online

import com.google.common.truth.Truth.assertThat
import java.net.URLDecoder
import org.junit.Test

/** The release search request (i116-a, decision 6): query text, Lucene escaping and the URL. */
class MusicBrainzSearchTest {

    @Test
    fun `query quotes the title and the artist as phrases joined with AND`() {
        assertThat(musicBrainzReleaseQuery("Abbey Road", "The Beatles"))
            .isEqualTo("release:\"Abbey Road\" AND artist:\"The Beatles\"")
    }

    @Test
    fun `title and artist are trimmed before the query is built`() {
        assertThat(musicBrainzReleaseQuery("  Abbey Road ", " The Beatles "))
            .isEqualTo(musicBrainzReleaseQuery("Abbey Road", "The Beatles"))
    }

    @Test
    fun `lucene special characters are backslash-escaped inside the phrases`() {
        assertThat(musicBrainzReleaseQuery("Who? (Live): Vol/1", "AC/DC"))
            .isEqualTo("release:\"Who\\? \\(Live\\)\\: Vol\\/1\" AND artist:\"AC\\/DC\"")
    }

    @Test
    fun `every lucene operator character is escaped in the title and in the artist`() {
        val specials = "+-!(){}[]^\"~*?:\\/"

        val query = musicBrainzReleaseQuery(specials, specials)

        specials.forEach { c -> assertThat(query).contains("\\$c") }
        // The raw phrase must not survive unescaped: the title's own quotes are escaped too.
        assertThat(query).doesNotContain("release:\"+-!")
    }

    @Test
    fun `search url carries the query url-encoded, with json output and a limit of ten`() {
        val url = musicBrainzReleaseSearchUrl("Abbey Road", "The Beatles")

        assertThat(url).startsWith("https://musicbrainz.org/ws/2/release/?")
        assertThat(url).doesNotContain(" ")
        assertThat(url).doesNotContain("\"")
        val params = url.substringAfter('?').split('&').associate {
            it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8")
        }
        assertThat(params["query"]).isEqualTo(musicBrainzReleaseQuery("Abbey Road", "The Beatles"))
        assertThat(params["fmt"]).isEqualTo("json")
        assertThat(params["limit"]).isEqualTo("10")
        assertThat(MUSICBRAINZ_SEARCH_LIMIT).isEqualTo(10)
    }
}
