package com.fadhli.sonata.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * The online genre of one album (i117-a), keyed by `onlineAlbumKey` (the same key as `online_album_art`). A file genre is
 * never in this table; an online genre is.
 *
 * @property key `onlineAlbumKey(title, artist)`, the primary key.
 * @property genre the MusicBrainz name as stored (not title-cased), null for a NOT_FOUND-style row (nothing usable).
 * @property source `OnlineGenreSource` name: RELEASE_GROUP or ARTIST.
 * @property mbid the release group id or the artist id the genre came from, null when nothing was found.
 * @property fetchedAt epoch millis of the lookup; a null-genre row is retried after 90 days.
 */
@Entity(tableName = "online_genre")
data class OnlineGenreEntity(
    @PrimaryKey val key: String,
    val genre: String?,
    val source: String,
    val mbid: String?,
    val fetchedAt: Long,
)
