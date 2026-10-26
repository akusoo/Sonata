package com.fadhli.sonata.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A 1-to-5 star rating for one track. [trackId] is the `MediaStore` `_ID`:
 * the primary key here, not a Room foreign key, for the same reason as
 * [FavoriteEntity.trackId] (the track itself lives in `MediaStore`, not Room).
 *
 * A track with no rating has no row. Tapping the current star clears the
 * rating by deleting the row, so [rating] is always in 1..5 for a stored row.
 *
 * @property rating the star count, 1..5 (validated by `RatingRules`, not in SQL).
 * @property updatedAt epoch millis of the last change, supplied by the caller
 *   (like [FavoriteEntity.addedAt]) so the DAO stays free of a clock.
 */
@Entity(tableName = "ratings")
data class RatingEntity(
    @PrimaryKey val trackId: Long,
    val rating: Int,
    val updatedAt: Long,
)
