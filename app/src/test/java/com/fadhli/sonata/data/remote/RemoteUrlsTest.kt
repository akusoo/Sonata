package com.fadhli.sonata.data.remote

import com.google.common.truth.Truth.assertThat
import java.net.URLDecoder
import java.security.SecureRandom
import org.junit.Test

/**
 * URL normalization, the https rule, the Subsonic token and the request builders (i135-a, decisions 2 and 3, and
 * decision 5 for the stream and cover builders). Pure functions: no request is made.
 *
 * Token vector: md5("sesame" + "c19b2d") = 26719a1196d2a940705a59634eb18eab (computed with md5sum, not with the code under
 * test).
 */
class RemoteUrlsTest {

    private val server = RemoteServer(
        baseUrl = "https://music.example.ts.net:8443/key",
        username = "fadli",
        password = "sesame",
    )

    // --- base URL normalization and the https rule ---

    @Test
    fun `a valid https base URL is trimmed and loses its trailing slash`() {
        assertThat(checkServerUrl("  https://music.example.ts.net:8443/key/  "))
            .isEqualTo(ServerUrlCheck.Valid("https://music.example.ts.net:8443/key"))
    }

    @Test
    fun `several trailing slashes are all dropped`() {
        assertThat(checkServerUrl("https://music.example.ts.net:8443/key///"))
            .isEqualTo(ServerUrlCheck.Valid("https://music.example.ts.net:8443/key"))
    }

    @Test
    fun `a base URL without a path is accepted as it is`() {
        assertThat(checkServerUrl("https://music.example.com"))
            .isEqualTo(ServerUrlCheck.Valid("https://music.example.com"))
    }

    @Test
    fun `plain http is refused with NotHttps, whatever the host`() {
        assertThat(checkServerUrl("http://192.168.1.5:4533")).isEqualTo(ServerUrlCheck.NotHttps)
        assertThat(checkServerUrl("http://music.example.ts.net:8443/key")).isEqualTo(ServerUrlCheck.NotHttps)
    }

    @Test
    fun `a blank URL is Invalid`() {
        assertThat(checkServerUrl("   ")).isEqualTo(ServerUrlCheck.Invalid)
        assertThat(checkServerUrl("")).isEqualTo(ServerUrlCheck.Invalid)
    }

    @Test
    fun `an https URL with no host is Invalid`() {
        assertThat(checkServerUrl("https://")).isEqualTo(ServerUrlCheck.Invalid)
    }

    @Test
    fun `text that is not a URL is Invalid`() {
        assertThat(checkServerUrl("not a url at all")).isEqualTo(ServerUrlCheck.Invalid)
    }

    // --- token and salt ---

    @Test
    fun `the token is the lowercase md5 of password plus salt`() {
        assertThat(subsonicToken(password = "sesame", salt = "c19b2d"))
            .isEqualTo("26719a1196d2a940705a59634eb18eab")
    }

    @Test
    fun `a different salt gives a different token for the same password`() {
        assertThat(subsonicToken("sesame", "c19b2d")).isNotEqualTo(subsonicToken("sesame", "0a1b2c"))
    }

    @Test
    fun `a fresh salt is hex, at least six characters, and differs between calls`() {
        val first = newSubsonicSalt(SecureRandom())
        val second = newSubsonicSalt(SecureRandom())

        assertThat(first.length).isAtLeast(6)
        assertThat(first).matches("[0-9a-f]+")
        assertThat(first).isNotEqualTo(second)
    }

    // --- the endpoint URL ---

    @Test
    fun `the endpoint is the base URL, rest, the endpoint name with the view suffix, then the query`() {
        val url = buildSubsonicUrl(server, "ping", salt = "c19b2d")

        assertThat(url).startsWith("https://music.example.ts.net:8443/key/rest/ping.view?")
    }

    @Test
    fun `the auth params carry the user, the token, the salt and the protocol constants`() {
        val query = queryOf(buildSubsonicUrl(server, "ping", salt = "c19b2d"))

        assertThat(query["u"]).isEqualTo("fadli")
        assertThat(query["t"]).isEqualTo("26719a1196d2a940705a59634eb18eab")
        assertThat(query["s"]).isEqualTo("c19b2d")
        assertThat(query["v"]).isEqualTo("1.16.1")
        assertThat(query["c"]).isEqualTo("sonata")
        assertThat(query["f"]).isEqualTo("json")
    }

    @Test
    fun `the password never appears in the URL`() {
        val url = buildSubsonicUrl(server, "search3", mapOf("query" to ""), salt = "c19b2d")

        assertThat(url).doesNotContain("sesame")
    }

    @Test
    fun `the token changes with the salt, so a fresh salt per request gives a fresh token`() {
        val first = queryOf(buildSubsonicUrl(server, "ping", salt = "c19b2d"))["t"]
        val second = queryOf(buildSubsonicUrl(server, "ping", salt = "0a1b2c"))["t"]

        assertThat(first).isNotEqualTo(second)
    }

    @Test
    fun `endpoint params are added and url encoded, so a value with spaces and an ampersand survives`() {
        val url = buildSubsonicUrl(
            server,
            "search3",
            mapOf("query" to "Radiohead & Co", "songCount" to "500"),
            salt = "c19b2d",
        )

        assertThat(queryOf(url)["query"]).isEqualTo("Radiohead & Co")
        assertThat(queryOf(url)["songCount"]).isEqualTo("500")
        assertThat(url).doesNotContain(" ")
    }

    @Test
    fun `an empty query is sent as an empty parameter, which search3 needs for all songs`() {
        val url = buildSubsonicUrl(server, "search3", mapOf("query" to ""), salt = "c19b2d")

        assertThat(queryOf(url)).containsKey("query")
        assertThat(queryOf(url)["query"]).isEmpty()
    }

    @Test
    fun `the builder refuses a base URL that is not https`() {
        val plain = RemoteServer(baseUrl = "http://music.example.ts.net:8443/key", username = "fadli", password = "sesame")

        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            buildSubsonicUrl(plain, "ping", salt = "c19b2d")
        }
    }

    // --- stream and cover art builders (used by i135-c and i135-d) ---

    @Test
    fun `the smaller stream asks for opus at 128 kbps`() {
        val url = buildStreamUrl(server, songId = "s-7", quality = RemoteStreamQuality.SMALLER, salt = "c19b2d")

        assertThat(url).startsWith("https://music.example.ts.net:8443/key/rest/stream.view?")
        val query = queryOf(url)
        assertThat(query["id"]).isEqualTo("s-7")
        assertThat(query["format"]).isEqualTo("opus")
        assertThat(query["maxBitRate"]).isEqualTo("128")
    }

    @Test
    fun `the original stream asks for no transcode and no bit rate cap`() {
        val url = buildStreamUrl(server, songId = "s-7", quality = RemoteStreamQuality.ORIGINAL, salt = "c19b2d")

        val query = queryOf(url)
        assertThat(query["id"]).isEqualTo("s-7")
        assertThat(query).doesNotContainKey("format")
        assertThat(query).doesNotContainKey("maxBitRate")
    }

    @Test
    fun `the cover art url carries the cover id and the requested size`() {
        val url = buildCoverArtUrl(server, coverArtId = "al-3", size = 500, salt = "c19b2d")

        assertThat(url).startsWith("https://music.example.ts.net:8443/key/rest/getCoverArt.view?")
        assertThat(queryOf(url)["id"]).isEqualTo("al-3")
        assertThat(queryOf(url)["size"]).isEqualTo("500")
    }

    // --- secrets in logs ---

    @Test
    fun `the server's toString never shows the password`() {
        assertThat(server.toString()).doesNotContain("sesame")
    }

    /** The decoded query of [url]: every `key=value` pair, with `+` and `%xx` both read back as the original text. */
    private fun queryOf(url: String): Map<String, String> {
        val raw = url.substringAfter('?', missingDelimiterValue = "")
        return raw.split('&').filter { it.isNotEmpty() }.associate { part ->
            val key = part.substringBefore('=')
            val value = if (part.contains('=')) part.substringAfter('=') else ""
            URLDecoder.decode(key, "UTF-8") to URLDecoder.decode(value, "UTF-8")
        }
    }
}
