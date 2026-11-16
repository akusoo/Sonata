package com.fadhli.sonata.data.backup

import com.google.common.truth.Truth.assertThat
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [BackupJson] (i99): the backup file's JSON write and read.
 *
 * Runs under Robolectric because the implementation uses Android's built-in `org.json`, which is a stub on
 * the plain JVM. Failure kinds are asserted as [BackupReadError]; the newer-version message is asserted to
 * contain "newer version" (the user-facing wording from `docs/ROADMAP.md`'s i99 plan).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupJsonTest {

    private fun read(text: String): BackupReadResult = BackupJson.read(text.toByteArray(Charsets.UTF_8))

    private fun failureOf(result: BackupReadResult): BackupReadResult.Failure =
        result as? BackupReadResult.Failure ?: throw AssertionError("expected a failure but was $result")

    private fun successOf(result: BackupReadResult): BackupData =
        (result as? BackupReadResult.Success)?.data ?: throw AssertionError("expected a success but was $result")

    // --- round trip -----------------------------------------------------------------------------

    @Test
    fun `round trip keeps every kind of data`() {
        val original = everyKindBackup()

        val result = BackupJson.read(BackupJson.write(original))

        assertThat(result).isEqualTo(BackupReadResult.Success(original))
    }

    @Test
    fun `round trip of an empty backup keeps empty lists and absent settings`() {
        val original = backupData(settings = noSettings())

        val result = BackupJson.read(BackupJson.write(original))

        assertThat(result).isEqualTo(BackupReadResult.Success(original))
    }

    @Test
    fun `write declares the sonata-backup format and version 1`() {
        val json = JSONObject(String(BackupJson.write(everyKindBackup()), Charsets.UTF_8))

        assertThat(json.getString("format")).isEqualTo("sonata-backup")
        assertThat(json.getInt("version")).isEqualTo(1)
    }

    // --- forward and backward compatibility -------------------------------------------------------

    @Test
    fun `unknown fields at every level are ignored`() {
        val withExtras = """
            {
              "format": "sonata-backup",
              "version": 1,
              "createdAt": 1767000000000,
              "appVersionCode": 12,
              "futureTopLevel": {"anything": [1, 2, 3]},
              "tracks": [
                {"ref": "t1", "mediaStoreId": 101, "title": "Sunspot", "artist": "A",
                 "fileName": "Sunspot.mp3", "durationMs": 215000, "bitrateKbps": 320}
              ],
              "favorites": [{"ref": "t1", "addedAt": 1767000000000, "source": "widget"}],
              "playlists": [
                {"name": "Road", "createdAt": 1766000000000, "pinnedAt": null, "color": "red", "tracks": ["t1"]}
              ],
              "ratings": [],
              "playCounts": [],
              "listens": [],
              "settings": {
                "sortOrder": "TITLE", "sortDirection": "DEFAULT", "replayGainMode": "TRACK",
                "smartShuffleSimilarity": "BALANCED", "autoPlayOnHeadset": false, "favoritesOnly": false,
                "minRating": null, "minDurationSeconds": 30, "excludedFolders": [], "futureSetting": true
              }
            }
        """.trimIndent()

        val expected = backupData(
            createdAt = 1_767_000_000_000L,
            appVersionCode = 12,
            tracks = listOf(backupTrack("t1", 101L, "Sunspot", artist = "A", durationMs = 215_000L, fileName = "Sunspot.mp3")),
            favorites = listOf(BackupFavorite(ref = "t1", addedAt = 1_767_000_000_000L)),
            playlists = listOf(BackupPlaylist(name = "Road", createdAt = 1_766_000_000_000L, pinnedAt = null, tracks = listOf("t1"))),
            settings = BackupSettings(
                sortOrder = "TITLE",
                sortDirection = "DEFAULT",
                replayGainMode = "TRACK",
                smartShuffleSimilarity = "BALANCED",
                autoPlayOnHeadset = false,
                favoritesOnly = false,
                minRating = null,
                minDurationSeconds = 30,
                excludedFolders = emptyList(),
            ),
        )

        assertThat(read(withExtras)).isEqualTo(BackupReadResult.Success(expected))
    }

    @Test
    fun `a newer version is rejected with the update message`() {
        val newer = """{"format": "sonata-backup", "version": 2, "createdAt": 1, "appVersionCode": 99}"""

        val failure = failureOf(read(newer))

        assertThat(failure.error).isEqualTo(BackupReadError.NEWER_VERSION)
        assertThat(failure.message).contains("newer version")
    }

    @Test
    fun `the version is checked before the contents so a newer file with another shape still says newer`() {
        val newerOtherShape = """{"format": "sonata-backup", "version": 7, "tracks": "not-a-list", "favorites": 3}"""

        val failure = failureOf(read(newerOtherShape))

        assertThat(failure.error).isEqualTo(BackupReadError.NEWER_VERSION)
    }

    // --- bad input ----------------------------------------------------------------------------------

    @Test
    fun `a truncated file is malformed`() {
        val full = String(BackupJson.write(everyKindBackup()), Charsets.UTF_8)

        val failure = failureOf(read(full.substring(0, full.length / 2)))

        assertThat(failure.error).isEqualTo(BackupReadError.MALFORMED)
        assertThat(failure.message).isNotEmpty()
    }

    @Test
    fun `an empty file is malformed`() {
        val failure = failureOf(read(""))

        assertThat(failure.error).isEqualTo(BackupReadError.MALFORMED)
    }

    @Test
    fun `text that is not JSON, like an m3u playlist, is malformed`() {
        val m3u = "#EXTM3U\n#EXTINF:215,Sample Artist - Sunspot\nMusic/Sunspot.mp3\n"

        val failure = failureOf(read(m3u))

        assertThat(failure.error).isEqualTo(BackupReadError.MALFORMED)
    }

    @Test
    fun `valid JSON of another format is not a Sonata backup`() {
        val otherFormat = """{"format": "something-else", "version": 1, "items": []}"""

        val failure = failureOf(read(otherFormat))

        assertThat(failure.error).isEqualTo(BackupReadError.NOT_A_BACKUP)
    }

    @Test
    fun `valid JSON without a format field is not a Sonata backup`() {
        val failure = failureOf(read("""{"hello": "world"}"""))

        assertThat(failure.error).isEqualTo(BackupReadError.NOT_A_BACKUP)
    }

    // --- committed v1 fixture ------------------------------------------------------------------

    /**
     * `app/src/test/resources/backup-v1.json` is a real v1 file, committed on purpose. Every later build must
     * keep reading it: that is what "a newer app can still read an older backup" rests on. If this test ever
     * fails, the format changed incompatibly; fix the reader, do not edit the fixture.
     */
    @Test
    fun `the committed v1 fixture still parses with its contents`() {
        val bytes = javaClass.getResourceAsStream("/backup-v1.json")
            ?.use { it.readBytes() }
            ?: throw AssertionError("backup-v1.json is missing from the test resources")

        val data = successOf(BackupJson.read(bytes))

        assertThat(data.createdAt).isEqualTo(1_767_225_600_000L)
        assertThat(data.appVersionCode).isEqualTo(12)
        assertThat(data.tracks.map { it.ref }).containsExactly("t1", "t2", "t3").inOrder()
        assertThat(data.tracks.first()).isEqualTo(
            backupTrack("t1", 101L, "Sunspot", artist = "Sample Artist", durationMs = 215_000L, fileName = "Sunspot.mp3"),
        )
        assertThat(data.favorites).containsExactly(BackupFavorite(ref = "t1", addedAt = 1_767_000_000_000L))
        assertThat(data.playlists).containsExactly(
            BackupPlaylist(name = "Road Trip", createdAt = 1_766_000_000_000L, pinnedAt = 1_766_500_000_000L, tracks = listOf("t2", "t1")),
            BackupPlaylist(name = "Empty", createdAt = 1_766_100_000_000L, pinnedAt = null, tracks = emptyList()),
        ).inOrder()
        assertThat(data.ratings).containsExactly(BackupRating(ref = "t1", rating = 5, updatedAt = 1_767_000_000_000L))
        assertThat(data.playCounts).containsExactly(BackupPlayCount(ref = "t2", count = 4, lastTappedAt = 1_766_900_000_000L))
        assertThat(data.listens).containsExactly(
            BackupListen(ref = "t1", startedAt = 1_766_950_000_000L, listenedMs = 120_000L, durationMs = 215_000L, source = "USER"),
        )
        assertThat(data.settings.minDurationSeconds).isEqualTo(30)
        assertThat(data.settings.minRating).isNull()
        assertThat(data.settings.excludedFolders).containsExactly("Music/Recordings/")
    }
}
