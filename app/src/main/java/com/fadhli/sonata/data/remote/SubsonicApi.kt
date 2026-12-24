package com.fadhli.sonata.data.remote

/**
 * The only network surface of the remote library. Every method returns an outcome, never throws for a server or network
 * failure. The real implementation is [HttpSubsonicApi]; tests use a fake and no test touches the network.
 */
interface SubsonicApi {
    /** `ping.view`: OK, or AUTH_FAILED / UNREACHABLE / SERVER_ERROR. */
    suspend fun ping(server: RemoteServer): SubsonicOutcome<Unit>

    /** `search3.view` with an empty query, `songCount=count`, `songOffset=offset`, no artists or albums. */
    suspend fun songsPage(server: RemoteServer, offset: Int, count: Int): SubsonicOutcome<List<RemoteSong>>
}
