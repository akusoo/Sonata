package com.fadhli.sonata.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Favorites (liked songs). Keyed by `MediaStore` track ID, see
 * [FavoriteEntity]'s kdoc for why it's a plain `Long` primary key rather
 * than an FK.
 */
@Dao
interface FavoriteDao {

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE trackId = :trackId)")
    fun isFavorite(trackId: Long): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE trackId = :trackId)")
    suspend fun isFavoriteOnce(trackId: Long): Boolean

    @Query("SELECT trackId FROM favorites ORDER BY addedAt DESC")
    fun favoriteTrackIds(): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE trackId = :trackId")
    suspend fun removeFavorite(trackId: Long)

    /**
     * Flips [trackId]'s favorite status: removes it if it's currently
     * favorited, adds it (with [addedAt] as the liked-at timestamp)
     * otherwise. [addedAt] is a caller-supplied value rather than a clock
     * read inside the DAO so the call site (a future ViewModel) stays in
     * control of — and able to fake — time, consistent with
     * [PlaylistEntity.createdAt].
     */
    @Transaction
    suspend fun toggleFavorite(trackId: Long, addedAt: Long) {
        if (isFavoriteOnce(trackId)) {
            removeFavorite(trackId)
        } else {
            addFavorite(FavoriteEntity(trackId, addedAt))
        }
    }

    /** Every favorite, newest first. Re-emits on change (backup export, i99). */
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun all(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites")
    suspend fun allOnce(): List<FavoriteEntity>

    /** Inserts rows whose track is not favorited yet; an existing row (and its `addedAt`) is kept (backup merge, i99). */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnoringExisting(favorites: List<FavoriteEntity>)

    @Query("DELETE FROM favorites")
    suspend fun deleteAll()
}
