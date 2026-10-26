package com.fadhli.sonata.data.db

import kotlinx.coroutines.flow.Flow

/*
 * STUB (i66-a, tests first). This is the contract the tests pin, not the
 * implementation. The implementer must:
 *  - add `@Dao` and the Room annotations to every method (no annotations yet
 *    on purpose: Room would reject an un-annotated abstract method, and a
 *    `@Query` against a `ratings` table would fail until the entity is in
 *    SonataDatabase),
 *  - add `RatingEntity::class` to SonataDatabase's entities, bump the version
 *    to 5, add `AutoMigration(from = 4, to = 5)`, and add the real
 *    `abstract fun ratingDao(): RatingDao` member,
 *  - delete the stub extension `SonataDatabase.ratingDao()` below.
 */
interface RatingDao {

    /** Inserts or replaces the row for [rating].trackId. */
    suspend fun upsert(rating: RatingEntity)

    /** Removes the row for [trackId]; a no-op when the track has no rating. */
    suspend fun deleteRating(trackId: Long)

    /** The current rating for [trackId], or null when unrated. Re-emits on change. */
    fun ratingFor(trackId: Long): Flow<Int?>

    /** Every stored rating, in no particular order. Re-emits on change. */
    fun all(): Flow<List<RatingEntity>>
}

/**
 * STUB, temporary: lets the RatingDao test compile before SonataDatabase
 * gains the real accessor. Calling it throws, so the DAO tests fail at
 * runtime with "not implemented", not at compile time. Delete this when
 * the real member is added to SonataDatabase.
 */
fun SonataDatabase.ratingDao(): RatingDao = TODO("RatingDao: SonataDatabase.ratingDao() is not implemented yet (i66-a)")
