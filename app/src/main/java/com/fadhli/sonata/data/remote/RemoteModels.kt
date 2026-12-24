package com.fadhli.sonata.data.remote

/*
 * Remote library (i135, decision 2/3): the models shared by the client, the catalog and the sync. See
 * `docs/ARCHITECTURE.md`, "Remote library".
 */

/**
 * The one server the user configured: [baseUrl] is already normalized (see [checkServerUrl]).
 * [toString] is redacted on purpose: the URL may carry a secret path key and the password must never reach a log.
 */
data class RemoteServer(
    val baseUrl: String,
    val username: String,
    val password: String,
) {
    override fun toString(): String = "RemoteServer(<redacted>)"
}

/** What a Subsonic call can fail with. Every failure is silent in the UI; this is only for state and the last sync. */
enum class RemoteError { AUTH_FAILED, UNREACHABLE, SERVER_ERROR }

/** A parsed Subsonic response: the value, or the reason it failed. Parsing never throws. */
sealed interface SubsonicOutcome<out T> {
    data class Success<out T>(val value: T) : SubsonicOutcome<T>

    data class Failure(val error: RemoteError) : SubsonicOutcome<Nothing>
}

/** One song of the remote catalog, as the server reports it. Every field but [id] and [title] is optional. */
data class RemoteSong(
    val id: String,
    val title: String,
    val artist: String? = null,
    val album: String? = null,
    val albumId: String? = null,
    val coverArt: String? = null,
    val durationMs: Long? = null,
    val track: Int? = null,
    val discNumber: Int? = null,
    val year: Int? = null,
    val genre: String? = null,
    val suffix: String? = null,
    val bitRate: Int? = null,
    val size: Long? = null,
    /** The server's `created` (the "date added") as epoch seconds; null when missing or unparseable. */
    val createdAtEpochSeconds: Long? = null,
    /**
     * The credited artists: the OpenSubsonic `artists[]` names when the server sends them, otherwise [artist] split with
     * `splitArtists`. Empty only when there is no artist at all.
     */
    val artists: List<String> = emptyList(),
    val replayGain: RemoteReplayGain? = null,
)

/** OpenSubsonic `replayGain` values, as the server reports them (dB for gains, linear for peaks). */
data class RemoteReplayGain(
    val trackGain: Double? = null,
    val albumGain: Double? = null,
    val trackPeak: Double? = null,
    val albumPeak: Double? = null,
)

/** Quality of remote streams on mobile data. SMALLER transcodes to opus at 128 kbps; ORIGINAL plays the file as stored. */
enum class RemoteStreamQuality { SMALLER, ORIGINAL }

/** The last sync's outcome, as shown in Settings. [Ok] carries the number of songs the complete or partial run saw. */
sealed interface RemoteSyncResult {
    data class Ok(val songCount: Int) : RemoteSyncResult

    data object AuthFailed : RemoteSyncResult

    data object Unreachable : RemoteSyncResult

    data object ServerError : RemoteSyncResult
}

/** The state the Settings UI and the library read. See `docs/ARCHITECTURE.md`, "Remote library". */
enum class RemoteServerState { OFF, NOT_CONFIGURED, NEEDS_PASSWORD, REACHABLE, UNREACHABLE, AUTH_FAILED }
