package com.fadhli.sonata.data.rating

import com.fadhli.sonata.data.db.RatingDao
import kotlinx.coroutines.flow.Flow

/**
 * STUB (i66-a, tests first). Contract only; bodies are `TODO()`.
 *
 * Constructor contract: [clock] supplies the `updatedAt` stamp, defaulting to
 * the wall clock in production. Tests inject a fixed or mutable clock, the
 * same way the DAO takes `addedAt` from its caller. Keep this signature.
 *
 * Contract:
 *  - [rating] and [ratings] pass the DAO's flows through (no extra caching).
 *  - [onStarTapped] first validates [star] with [RatingRules] (out of range
 *    throws before any DAO call), then reads the current value with
 *    `ratingDao.ratingFor(trackId).first()`, then either deletes the row
 *    (cleared) or upserts `RatingEntity(trackId, next, clock())`.
 */
class RatingRepository(
    private val ratingDao: RatingDao,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    /** The rating for [trackId], null when unrated. */
    fun rating(trackId: Long): Flow<Int?> = TODO("RatingRepository.rating is not implemented yet (i66-a)")

    /** Every rated track as trackId -> rating. */
    fun ratings(): Flow<Map<Long, Int>> = TODO("RatingRepository.ratings is not implemented yet (i66-a)")

    /** Applies a star tap to [trackId] per [RatingRules.nextRating]. Throws [IllegalArgumentException] for an out-of-range [star]. */
    suspend fun onStarTapped(trackId: Long, star: Int): Unit = TODO("RatingRepository.onStarTapped is not implemented yet (i66-a)")
}
