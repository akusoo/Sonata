package com.fadhli.sonata.playback

import androidx.media3.common.MediaItem
import android.os.Bundle
import androidx.media3.common.MediaMetadata
import com.fadhli.sonata.data.listen.ListenSource
import com.fadhli.sonata.data.model.Track

/** [MediaMetadata.extras] key holding the [ListenSource] name `PlaybackController` tagged the item with. */
const val EXTRA_LISTEN_SOURCE = "com.fadhli.sonata.LISTEN_SOURCE"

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
 *
 * [source] optionally tags the item for listening history (see [EXTRA_LISTEN_SOURCE]); none by default.
 */
fun Track.toMediaItem(source: ListenSource? = null): MediaItem {
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setArtworkUri(albumArtUri)
        .setTrackNumber(trackNumber)
        .setIsBrowsable(false)
        .setIsPlayable(true)
        .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
        .apply { if (source != null) setExtras(Bundle().apply { putString(EXTRA_LISTEN_SOURCE, source.name) }) }
        .build()

    return MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(contentUri)
        .setMediaMetadata(metadata)
        .build()
}
