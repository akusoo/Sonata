package com.fadhli.sonata.data.rating

import com.fadhli.sonata.data.db.RatingDao
import com.fadhli.sonata.data.db.RatingEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * 1 to 5 star track ratings, stored in Room by `MediaStore` track ID (i66-a). Separate from favorites.
 *
 * [clock] supplies the `updatedAt` stamp, defaulting to the wall clock; tests inject a fixed one.
 */
class RatingRepository(
    private val ratingDao: RatingDao,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    /** The rating for [trackId], null when unrated. */
    fun rating(trackId: Long): Flow<Int?> = ratingDao.ratingFor(trackId)

    /** Every rated track as trackId -> rating. */
    fun ratings(): Flow<Map<Long, Int>> =
        ratingDao.all().map { rows -> rows.associate { it.trackId to it.rating } }

    /**
     * Applies a star tap to [trackId] per [RatingRules.nextRating]: sets the star, or clears the
     * rating when it is already that star. Throws [IllegalArgumentException] for an out-of-range
     * [star], before any DAO call.
     */
    suspend fun onStarTapped(trackId: Long, star: Int) {
        require(star in RatingRules.MIN_STARS..RatingRules.MAX_STARS) {
            "star must be ${RatingRules.MIN_STARS}..${RatingRules.MAX_STARS}, was $star"
        }
        val current = ratingDao.ratingFor(trackId).first()
        val next = RatingRules.nextRating(current, star)
        if (next == null) {
            ratingDao.deleteRating(trackId)
        } else {
            ratingDao.upsert(RatingEntity(trackId, next, clock()))
        }
    }
}
