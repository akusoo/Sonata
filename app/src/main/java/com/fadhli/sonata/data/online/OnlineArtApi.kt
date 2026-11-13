package com.fadhli.sonata.data.online

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException

/**
 * The three requests the Online sources feature makes. An interface so the repository and queue tests run on a fake
 * (no test touches the network). Every method returns null/false on any failure: the caller treats that as temporary.
 */
interface OnlineArtApi {
    /** MusicBrainz release search for an album; null on failure. An empty list is a successful empty result. */
    suspend fun searchReleases(albumTitle: String, albumArtist: String): List<MusicBrainzRelease>?

    /** MusicBrainz release lookup, `cover-art-archive.front`; null on failure. */
    suspend fun frontArtFlag(releaseId: String): Boolean?

    /** Cover Art Archive `front-500` image of [releaseId] saved to [target] (temp file + rename); false on failure. */
    suspend fun downloadFront500(releaseId: String, target: File): Boolean

    /** MusicBrainz artist search for the genre fallback (i117-a); null on failure. Default: not supported (failure). */
    suspend fun searchArtists(artistName: String): List<MusicBrainzArtist>? = null

    /** Genres of a release group (`inc=genres`); null on failure, an empty list is a successful empty result. */
    suspend fun releaseGroupGenres(releaseGroupId: String): List<MusicBrainzGenre>? = null

    /** Genres of an artist (`inc=genres`); null on failure. */
    suspend fun artistGenres(artistId: String): List<MusicBrainzGenre>? = null
}

/**
 * The real [OnlineArtApi]: MusicBrainz web service v2 (JSON) and the Cover Art Archive, over [OnlineHttpClient].
 * MusicBrainz calls wait on the shared [limiter] (one request per second, process-wide); [allowed] is re-checked
 * right before each request goes out, after any wait.
 */
class HttpOnlineArtApi internal constructor(
    private val client: OnlineHttpClient,
    private val limiter: MusicBrainzRateLimiter,
    private val allowed: () -> Boolean,
) : OnlineArtApi {

    constructor(userAgent: String, limiter: MusicBrainzRateLimiter, allowed: () -> Boolean) :
        this(OnlineHttpClient(userAgent), limiter, allowed)

    override suspend fun searchReleases(albumTitle: String, albumArtist: String): List<MusicBrainzRelease>? {
        val body = musicBrainzGet(musicBrainzReleaseSearchUrl(albumTitle, albumArtist)) ?: return null
        return try {
            parseMusicBrainzReleases(body)
        } catch (_: JSONException) {
            null
        }
    }

    override suspend fun frontArtFlag(releaseId: String): Boolean? {
        val body = musicBrainzGet(musicBrainzReleaseLookupUrl(releaseId)) ?: return null
        return try {
            parseFrontArtFlag(body)
        } catch (_: JSONException) {
            null
        }
    }

    override suspend fun downloadFront500(releaseId: String, target: File): Boolean {
        if (!allowed()) return false
        return withContext(Dispatchers.IO) {
            client.downloadTo("https://coverartarchive.org/release/$releaseId/front-500", target)
        }
    }

    override suspend fun searchArtists(artistName: String): List<MusicBrainzArtist>? =
        musicBrainzGet(musicBrainzArtistSearchUrl(artistName))?.let { body ->
            try {
                parseMusicBrainzArtists(body)
            } catch (_: JSONException) {
                null
            }
        }

    override suspend fun releaseGroupGenres(releaseGroupId: String): List<MusicBrainzGenre>? =
        genresFrom(musicBrainzReleaseGroupGenresUrl(releaseGroupId))

    override suspend fun artistGenres(artistId: String): List<MusicBrainzGenre>? =
        genresFrom(musicBrainzArtistGenresUrl(artistId))

    private suspend fun genresFrom(url: String): List<MusicBrainzGenre>? =
        musicBrainzGet(url)?.let { body ->
            try {
                parseMusicBrainzGenres(body)
            } catch (_: JSONException) {
                null
            }
        }

    private suspend fun musicBrainzGet(url: String): String? {
        if (!allowed()) return null
        limiter.acquire()
        if (!allowed()) return null
        return withContext(Dispatchers.IO) { client.getText(url) }
    }
}
