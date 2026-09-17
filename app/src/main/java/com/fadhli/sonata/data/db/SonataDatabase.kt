package com.fadhli.sonata.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Room database for Sonata's user-generated data — playlists, playlist
 * membership/ordering, favorites. Deliberately does **not** hold library
 * data (tracks/albums/artists); that stays in `MediaStore`, queried live via
 * `data/library/MediaLibraryRepository`, per `docs/ARCHITECTURE.md`.
 *
 * Constructed once via [build], called from `SonataApplication`'s existing
 * manual service-locator `by lazy` pattern (see `mediaLibraryRepository`/
 * `playbackController` there) — no DI framework, per `docs/CONVENTIONS.md`.
 */
@Database(
    entities = [PlaylistEntity::class, PlaylistTrackEntity::class, FavoriteEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class SonataDatabase : RoomDatabase() {

    abstract fun playlistDao(): PlaylistDao

    abstract fun favoriteDao(): FavoriteDao

    companion object {
        private const val DATABASE_NAME = "sonata.db"

        fun build(context: Context): SonataDatabase =
            Room.databaseBuilder(context.applicationContext, SonataDatabase::class.java, DATABASE_NAME)
                .build()
    }
}
