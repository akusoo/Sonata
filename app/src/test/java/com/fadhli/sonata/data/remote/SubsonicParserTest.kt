package com.fadhli.sonata.data.remote

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The `subsonic-response` envelope and the song fields, on recorded responses in `app/src/test/resources/subsonic/`
 * (i135-a, decisions 5 and 6). The fixtures are hand-written to the Subsonic 1.16.1 and OpenSubsonic shapes: they were
 * NOT captured from Fadli's Navidrome (see docs/status/i135-a.md). Parsing never throws.
 *
 * Runs under Robolectric because the parser uses Android's built-in `org.json`, a stub on the plain JVM (as in
 * `MusicBrainzReleaseParserTest`).
 *
 * Epoch vectors computed with `date -u -d`: 2023-06-15T18:30:00Z = 1686853800, 2024-01-02T03:04:05Z = 1704164645.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SubsonicParserTest {

    // --- ping and the envelope ---

    @Test
    fun `a successful ping is Success`() {
        assertThat(parseSubsonicPing(fixture("ping-ok.json")))
            .isEqualTo(SubsonicOutcome.Success(Unit))
    }

    @Test
    fun `error code 40 on ping is AUTH_FAILED`() {
        assertThat(parseSubsonicPing(fixture("ping-wrong-password.json")))
            .isEqualTo(SubsonicOutcome.Failure(RemoteError.AUTH_FAILED))
    }

    @Test
    fun `error code 41 on ping is AUTH_FAILED`() {
        assertThat(parseSubsonicPing(fixture("ping-token-unsupported.json")))
            .isEqualTo(SubsonicOutcome.Failure(RemoteError.AUTH_FAILED))
    }

    @Test
    fun `error code 44 on ping is AUTH_FAILED`() {
        val body = """{"subsonic-response":{"status":"failed","version":"1.16.1","error":{"code":44,"message":"Invalid API key"}}}"""

        assertThat(parseSubsonicPing(body)).isEqualTo(SubsonicOutcome.Failure(RemoteError.AUTH_FAILED))
    }

    @Test
    fun `any other error code on ping is SERVER_ERROR`() {
        assertThat(parseSubsonicPing(fixture("ping-error-generic.json")))
            .isEqualTo(SubsonicOutcome.Failure(RemoteError.SERVER_ERROR))
    }

    @Test
    fun `a failed status with no error object is SERVER_ERROR`() {
        val body = """{"subsonic-response":{"status":"failed","version":"1.16.1"}}"""

        assertThat(parseSubsonicPing(body)).isEqualTo(SubsonicOutcome.Failure(RemoteError.SERVER_ERROR))
    }

    @Test
    fun `a body with no subsonic-response envelope is SERVER_ERROR`() {
        assertThat(parseSubsonicPing(fixture("no-envelope.json")))
            .isEqualTo(SubsonicOutcome.Failure(RemoteError.SERVER_ERROR))
    }

    @Test
    fun `a truncated body is SERVER_ERROR and does not throw, for ping`() {
        assertThat(parseSubsonicPing(fixture("malformed-truncated.json")))
            .isEqualTo(SubsonicOutcome.Failure(RemoteError.SERVER_ERROR))
    }

    @Test
    fun `a truncated body is SERVER_ERROR and does not throw, for a song page`() {
        assertThat(parseSubsonicSongs(fixture("malformed-truncated.json")))
            .isEqualTo(SubsonicOutcome.Failure(RemoteError.SERVER_ERROR))
    }

    @Test
    fun `an empty string is SERVER_ERROR`() {
        assertThat(parseSubsonicSongs("")).isEqualTo(SubsonicOutcome.Failure(RemoteError.SERVER_ERROR))
    }

    @Test
    fun `an auth error on a song page is AUTH_FAILED too`() {
        assertThat(parseSubsonicSongs(fixture("ping-wrong-password.json")))
            .isEqualTo(SubsonicOutcome.Failure(RemoteError.AUTH_FAILED))
    }

    // --- search3 pages: OpenSubsonic fields present ---

    @Test
    fun `a page with OpenSubsonic fields maps every field of a full song`() {
        val songs = successOf(parseSubsonicSongs(fixture("search3-opensubsonic.json")))

        assertThat(songs[0]).isEqualTo(
            RemoteSong(
                id = "s-101",
                title = "Paranoid Android",
                artist = "Radiohead",
                album = "OK Computer",
                albumId = "al-1",
                coverArt = "al-1",
                durationMs = 387_000L,
                track = 2,
                discNumber = 1,
                year = 1997,
                genre = "Alternative Rock",
                suffix = "flac",
                bitRate = 896,
                size = 45_678_901L,
                createdAtEpochSeconds = 1_686_853_800L,
                artists = listOf("Radiohead"),
                replayGain = RemoteReplayGain(
                    trackGain = -6.84,
                    albumGain = -7.12,
                    trackPeak = 0.9998,
                    albumPeak = 1.0,
                ),
            ),
        )
    }

    @Test
    fun `OpenSubsonic artists names win over splitting the artist string`() {
        val song = successOf(parseSubsonicSongs(fixture("search3-opensubsonic.json")))[1]

        assertThat(song.artist).isEqualTo("Daniel Caesar & H.E.R.")
        assertThat(song.artists).containsExactly("Daniel Caesar", "H.E.R.").inOrder()
    }

    @Test
    fun `a song with no replayGain has none, and missing optional fields are null`() {
        val song = successOf(parseSubsonicSongs(fixture("search3-opensubsonic.json")))[1]

        assertThat(song.replayGain).isNull()
        assertThat(song.album).isEqualTo("Freudian")
        assertThat(song.track).isNull()
        assertThat(song.year).isNull()
        assertThat(song.durationMs).isEqualTo(213_000L)
    }

    @Test
    fun `a created date with fractional seconds keeps whole epoch seconds`() {
        val song = successOf(parseSubsonicSongs(fixture("search3-opensubsonic.json")))[2]

        assertThat(song.createdAtEpochSeconds).isEqualTo(1_704_164_645L)
    }

    @Test
    fun `a song with no artist at all has an empty artists list and null artist`() {
        val song = successOf(parseSubsonicSongs(fixture("search3-opensubsonic.json")))[2]

        assertThat(song.artist).isNull()
        assertThat(song.artists).isEmpty()
        assertThat(song.album).isNull()
        assertThat(song.durationMs).isEqualTo(60_000L)
    }

    // --- search3 pages: plain Subsonic, no OpenSubsonic fields ---

    @Test
    fun `without the OpenSubsonic artists list the artist string is split with splitArtists`() {
        val song = successOf(parseSubsonicSongs(fixture("search3-plain.json")))[0]

        assertThat(song.artist).isEqualTo("Massive Attack, Tricky")
        assertThat(song.artists).containsExactly("Massive Attack", "Tricky").inOrder()
        assertThat(song.replayGain).isNull()
    }

    @Test
    fun `an unparseable created date is null and the song is kept`() {
        val songs = successOf(parseSubsonicSongs(fixture("search3-plain.json")))

        assertThat(songs.map { it.id }).containsExactly("s-201", "s-202").inOrder()
        assertThat(songs[0].createdAtEpochSeconds).isNull()
    }

    @Test
    fun `a song with no duration and no created date has nulls for both`() {
        val song = successOf(parseSubsonicSongs(fixture("search3-plain.json")))[1]

        assertThat(song.durationMs).isNull()
        assertThat(song.createdAtEpochSeconds).isNull()
        assertThat(song.artists).containsExactly("Massive Attack")
    }

    // --- empty and malformed pages ---

    @Test
    fun `an empty page with no song array is an empty success, not an error`() {
        assertThat(parseSubsonicSongs(fixture("search3-empty.json")))
            .isEqualTo(SubsonicOutcome.Success(emptyList<RemoteSong>()))
    }

    @Test
    fun `a song without an id or without a title is skipped and the rest of the page is kept`() {
        val songs = successOf(parseSubsonicSongs(fixture("search3-malformed-song.json")))

        assertThat(songs.map { it.id }).containsExactly("s-301")
        assertThat(songs.single().title).isEqualTo("Kept")
    }

    private fun fixture(name: String): String =
        checkNotNull(SubsonicParserTest::class.java.getResourceAsStream("/subsonic/$name")) {
            "missing fixture /subsonic/$name"
        }.bufferedReader().use { it.readText() }

    private fun successOf(outcome: SubsonicOutcome<List<RemoteSong>>): List<RemoteSong> =
        (outcome as? SubsonicOutcome.Success)?.value ?: error("expected Success, got $outcome")
}
