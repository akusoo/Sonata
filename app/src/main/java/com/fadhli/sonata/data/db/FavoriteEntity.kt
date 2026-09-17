package com.fadhli.sonata.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A "liked" track. [trackId] is the `MediaStore` `_ID` — the primary key
 * here, not a Room foreign key, for the same reason as
 * [PlaylistTrackEntity.trackId]: the track itself lives in `MediaStore`,
 * not Room.
 *
 * @property addedAt epoch millis this track was favorited, supplied by the
 *   caller so [FavoriteDao.toggleFavorite] stays testable without mocking a
 *   clock inside the DAO.
 */
@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val trackId: Long,
    val addedAt: Long,
)
