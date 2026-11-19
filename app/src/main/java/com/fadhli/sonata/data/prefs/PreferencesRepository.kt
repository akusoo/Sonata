package com.fadhli.sonata.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fadhli.sonata.data.backup.BackupPreferences
import com.fadhli.sonata.data.backup.BackupSettings
import com.fadhli.sonata.data.library.DEFAULT_MIN_DURATION_SECONDS
import com.fadhli.sonata.data.library.LibraryFilter
import com.fadhli.sonata.playback.RepeatMode
import com.fadhli.sonata.playback.ReplayGainMode
import com.fadhli.sonata.playback.SmartShuffleSimilarity
import com.fadhli.sonata.ui.library.SortDirection
import com.fadhli.sonata.ui.library.SortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Persists user preferences — library sort/filter choices and the last-played
 * playback state for cold-start restore — via Jetpack Preferences DataStore.
 *
 * Manual constructor injection, no DI framework — matches
 * `docs/CONVENTIONS.md`. This class has no interface; it's the only
 * implementation and is exercised directly in tests (see
 * `PreferencesRepositoryTest`, which drives a real temp-file-backed
 * `DataStore<Preferences>` rather than a mock).
 */
class PreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : BackupPreferences {

    constructor(context: Context) : this(context.sonataDataStore)

    /** Library sort order, defaulting to [SortOrder.TITLE] until the user changes it. */
    val sortOrder: Flow<SortOrder> = dataStore.data.map { preferences ->
        preferences[KEY_SORT_ORDER]
            ?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() }
            ?: SortOrder.TITLE
    }

    suspend fun setSortOrder(sortOrder: SortOrder) {
        dataStore.edit { preferences -> preferences[KEY_SORT_ORDER] = sortOrder.name }
    }

    /** Sort direction (DEFAULT or REVERSED), defaulting to DEFAULT until the user changes it. */
    val sortDirection: Flow<SortDirection> = dataStore.data.map { preferences ->
        preferences[KEY_SORT_DIRECTION]
            ?.let { runCatching { SortDirection.valueOf(it) }.getOrNull() }
            ?: SortDirection.DEFAULT
    }

    suspend fun setSortDirection(direction: SortDirection) {
        dataStore.edit { preferences -> preferences[KEY_SORT_DIRECTION] = direction.name }
    }

    /**
     * Writes sort order, direction, the favorites filter and the minimum-rating filter in ONE [DataStore.edit],
     * so the library sees them change together (one re-sort, never a new field with the old direction).
     */
    suspend fun setSortAndFilter(sortOrder: SortOrder, direction: SortDirection, favoritesOnly: Boolean, minRating: Int?) {
        dataStore.edit { preferences ->
            preferences[KEY_SORT_ORDER] = sortOrder.name
            preferences[KEY_SORT_DIRECTION] = direction.name
            preferences[KEY_FAVORITES_ONLY] = favoritesOnly
            if (minRating != null) preferences[KEY_MIN_RATING] = minRating else preferences.remove(KEY_MIN_RATING)
        }
    }

    /**
     * The minimum-rating filter (i66-b): null when off (the default), otherwise 1 to 5 stars.
     * A stored value outside 1..5 reads as null (off).
     */
    val minRating: Flow<Int?> = dataStore.data.map { preferences ->
        preferences[KEY_MIN_RATING]?.takeIf { it in 1..5 }
    }.distinctUntilChanged()

    /** Minimum track length in seconds below which a track is hidden; [DEFAULT_MIN_DURATION_SECONDS] until changed, 0 = off. */
    val minDurationSeconds: Flow<Int> = dataStore.data.map { preferences ->
        preferences[KEY_MIN_DURATION_SECONDS] ?: DEFAULT_MIN_DURATION_SECONDS
    }.distinctUntilChanged()

    suspend fun setMinDurationSeconds(seconds: Int) {
        dataStore.edit { preferences -> preferences[KEY_MIN_DURATION_SECONDS] = seconds.coerceAtLeast(0) }
    }

    /** Folder keys (e.g. "Music/Rec/") whose tracks are hidden, including their subfolders; empty until set. */
    val excludedFolders: Flow<Set<String>> = dataStore.data.map { preferences ->
        preferences[KEY_EXCLUDED_FOLDERS] ?: emptySet()
    }.distinctUntilChanged()

    suspend fun addExcludedFolder(folder: String) {
        dataStore.edit { preferences ->
            preferences[KEY_EXCLUDED_FOLDERS] = (preferences[KEY_EXCLUDED_FOLDERS] ?: emptySet()) + folder
        }
    }

    suspend fun removeExcludedFolder(folder: String) {
        dataStore.edit { preferences ->
            preferences[KEY_EXCLUDED_FOLDERS] = (preferences[KEY_EXCLUDED_FOLDERS] ?: emptySet()) - folder
        }
    }

    /** Both filter settings as one value (one DataStore read) for [com.fadhli.sonata.data.library.MediaLibraryRepository]. */
    val libraryFilter: Flow<LibraryFilter> = dataStore.data.map { preferences ->
        LibraryFilter(
            minDurationSeconds = preferences[KEY_MIN_DURATION_SECONDS] ?: DEFAULT_MIN_DURATION_SECONDS,
            excludedFolders = preferences[KEY_EXCLUDED_FOLDERS] ?: emptySet(),
        )
    }.distinctUntilChanged()

    /** Whether the library is currently filtered to favorites only, defaulting to false. */
    val favoritesOnly: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[KEY_FAVORITES_ONLY] ?: false
    }

    suspend fun setFavoritesOnly(favoritesOnly: Boolean) {
        dataStore.edit { preferences -> preferences[KEY_FAVORITES_ONLY] = favoritesOnly }
    }

    /** ReplayGain mode; [ReplayGainMode.TRACK] until changed, and for any unknown stored value. */
    val replayGainMode: Flow<ReplayGainMode> = dataStore.data.map { preferences ->
        preferences[KEY_REPLAY_GAIN_MODE]
            ?.let { runCatching { ReplayGainMode.valueOf(it) }.getOrNull() }
            ?: ReplayGainMode.TRACK
    }.distinctUntilChanged()

    suspend fun setReplayGainMode(mode: ReplayGainMode) {
        dataStore.edit { preferences -> preferences[KEY_REPLAY_GAIN_MODE] = mode.name }
    }

    /** Smart shuffle's "how similar" level (i67-b); [SmartShuffleSimilarity.BALANCED] until changed, and for any unknown stored value. */
    val smartShuffleSimilarity: Flow<SmartShuffleSimilarity> = dataStore.data.map { preferences ->
        preferences[KEY_SMART_SHUFFLE_SIMILARITY]
            ?.let { runCatching { SmartShuffleSimilarity.valueOf(it) }.getOrNull() }
            ?: SmartShuffleSimilarity.BALANCED
    }.distinctUntilChanged()

    suspend fun setSmartShuffleSimilarity(level: SmartShuffleSimilarity) {
        dataStore.edit { preferences -> preferences[KEY_SMART_SHUFFLE_SIMILARITY] = level.name }
    }

    /** Whether a headset (wired, USB or Bluetooth) connecting resumes the queue (i51-a), false until set. */
    val autoPlayOnHeadset: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[KEY_AUTO_PLAY_ON_HEADSET] ?: false
    }.distinctUntilChanged()

    suspend fun setAutoPlayOnHeadset(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[KEY_AUTO_PLAY_ON_HEADSET] = enabled }
    }

    /** Online sources (i116-a): the master switch, OFF until the user turns it on. */
    val onlineSourcesEnabled: Flow<Boolean> = dataStore.data.map { it[KEY_ONLINE_SOURCES_ENABLED] ?: false }

    suspend fun setOnlineSourcesEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_ONLINE_SOURCES_ENABLED] = enabled }
    }

    /** Online requests only on an unmetered network, ON by default. */
    val onlineWifiOnly: Flow<Boolean> = dataStore.data.map { it[KEY_ONLINE_WIFI_ONLY] ?: true }

    suspend fun setOnlineWifiOnly(enabled: Boolean) {
        dataStore.edit { it[KEY_ONLINE_WIFI_ONLY] = enabled }
    }

    /** Whether the one-time explainer for Online sources was shown (used by the Settings UI, i116-b). */
    val onlineExplainerShown: Flow<Boolean> = dataStore.data.map { it[KEY_ONLINE_EXPLAINER_SHOWN] ?: false }

    suspend fun setOnlineExplainerShown(shown: Boolean) {
        dataStore.edit { it[KEY_ONLINE_EXPLAINER_SHOWN] = shown }
    }

    /** The Theme choice (i125-b); [ThemeMode.LIGHT] until changed, and for any unknown stored value. */
    val themeMode: Flow<ThemeMode> = dataStore.data.map { preferences ->
        preferences[KEY_THEME_MODE]
            ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.LIGHT
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    /** The user-chosen settings a backup carries (i99); queue and last position are deliberately not included. */
    override suspend fun snapshot(): BackupSettings {
        val preferences = dataStore.data.first()
        return BackupSettings(
            sortOrder = sortOrder.first().name,
            sortDirection = sortDirection.first().name,
            replayGainMode = replayGainMode.first().name,
            smartShuffleSimilarity = smartShuffleSimilarity.first().name,
            autoPlayOnHeadset = preferences[KEY_AUTO_PLAY_ON_HEADSET] ?: false,
            favoritesOnly = preferences[KEY_FAVORITES_ONLY] ?: false,
            minRating = preferences[KEY_MIN_RATING]?.takeIf { it in 1..5 },
            minDurationSeconds = preferences[KEY_MIN_DURATION_SECONDS] ?: DEFAULT_MIN_DURATION_SECONDS,
            excludedFolders = (preferences[KEY_EXCLUDED_FOLDERS] ?: emptySet()).sorted(),
            themeMode = themeMode.first().name,
        )
    }

    /**
     * Applies [settings] in ONE [DataStore.edit]. A null field, an unknown enum name, or a non-null but
     * out-of-range value (a rating outside 1..5, a negative minimum length) leaves that setting as it is; an
     * empty block (a file with no settings) changes nothing. The exception is [BackupSettings.minRating]: in a
     * block that has settings, a null rating turns the minimum-rating filter off, because that is what a
     * snapshot with the filter off holds. [BackupSettings.excludedFolders] is always replaced, an empty list
     * clearing it.
     */
    override suspend fun restore(settings: BackupSettings) {
        if (settings.isEmpty()) return
        dataStore.edit { preferences ->
            settings.sortOrder?.let { name -> runCatching { SortOrder.valueOf(name) }.getOrNull() }
                ?.let { preferences[KEY_SORT_ORDER] = it.name }
            settings.sortDirection?.let { name -> runCatching { SortDirection.valueOf(name) }.getOrNull() }
                ?.let { preferences[KEY_SORT_DIRECTION] = it.name }
            settings.replayGainMode?.let { name -> runCatching { ReplayGainMode.valueOf(name) }.getOrNull() }
                ?.let { preferences[KEY_REPLAY_GAIN_MODE] = it.name }
            settings.smartShuffleSimilarity?.let { name -> runCatching { SmartShuffleSimilarity.valueOf(name) }.getOrNull() }
                ?.let { preferences[KEY_SMART_SHUFFLE_SIMILARITY] = it.name }
            settings.autoPlayOnHeadset?.let { preferences[KEY_AUTO_PLAY_ON_HEADSET] = it }
            settings.favoritesOnly?.let { preferences[KEY_FAVORITES_ONLY] = it }
            // A null rating means the filter is off in the snapshot; an out-of-range one is left alone.
            when (val minRating = settings.minRating) {
                null -> preferences.remove(KEY_MIN_RATING)
                in 1..5 -> preferences[KEY_MIN_RATING] = minRating
            }
            settings.minDurationSeconds?.takeIf { it >= 0 }?.let { preferences[KEY_MIN_DURATION_SECONDS] = it }
            settings.themeMode?.let { name -> runCatching { ThemeMode.valueOf(name) }.getOrNull() }
                ?.let { preferences[KEY_THEME_MODE] = it.name }
            preferences[KEY_EXCLUDED_FOLDERS] = settings.excludedFolders.toSet()
        }
    }

    /**
     * Persists the full playback state needed to restore the queue on cold
     * start, as one atomic [DataStore.edit] touching every field together.
     * Splitting this across five independent keys would let a crash/process
     * kill mid-write land the store with (for example) a new `currentIndex`
     * read back against the *previous* `queueTrackIds` list — an index that
     * no longer points at the track it did when it was saved. Bundling the
     * write in a single `edit {}` transaction means readers only ever see
     * either the old state or the new one, never a mix of the two.
     */
    suspend fun saveLastPlayedState(state: LastPlayedState) {
        dataStore.edit { preferences ->
            preferences[KEY_QUEUE_TRACK_IDS] = encodeTrackIds(state.queueTrackIds)
            preferences[KEY_CURRENT_INDEX] = state.currentIndex.toLong()
            preferences[KEY_POSITION_MS] = state.positionMs
            preferences[KEY_SHUFFLE_ENABLED] = state.shuffleEnabled
            preferences[KEY_REPEAT_MODE] = state.repeatMode.name
            preferences[KEY_SMART_SHUFFLE_ENABLED] = state.smartShuffleEnabled
        }
    }

    /**
     * One-shot snapshot read of the last-played state for cold-start restore
     * — not a live collector, since nothing needs to keep observing this
     * after the app has decided whether/what to restore.
     *
     * Returns null both when nothing has ever been saved *and* when the
     * saved queue is empty: an empty queue has nothing to resume playing, so
     * it's treated the same as "never saved" rather than restoring into a
     * player with no tracks.
     */
    suspend fun readLastPlayedState(): LastPlayedState? {
        val preferences = dataStore.data.first()
        val queueTrackIds = preferences[KEY_QUEUE_TRACK_IDS]?.let(::decodeTrackIds) ?: emptyList()
        if (queueTrackIds.isEmpty()) return null

        val repeatMode = preferences[KEY_REPEAT_MODE]
            ?.let { runCatching { RepeatMode.valueOf(it) }.getOrNull() }
            ?: RepeatMode.OFF

        return LastPlayedState(
            queueTrackIds = queueTrackIds,
            currentIndex = preferences[KEY_CURRENT_INDEX]?.toInt() ?: 0,
            positionMs = preferences[KEY_POSITION_MS] ?: 0L,
            shuffleEnabled = preferences[KEY_SHUFFLE_ENABLED] ?: false,
            repeatMode = repeatMode,
            smartShuffleEnabled = preferences[KEY_SMART_SHUFFLE_ENABLED] ?: false,
        )
    }
}

/**
 * The playback state needed to restore the queue and transport position on
 * cold start.
 */
data class LastPlayedState(
    val queueTrackIds: List<Long>,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffleEnabled: Boolean,
    val repeatMode: RepeatMode,
    val smartShuffleEnabled: Boolean = false,
)

private val KEY_SORT_ORDER = stringPreferencesKey("sort_order")
// internal (not private) so PreferencesRepositoryTest can write an unknown raw value under it.
internal val KEY_SORT_DIRECTION = stringPreferencesKey("sort_direction")
private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
private val KEY_REPLAY_GAIN_MODE = stringPreferencesKey("replay_gain_mode")
// i67-b: smart shuffle "how similar", stored as the enum name, absent means BALANCED.
private val KEY_SMART_SHUFFLE_SIMILARITY = stringPreferencesKey("smart_shuffle_similarity")
// i51-a: resume the queue when a headset connects, absent means off.
private val KEY_AUTO_PLAY_ON_HEADSET = booleanPreferencesKey("auto_play_on_headset")
private val KEY_ONLINE_SOURCES_ENABLED = booleanPreferencesKey("online_sources_enabled")
private val KEY_ONLINE_WIFI_ONLY = booleanPreferencesKey("online_wifi_only")
private val KEY_ONLINE_EXPLAINER_SHOWN = booleanPreferencesKey("online_explainer_shown")
private val KEY_FAVORITES_ONLY = booleanPreferencesKey("favorites_only")
// i66-b: minimum-rating filter, absent means off. Values outside 1..5 read as off.
private val KEY_MIN_RATING = intPreferencesKey("min_rating")
private val KEY_MIN_DURATION_SECONDS = intPreferencesKey("library_min_duration_seconds")
private val KEY_EXCLUDED_FOLDERS = stringSetPreferencesKey("library_excluded_folders")
private val KEY_QUEUE_TRACK_IDS = stringPreferencesKey("last_played_queue_track_ids")
private val KEY_CURRENT_INDEX = longPreferencesKey("last_played_current_index")
private val KEY_POSITION_MS = longPreferencesKey("last_played_position_ms")
private val KEY_SHUFFLE_ENABLED = booleanPreferencesKey("last_played_shuffle_enabled")
private val KEY_REPEAT_MODE = stringPreferencesKey("last_played_repeat_mode")
private val KEY_SMART_SHUFFLE_ENABLED = booleanPreferencesKey("last_played_smart_shuffle_enabled")

// Jetpack Preferences DataStore has no native List<Long> preference type --
// encode as a delimited string in a stringPreferencesKey and decode back.
private const val TRACK_ID_DELIMITER = ","

internal fun encodeTrackIds(trackIds: List<Long>): String = trackIds.joinToString(TRACK_ID_DELIMITER)

internal fun decodeTrackIds(encoded: String): List<Long> =
    if (encoded.isEmpty()) {
        emptyList()
    } else {
        encoded.split(TRACK_ID_DELIMITER).map { it.toLong() }
    }

/** Production `DataStore<Preferences>`, one instance per process via the property delegate. */
private val Context.sonataDataStore by preferencesDataStore(name = "sonata_prefs")
