package com.fadhli.sonata.data.backup

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Writes and reads the backup file with Android's built-in `org.json` (no dependency). The reader ignores
 * unknown fields at every level, reads every version up to [BACKUP_VERSION], and checks the version before
 * the contents so a newer file of another shape still reports "newer". The committed `backup-v1.json` test
 * fixture must keep parsing: never change the reader in a way that breaks it.
 */
object BackupJson {

    fun write(data: BackupData): ByteArray {
        val root = JSONObject()
            .put("format", BACKUP_FORMAT)
            .put("version", BACKUP_VERSION)
            .put("createdAt", data.createdAt)
            .put("appVersionCode", data.appVersionCode)
            .put("tracks", array(data.tracks) {
                JSONObject().put("ref", it.ref).put("mediaStoreId", it.mediaStoreId).put("title", it.title)
                    .put("artist", it.artist).put("fileName", it.fileName).put("durationMs", it.durationMs)
            })
            .put("favorites", array(data.favorites) { JSONObject().put("ref", it.ref).put("addedAt", it.addedAt) })
            .put("playlists", array(data.playlists) {
                JSONObject().put("name", it.name).put("createdAt", it.createdAt)
                    .put("pinnedAt", it.pinnedAt ?: JSONObject.NULL)
                    .put("tracks", array(it.tracks) { ref -> ref })
            })
            .put("ratings", array(data.ratings) {
                JSONObject().put("ref", it.ref).put("rating", it.rating).put("updatedAt", it.updatedAt)
            })
            .put("playCounts", array(data.playCounts) {
                JSONObject().put("ref", it.ref).put("count", it.count).put("lastTappedAt", it.lastTappedAt)
            })
            .put("listens", array(data.listens) {
                JSONObject().put("ref", it.ref).put("startedAt", it.startedAt).put("listenedMs", it.listenedMs)
                    .put("durationMs", it.durationMs ?: JSONObject.NULL).put("source", it.source)
            })
            .put("settings", data.settings.toJson())
            .put("removedOnlineCovers", array(data.removedOnlineCovers) { it })
        return root.toString().toByteArray(Charsets.UTF_8)
    }

    fun read(bytes: ByteArray): BackupReadResult {
        val root = try {
            JSONObject(String(bytes, Charsets.UTF_8).removePrefix("\uFEFF"))
        } catch (e: JSONException) {
            return malformed()
        }
        if (root.optString("format", "") != BACKUP_FORMAT) {
            return BackupReadResult.Failure(BackupReadError.NOT_A_BACKUP, "This is not a Sonata backup file.")
        }
        val version = root.optInt("version", 0)
        if (version > BACKUP_VERSION) {
            return BackupReadResult.Failure(
                BackupReadError.NEWER_VERSION,
                "This file was made by a newer version of Sonata. Update the app to restore it.",
            )
        }
        if (version < 1) return malformed()
        return try {
            BackupReadResult.Success(parse(root))
        } catch (e: JSONException) {
            malformed()
        }
    }

    private fun malformed() = BackupReadResult.Failure(
        BackupReadError.MALFORMED,
        "The backup file is damaged or incomplete and can't be read.",
    )

    private fun parse(root: JSONObject): BackupData = BackupData(
        createdAt = root.optLong("createdAt", 0L),
        appVersionCode = root.optInt("appVersionCode", 0),
        tracks = root.objects("tracks") {
            BackupTrackRef(
                ref = it.getString("ref"),
                mediaStoreId = it.getLong("mediaStoreId"),
                title = it.optString("title", ""),
                artist = it.optString("artist", ""),
                fileName = it.optString("fileName", ""),
                durationMs = it.optLong("durationMs", 0L),
            )
        },
        favorites = root.objects("favorites") { BackupFavorite(it.getString("ref"), it.getLong("addedAt")) },
        playlists = root.objects("playlists") {
            BackupPlaylist(
                name = it.getString("name"),
                createdAt = it.getLong("createdAt"),
                pinnedAt = it.longOrNull("pinnedAt"),
                tracks = it.strings("tracks"),
            )
        },
        ratings = root.objects("ratings") {
            BackupRating(it.getString("ref"), it.getInt("rating"), it.getLong("updatedAt"))
        },
        playCounts = root.objects("playCounts") {
            BackupPlayCount(it.getString("ref"), it.getInt("count"), it.getLong("lastTappedAt"))
        },
        listens = root.objects("listens") {
            BackupListen(
                ref = it.getString("ref"),
                startedAt = it.getLong("startedAt"),
                listenedMs = it.getLong("listenedMs"),
                durationMs = it.longOrNull("durationMs"),
                source = it.optString("source", ""),
            )
        },
        settings = root.optJSONObject("settings")?.toSettings() ?: EMPTY_SETTINGS,
        removedOnlineCovers = root.strings("removedOnlineCovers"),
    )

    private val EMPTY_SETTINGS = BackupSettings(null, null, null, null, null, null, null, null, emptyList())

    private fun BackupSettings.toJson(): JSONObject = JSONObject()
        .put("sortOrder", sortOrder ?: JSONObject.NULL)
        .put("sortDirection", sortDirection ?: JSONObject.NULL)
        .put("replayGainMode", replayGainMode ?: JSONObject.NULL)
        .put("smartShuffleSimilarity", smartShuffleSimilarity ?: JSONObject.NULL)
        .put("autoPlayOnHeadset", autoPlayOnHeadset ?: JSONObject.NULL)
        .put("favoritesOnly", favoritesOnly ?: JSONObject.NULL)
        .put("minRating", minRating ?: JSONObject.NULL)
        .put("minDurationSeconds", minDurationSeconds ?: JSONObject.NULL)
        .put("excludedFolders", array(excludedFolders) { it })
        .put("themeMode", themeMode ?: JSONObject.NULL)

    private fun JSONObject.toSettings() = BackupSettings(
        sortOrder = stringOrNull("sortOrder"),
        sortDirection = stringOrNull("sortDirection"),
        replayGainMode = stringOrNull("replayGainMode"),
        smartShuffleSimilarity = stringOrNull("smartShuffleSimilarity"),
        autoPlayOnHeadset = if (isNull("autoPlayOnHeadset")) null else getBoolean("autoPlayOnHeadset"),
        favoritesOnly = if (isNull("favoritesOnly")) null else getBoolean("favoritesOnly"),
        minRating = if (isNull("minRating")) null else getInt("minRating"),
        minDurationSeconds = if (isNull("minDurationSeconds")) null else getInt("minDurationSeconds"),
        excludedFolders = strings("excludedFolders"),
        // Absent in backups written before i125-b: optString-style null keeps the setting untouched.
        themeMode = if (has("themeMode")) stringOrNull("themeMode") else null,
    )

    private fun JSONObject.stringOrNull(key: String): String? = if (isNull(key)) null else getString(key)

    private fun JSONObject.longOrNull(key: String): Long? = if (isNull(key)) null else getLong(key)

    private fun JSONObject.strings(key: String): List<String> {
        val array = optJSONArray(key) ?: return emptyList()
        return List(array.length()) { array.getString(it) }
    }

    private fun <T> JSONObject.objects(key: String, build: (JSONObject) -> T): List<T> {
        if (isNull(key)) return emptyList()
        val array = getJSONArray(key)
        return List(array.length()) { build(array.getJSONObject(it)) }
    }

    private fun <T> array(items: List<T>, toJson: (T) -> Any): JSONArray {
        val array = JSONArray()
        for (item in items) array.put(toJson(item))
        return array
    }
}
