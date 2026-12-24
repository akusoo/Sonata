package com.fadhli.sonata.data.db

import android.content.Context
import androidx.room.AutoMigration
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
    entities = [PlaylistEntity::class, PlaylistTrackEntity::class, FavoriteEntity::class, PlayCountEntity::class, ListenEntity::class, RatingEntity::class, OnlineAlbumArtEntity::class, OnlineGenreEntity::class, RemoteTrackEntity::class],
    version = SonataDatabase.VERSION,
    // 1 -> 2: PlaylistEntity.pinnedAt (nullable, additive). Schema history
    // lives in app/schemas/ (1.json is the shipped v1 baseline, never edit
    // it). There is deliberately no fallbackToDestructiveMigration in
    // [build]: this database holds the user's real playlists, so a missing
    // migration must fail loudly rather than wipe them.
    // 2 -> 3: new play_counts table (additive, user tap counts for "most played").
    // 3 -> 4: new listens table (additive, raw play history; listened/skipped is derived in code).
    // 4 -> 5: new ratings table (additive, 1 to 5 star track ratings keyed by MediaStore track ID).
    // 5 -> 6: new online_album_art table (additive, i116-a Online sources cache keyed by album key).
    // 6 -> 7: new online_genre table (additive, i117-a genres for untagged albums, keyed by album key).
    // 7 -> 8: new remote_track table (additive, i135-a remote catalog with stable negative ids).
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8),
    ],
    exportSchema = true,
)
abstract class SonataDatabase : RoomDatabase() {

    abstract fun playlistDao(): PlaylistDao

    abstract fun favoriteDao(): FavoriteDao

    abstract fun playCountDao(): PlayCountDao

    abstract fun listenDao(): ListenDao

    abstract fun ratingDao(): RatingDao

    abstract fun onlineAlbumArtDao(): OnlineAlbumArtDao

    abstract fun onlineGenreDao(): OnlineGenreDao

    abstract fun remoteTrackDao(): RemoteTrackDao

    companion object {
        /** The schema version: shared by the `@Database` annotation, the device-info report (i98) and the crash report (i97) so they cannot drift. */
        const val VERSION = 8

        private const val DATABASE_NAME = "sonata.db"

        /** [name] is overridable only so the migration test opens a scratch file through this exact builder. */
        fun build(context: Context, name: String = DATABASE_NAME): SonataDatabase =
            Room.databaseBuilder(context.applicationContext, SonataDatabase::class.java, name)
                .build()
    }
}
