package com.fadhli.sonata.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * What the Online sources feature (i116) knows about one album, keyed by `onlineAlbumKey` (never the MediaStore album
 * id). The image path is derived from the key, so it is not stored.
 *
 * @property status `OnlineArtStatus` name: FOUND, NOT_FOUND or REMOVED (REMOVED is written by i116-c).
 * @property releaseId the MusicBrainz release the cover came from, null for NOT_FOUND.
 * @property releaseGroupId its release group (i117-a reuses it).
 * @property candidateIds comma-joined release ids, best first, for i116-c's "change cover".
 * @property fetchedAt epoch millis of the last lookup; NOT_FOUND is retried 90 days later.
 */
@Entity(tableName = "online_album_art")
data class OnlineAlbumArtEntity(
    @PrimaryKey val albumKey: String,
    val status: String,
    val releaseId: String?,
    val releaseGroupId: String?,
    val candidateIds: String?,
    val fetchedAt: Long,
)
