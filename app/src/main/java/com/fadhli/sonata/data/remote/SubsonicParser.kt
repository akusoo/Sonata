package com.fadhli.sonata.data.remote

import com.fadhli.sonata.data.library.splitArtists
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import org.json.JSONException
import org.json.JSONObject

/*
 * Pure parsing of Subsonic/OpenSubsonic JSON. Never throws: a body that is not JSON, or has no `subsonic-response`
 * envelope, is SERVER_ERROR. The envelope is read once, here.
 */

/** Parses a `ping` response. Subsonic error codes 40, 41 and 44 are AUTH_FAILED; any other error is SERVER_ERROR. */
internal fun parseSubsonicPing(body: String): SubsonicOutcome<Unit> =
    when (val envelope = readEnvelope(body)) {
        is SubsonicOutcome.Failure -> envelope
        is SubsonicOutcome.Success -> SubsonicOutcome.Success(Unit)
    }

/**
 * Parses a `search3` response: `subsonic-response.searchResult3.song[]`. A song without an `id` or a `title` is skipped
 * (the rest of the page is kept). A missing `song` array is an empty page, not an error.
 */
internal fun parseSubsonicSongs(body: String): SubsonicOutcome<List<RemoteSong>> =
    when (val envelope = readEnvelope(body)) {
        is SubsonicOutcome.Failure -> envelope
        is SubsonicOutcome.Success -> try {
            val array = envelope.value.optJSONObject("searchResult3")?.optJSONArray("song")
            val songs = buildList {
                if (array != null) {
                    for (i in 0 until array.length()) {
                        array.optJSONObject(i)?.let(::parseSong)?.let(::add)
                    }
                }
            }
            SubsonicOutcome.Success(songs)
        } catch (_: JSONException) {
            SubsonicOutcome.Failure(RemoteError.SERVER_ERROR)
        }
    }

/** The `subsonic-response` object when `status` is ok, otherwise the failure it maps to. */
private fun readEnvelope(body: String): SubsonicOutcome<JSONObject> {
    val response = try {
        JSONObject(body).optJSONObject("subsonic-response")
    } catch (_: JSONException) {
        null
    } ?: return SubsonicOutcome.Failure(RemoteError.SERVER_ERROR)
    if (response.optString("status") == "ok") return SubsonicOutcome.Success(response)
    val code = response.optJSONObject("error")?.optInt("code", -1) ?: -1
    return SubsonicOutcome.Failure(if (code in AUTH_ERROR_CODES) RemoteError.AUTH_FAILED else RemoteError.SERVER_ERROR)
}

private val AUTH_ERROR_CODES = setOf(40, 41, 44)

private fun parseSong(json: JSONObject): RemoteSong? {
    val id = json.str("id") ?: return null
    val title = json.str("title") ?: return null
    val artist = json.str("artist")
    val opensubsonicArtists = json.optJSONArray("artists")?.let { array ->
        (0 until array.length()).mapNotNull { array.optJSONObject(it)?.str("name") }
    }.orEmpty()
    val gain = json.optJSONObject("replayGain")?.let {
        RemoteReplayGain(it.dbl("trackGain"), it.dbl("albumGain"), it.dbl("trackPeak"), it.dbl("albumPeak"))
    }
    return RemoteSong(
        id = id,
        title = title,
        artist = artist,
        album = json.str("album"),
        albumId = json.str("albumId"),
        coverArt = json.str("coverArt"),
        durationMs = json.lng("duration")?.let { it * 1000L },
        track = json.int("track"),
        discNumber = json.int("discNumber"),
        year = json.int("year"),
        genre = json.str("genre"),
        suffix = json.str("suffix"),
        bitRate = json.int("bitRate"),
        size = json.lng("size"),
        createdAtEpochSeconds = json.str("created")?.let(::parseEpochSeconds),
        artists = opensubsonicArtists.ifEmpty { artist?.let(::splitArtists).orEmpty() },
        replayGain = gain?.takeIf { it.trackGain != null || it.albumGain != null || it.trackPeak != null || it.albumPeak != null },
    )
}

private fun parseEpochSeconds(text: String): Long? = try {
    OffsetDateTime.parse(text).toEpochSecond()
} catch (_: DateTimeParseException) {
    null
}

private fun JSONObject.str(key: String): String? =
    if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotBlank() } else null

private fun JSONObject.lng(key: String): Long? = if (has(key) && !isNull(key)) optLong(key, -1L).takeIf { it >= 0 } else null

private fun JSONObject.int(key: String): Int? = lng(key)?.let { if (it <= Int.MAX_VALUE) it.toInt() else null }

private fun JSONObject.dbl(key: String): Double? =
    if (has(key) && !isNull(key)) optDouble(key, Double.NaN).takeUnless { it.isNaN() } else null
