package com.fadhli.sonata.data.online

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Outcome of [OnlineHttpClient.getTextResult]. */
internal sealed interface HttpTextResult {
    data class Body(val text: String) : HttpTextResult

    /** The server answered with an error status, a bad redirect or an oversized body. */
    data object HttpError : HttpTextResult

    /** Nothing answered (offline, DNS, refused, timeout). */
    data object NoConnection : HttpTextResult
}

/**
 * The only HTTP code in Sonata (i116-a): `java.net.HttpURLConnection`, no library. Blocking, so callers run it on
 * `Dispatchers.IO`, never on the main thread. Every failure (no network, timeout, non-200, bad redirect, oversized
 * body) is swallowed and reported as null/false: the feature is silent by design.
 *
 * Redirects are handled here, not by `HttpURLConnection` (it will not follow a redirect that changes protocol, and the
 * Cover Art Archive redirects to archive.org). Only `https` targets are followed, at most [MAX_REDIRECTS] hops, and the
 * User-Agent is sent on every hop.
 */
internal class OnlineHttpClient(private val userAgent: String) {

    /** The body of a 200 response as text, or null on any failure. */
    fun getText(url: String, accept: String = "application/json"): String? {
        val connection = open(url, accept) ?: return null
        return try {
            val bytes = connection.inputStream.use { it.readLimited(MAX_JSON_BYTES) } ?: return null
            String(bytes, Charsets.UTF_8)
        } catch (_: IOException) {
            null
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Like [getText] but tells a server that answered with an error (non-200, bad redirect, oversized body) from no
     * connection at all (timeout, DNS, refused). With [sameHostOnly] a redirect to another host or port is refused (HttpError), so
     * credentials in the URL never follow a redirect elsewhere. Used by the remote library (i135), which maps them to different states.
     */
    fun getTextResult(url: String, accept: String = "application/json", sameHostOnly: Boolean = false): HttpTextResult {
        val opened = openDetailed(url, accept, sameHostOnly)
        val connection = when (opened) {
            is Opened.Connected -> opened.connection
            Opened.NoConnection -> return HttpTextResult.NoConnection
            Opened.HttpError -> return HttpTextResult.HttpError
        }
        return try {
            val bytes = connection.inputStream.use { it.readLimited(MAX_JSON_BYTES) }
            if (bytes == null) HttpTextResult.HttpError else HttpTextResult.Body(String(bytes, Charsets.UTF_8))
        } catch (_: IOException) {
            HttpTextResult.NoConnection
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Downloads a 200 response into [target]: written to `<target>.tmp` first, then renamed over [target], so a reader
     * never sees a half-written image. Returns false (and leaves no temp file) on any failure or an empty body.
     */
    fun downloadTo(url: String, target: File): Boolean {
        val connection = open(url, "image/*") ?: return false
        val temp = File(target.parentFile, target.name + ".tmp")
        return try {
            target.parentFile?.mkdirs()
            var total = 0L
            connection.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        if (total > MAX_IMAGE_BYTES) throw IOException("image too large")
                        output.write(buffer, 0, n)
                    }
                }
            }
            if (total == 0L) throw IOException("empty body")
            if (target.exists() && !target.delete()) throw IOException("cannot replace $target")
            if (!temp.renameTo(target)) throw IOException("cannot rename $temp")
            true
        } catch (_: IOException) {
            temp.delete()
            false
        } catch (_: SecurityException) {
            temp.delete()
            false
        } finally {
            connection.disconnect()
        }
    }

    /** Opens [url] and follows redirects by hand; returns a connection with a 200 response, or null. */
    private fun open(url: String, accept: String): HttpURLConnection? =
        (openDetailed(url, accept, sameHostOnly = false) as? Opened.Connected)?.connection

    private sealed interface Opened {
        class Connected(val connection: HttpURLConnection) : Opened

        /** The server answered, but not with a usable 200 (or the redirect chain was bad). */
        data object HttpError : Opened

        /** No answer at all: DNS, refused, timeout, TLS failure. */
        data object NoConnection : Opened
    }

    private fun openDetailed(url: String, accept: String, sameHostOnly: Boolean): Opened {
        var current = try {
            URL(url)
        } catch (_: IOException) {
            return Opened.HttpError
        }
        repeat(MAX_REDIRECTS + 1) {
            if (current.protocol != "https") return Opened.HttpError
            val connection = try {
                (current.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("User-Agent", userAgent)
                    setRequestProperty("Accept", accept)
                }
            } catch (_: IOException) {
                return Opened.NoConnection
            } catch (_: ClassCastException) {
                return Opened.HttpError
            }
            try {
                when (val code = connection.responseCode) {
                    HttpURLConnection.HTTP_OK -> return Opened.Connected(connection)
                    301, 302, 303, 307, 308 -> {
                        val location = connection.getHeaderField("Location")
                        connection.disconnect()
                        if (location.isNullOrBlank()) return Opened.HttpError
                        val next = URL(current, location)
                        if (sameHostOnly && (next.host != current.host || next.port != current.port)) return Opened.HttpError
                        current = next
                    }
                    else -> {
                        connection.disconnect()
                        return Opened.HttpError
                    }
                }
            } catch (_: IOException) {
                connection.disconnect()
                return Opened.NoConnection
            }
        }
        return Opened.HttpError
    }

    private fun java.io.InputStream.readLimited(limit: Int): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val n = read(buffer)
            if (n < 0) break
            if (out.size() + n > limit) return null
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    private companion object {
        const val MAX_REDIRECTS = 5
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 20_000
        const val MAX_JSON_BYTES = 4 * 1024 * 1024
        const val MAX_IMAGE_BYTES = 8L * 1024 * 1024
    }
}
