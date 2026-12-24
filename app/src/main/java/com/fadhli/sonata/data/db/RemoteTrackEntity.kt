package com.fadhli.sonata.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import org.json.JSONArray

/**
 * One song of the remote (Subsonic/Navidrome) catalog (i135-a). Deliberate exception to "do not cache the library": the
 * server is not on the phone, so the catalog must be.
 *
 * [id] is always NEGATIVE, assigned once per [remoteId] and never reused or changed: it is the id every existing feature
 * (favorites, playlists, ratings, listens, play counts) stores, so it must stay stable. Rows are never deleted; a song a
 * complete sync did not see gets [missing] = true and keeps its id if it comes back.
 */
@Entity(tableName = "remote_track", indices = [Index(value = ["remoteId"], unique = true)])
@TypeConverters(RemoteArtistsConverter::class)
data class RemoteTrackEntity(
    @PrimaryKey val id: Long,
    val remoteId: String,
    val title: String,
    val artist: String?,
    val album: String?,
    val albumId: String?,
    val coverArt: String?,
    val durationMs: Long?,
    val track: Int?,
    val discNumber: Int?,
    val year: Int?,
    val genre: String?,
    val suffix: String?,
    val bitRate: Int?,
    val size: Long?,
    val createdAtEpochSeconds: Long?,
    val artists: List<String>,
    val trackGain: Double?,
    val albumGain: Double?,
    val trackPeak: Double?,
    val albumPeak: Double?,
    val lastSeenAt: Long,
    val missing: Boolean,
)

/** Stores the artist names as a JSON array string (names may contain any character, so no delimiter is safe). */
class RemoteArtistsConverter {
    @TypeConverter
    fun fromList(value: List<String>): String = JSONArray(value).toString()

    @TypeConverter
    fun toList(value: String): List<String> = try {
        val array = JSONArray(value)
        List(array.length()) { array.getString(it) }
    } catch (_: org.json.JSONException) {
        emptyList()
    }
}
