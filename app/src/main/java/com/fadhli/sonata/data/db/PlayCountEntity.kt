package com.fadhli.sonata.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * How many times the user tapped a specific track to play it. [trackId] is the `MediaStore` `_ID`
 * (a plain primary key, not an FK, for the same reason as [FavoriteEntity.trackId]).
 *
 * Only a deliberate tap counts (see `PlaybackController.playQueue`'s `countAsUserPick`): auto-advance,
 * smart-shuffle top-ups, play all and shuffle never write here.
 *
 * @property lastTappedAt epoch millis of the latest tap; breaks ties between equal counts.
 */
@Entity(tableName = "play_counts")
data class PlayCountEntity(
    @PrimaryKey val trackId: Long,
    val count: Int,
    val lastTappedAt: Long,
)
