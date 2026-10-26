package com.fadhli.sonata.data.m3u

import android.net.Uri
import com.fadhli.sonata.data.model.Track
import io.mockk.every
import io.mockk.mockk

/**
 * Track and entry fixtures for the M3U JVM tests (i55-a). The Uri fields are relaxed mocks: android.jar's
 * Uri throws "not mocked" on the plain JVM, and nothing in the M3U code reads a URI.
 */
internal fun m3uTrack(
    id: Long,
    title: String = "Track $id",
    artist: String = "Artist",
    durationMs: Long = 180_000L,
    folder: String = "Music/",
    fileName: String = "$title.mp3",
    dataPath: String = "",
): Track = Track(
    id = id,
    title = title,
    artist = artist,
    artistId = 1L,
    album = "Album",
    albumId = 1L,
    durationMs = durationMs,
    trackNumber = null,
    dateAddedSeconds = 0L,
    contentUri = fakeUri("content:$id"),
    albumArtUri = fakeUri("art:1"),
    folder = folder,
    fileName = fileName,
    dataPath = dataPath,
)

internal fun m3uEntry(
    path: String,
    extArtist: String? = null,
    extTitle: String? = null,
    durationSeconds: Int? = null,
): M3uEntry = M3uEntry(path = path, extTitle = extTitle, extArtist = extArtist, durationSeconds = durationSeconds)

private fun fakeUri(tag: String): Uri {
    val uri = mockk<Uri>(relaxed = true)
    every { uri.toString() } returns tag
    return uri
}
