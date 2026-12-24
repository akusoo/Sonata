package com.fadhli.sonata.data.remote

import java.net.URI
import java.net.URISyntaxException
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

/* Pure functions: no network, no Android. Never log what they return, the URL carries the token. */

/** Result of checking the base URL the user typed. */
sealed interface ServerUrlCheck {
    /** [baseUrl] is trimmed, has no trailing slash, and uses https. */
    data class Valid(val baseUrl: String) : ServerUrlCheck

    /** A plain `http://` URL: refused, nothing is stored. */
    data object NotHttps : ServerUrlCheck

    /** Blank, not a URL, or no host. */
    data object Invalid : ServerUrlCheck

    /** The URL is fine but the password could not be encrypted (Keystore unavailable): nothing is stored. */
    data object StorageFailed : ServerUrlCheck
}

/** Trims, drops trailing slashes and validates the base URL typed in Settings. */
fun checkServerUrl(raw: String): ServerUrlCheck {
    val trimmed = raw.trim().trimEnd('/')
    if (trimmed.isEmpty()) return ServerUrlCheck.Invalid
    val uri = try {
        URI(trimmed)
    } catch (_: URISyntaxException) {
        return ServerUrlCheck.Invalid
    }
    return when (uri.scheme?.lowercase()) {
        "https" -> if (uri.host.isNullOrEmpty()) ServerUrlCheck.Invalid else ServerUrlCheck.Valid(trimmed)
        "http" -> ServerUrlCheck.NotHttps
        else -> ServerUrlCheck.Invalid
    }
}

/** A fresh random salt for one request: hex, at least six characters. */
fun newSubsonicSalt(random: SecureRandom = SecureRandom()): String {
    val bytes = ByteArray(SALT_BYTES)
    random.nextBytes(bytes)
    return bytes.toHex()
}

/** Subsonic token auth: lowercase hex of `md5(password + salt)`. */
fun subsonicToken(password: String, salt: String): String =
    MessageDigest.getInstance("MD5").digest((password + salt).toByteArray(Charsets.UTF_8)).toHex()

/**
 * The full request URL: `<baseUrl>/rest/<endpoint>.view?` followed by the auth params (`u`, `t`, `s`, `v`, `c`, `f`) and
 * [params], all URL-encoded. The password never appears in the URL. Requires an https base URL.
 */
fun buildSubsonicUrl(
    server: RemoteServer,
    endpoint: String,
    params: Map<String, String> = emptyMap(),
    salt: String,
): String {
    require(server.baseUrl.startsWith("https://")) { "remote base URL must be https" }
    val all = linkedMapOf(
        "u" to server.username,
        "t" to subsonicToken(server.password, salt),
        "s" to salt,
        "v" to API_VERSION,
        "c" to CLIENT_NAME,
        "f" to "json",
    )
    all.putAll(params)
    val query = all.entries.joinToString("&") { (k, v) -> "${encode(k)}=${encode(v)}" }
    return "${server.baseUrl.trimEnd('/')}/rest/$endpoint.view?$query"
}

/** `stream` URL for one song. SMALLER adds `format=opus&maxBitRate=128`; ORIGINAL adds nothing. */
fun buildStreamUrl(server: RemoteServer, songId: String, quality: RemoteStreamQuality, salt: String): String {
    val params = linkedMapOf("id" to songId)
    if (quality == RemoteStreamQuality.SMALLER) {
        params["format"] = "opus"
        params["maxBitRate"] = "128"
    }
    return buildSubsonicUrl(server, "stream", params, salt)
}

/** `getCoverArt` URL for [coverArtId] at [size] pixels (used by i135-c). */
fun buildCoverArtUrl(server: RemoteServer, coverArtId: String, size: Int, salt: String): String =
    buildSubsonicUrl(server, "getCoverArt", mapOf("id" to coverArtId, "size" to size.toString()), salt)

private const val API_VERSION = "1.16.1"
private const val CLIENT_NAME = "sonata"
private const val SALT_BYTES = 6

private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
