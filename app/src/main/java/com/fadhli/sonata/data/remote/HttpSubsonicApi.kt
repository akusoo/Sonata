package com.fadhli.sonata.data.remote

import com.fadhli.sonata.data.online.HttpTextResult
import com.fadhli.sonata.data.online.OnlineHttpClient
import java.security.SecureRandom

/**
 * The real [SubsonicApi]: blocking HTTP over [OnlineHttpClient] (so callers run it off the main thread), a fresh salt
 * per request. A non-200 answer is SERVER_ERROR, no connection is UNREACHABLE. The URL carries the token, so it is
 * never logged.
 */
internal class HttpSubsonicApi(
    private val http: OnlineHttpClient,
    private val random: SecureRandom = SecureRandom(),
) : SubsonicApi {

    override suspend fun ping(server: RemoteServer): SubsonicOutcome<Unit> =
        request(server, "ping", emptyMap(), ::parseSubsonicPing)

    override suspend fun songsPage(server: RemoteServer, offset: Int, count: Int): SubsonicOutcome<List<RemoteSong>> =
        request(
            server,
            "search3",
            mapOf(
                "query" to "",
                "songCount" to count.toString(),
                "songOffset" to offset.toString(),
                "artistCount" to "0",
                "albumCount" to "0",
            ),
            ::parseSubsonicSongs,
        )

    private fun <T> request(
        server: RemoteServer,
        endpoint: String,
        params: Map<String, String>,
        parse: (String) -> SubsonicOutcome<T>,
    ): SubsonicOutcome<T> {
        val url = try {
            buildSubsonicUrl(server, endpoint, params, newSubsonicSalt(random))
        } catch (_: IllegalArgumentException) {
            return SubsonicOutcome.Failure(RemoteError.SERVER_ERROR)
        }
        return when (val result = http.getTextResult(url, sameHostOnly = true)) {
            is HttpTextResult.Body -> parse(result.text)
            HttpTextResult.HttpError -> SubsonicOutcome.Failure(RemoteError.SERVER_ERROR)
            HttpTextResult.NoConnection -> SubsonicOutcome.Failure(RemoteError.UNREACHABLE)
        }
    }
}
