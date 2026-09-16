package com.fadhli.sonata.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.fadhli.sonata.data.model.Track

/**
 * Builds a Media3 [MediaItem] (with full [MediaMetadata]) from a library
 * [Track].
 *
 * Pulled out of [PlaybackService] as a pure function so this field-mapping
 * logic is unit-testable on the JVM without Robolectric or a real player
 * instance — see `docs/CONVENTIONS.md`.
 *
 * [MediaItem.mediaId] is set to the MediaStore track ID (as a string) so a
 * queue built from these items can be matched back to the [Track] it came
 * from — e.g. by [androidx.media3.session.MediaController] consumers in
 * `PlaybackController` (a later roadmap item) — without re-parsing the
 * content URI.
 */
fun Track.toMediaItem(): MediaItem {
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setArtworkUri(albumArtUri)
        .setTrackNumber(trackNumber)
        .setIsBrowsable(false)
        .setIsPlayable(true)
        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
        .build()

    return MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(contentUri)
        .setMediaMetadata(metadata)
        .build()
}
