package com.fadhli.sonata.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Track ratings (1 to 5 stars). Keyed by `MediaStore` track ID, see [RatingEntity]'s kdoc.
 * The tap rule lives in `RatingRules`; this DAO only stores what it is told.
 */
@Dao
interface RatingDao {

    /** Inserts or replaces the row for [rating].trackId. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rating: RatingEntity)

    /** Removes the row for [trackId]; a no-op when the track has no rating. */
    @Query("DELETE FROM ratings WHERE trackId = :trackId")
    suspend fun deleteRating(trackId: Long)

    /** The current rating for [trackId], or null when unrated. Re-emits on change. */
    @Query("SELECT rating FROM ratings WHERE trackId = :trackId")
    fun ratingFor(trackId: Long): Flow<Int?>

    /** Every stored rating, in no particular order. Re-emits on change. */
    @Query("SELECT * FROM ratings")
    fun all(): Flow<List<RatingEntity>>

    @Query("SELECT * FROM ratings")
    suspend fun allOnce(): List<RatingEntity>

    /** Inserts rows whose track is not rated yet; an existing rating wins (backup merge, i99). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnoringExisting(ratings: List<RatingEntity>)

    @Query("DELETE FROM ratings")
    suspend fun deleteAll()
}
