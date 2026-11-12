package com.fadhli.sonata.data.online

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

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
    private fun open(url: String, accept: String): HttpURLConnection? {
        var current = try {
            URL(url)
        } catch (_: IOException) {
            return null
        }
        repeat(MAX_REDIRECTS + 1) {
            if (current.protocol != "https") return null
            val connection = try {
                (current.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("User-Agent", userAgent)
                    setRequestProperty("Accept", accept)
                }
            } catch (_: IOException) {
                return null
            } catch (_: ClassCastException) {
                return null
            }
            try {
                when (val code = connection.responseCode) {
                    HttpURLConnection.HTTP_OK -> return connection
                    301, 302, 303, 307, 308 -> {
                        val location = connection.getHeaderField("Location")
                        connection.disconnect()
                        if (location.isNullOrBlank()) return null
                        current = URL(current, location)
                    }
                    else -> {
                        connection.disconnect()
                        return null
                    }
                }
            } catch (_: IOException) {
                connection.disconnect()
                return null
            }
        }
        return null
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
