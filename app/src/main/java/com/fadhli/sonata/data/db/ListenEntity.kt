package com.fadhli.sonata.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One PLAY INSTANCE: raw data for every item that actually played (more than 0 ms of playing time), whether
 * it ended up listened or skipped. The listened/skipped split is derived (`ListenRules`), never stored.
 *
 * [trackId] is the `MediaStore` `_ID`, a plain column and not an FK, for the same reason as
 * [FavoriteEntity.trackId]: rows of deleted files stay and simply resolve to nothing.
 *
 * @property startedAt wall clock epoch millis when the instance first started playing.
 * @property listenedMs accumulated playing time (pauses and forward seeks add nothing, seeking back subtracts nothing).
 * @property durationMs track duration, null when unknown.
 * @property source `ListenSource` name; read it back with `ListenSource.fromStored`.
 */
@Entity(
    tableName = "listens",
    indices = [Index("trackId"), Index("startedAt")],
)
data class ListenEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: Long,
    val startedAt: Long,
    val listenedMs: Long,
    val durationMs: Long?,
    val source: String,
)
