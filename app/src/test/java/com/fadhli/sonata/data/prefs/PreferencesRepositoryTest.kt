package com.fadhli.sonata.data.prefs

import android.util.Log
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import app.cash.turbine.test
import com.fadhli.sonata.data.backup.BackupSettings
import com.fadhli.sonata.data.backup.fullSettings
import com.fadhli.sonata.data.backup.noSettings
import com.fadhli.sonata.data.library.DEFAULT_MIN_DURATION_SECONDS
import com.fadhli.sonata.data.library.LibraryFilter
import com.fadhli.sonata.playback.RepeatMode
import com.fadhli.sonata.playback.ReplayGainMode
import com.fadhli.sonata.playback.SmartShuffleSimilarity
import com.fadhli.sonata.ui.library.SortDirection
import com.fadhli.sonata.ui.library.SortOrder
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Tests [PreferencesRepository]'s persistence of user preferences via Jetpack
 * Preferences DataStore. Uses a real DataStore backed by a temporary file
 * (no mocks, round-tripping through the actual implementation) to verify
 * correctness of serialization/deserialization logic.
 *
 * DataStore is constructed in each test via [PreferenceDataStoreFactory.create]
 * with a [TemporaryFolder] backing the file system and [UnconfinedTestDispatcher]
 * driving the coroutine scope — this matches the pattern recommended by
 * `androidx.datastore.preferences` documentation for unit testing.
 */
class PreferencesRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    /**
     * sortOrder: defaults to TITLE before anything is saved, emits changes
     * as setSortOrder is called, and handles all SortOrder enum values.
     */

    @Test
    fun `sortOrder emits SortOrder_TITLE before anything is saved`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)

        repository.sortOrder.test {
            val emitted = awaitItem()
            assertThat(emitted).isEqualTo(SortOrder.TITLE)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `sortOrder emits the last setSortOrder call`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)

        repository.sortOrder.test {
            assertThat(awaitItem()).isEqualTo(SortOrder.TITLE)

            repository.setSortOrder(SortOrder.ARTIST)
            assertThat(awaitItem()).isEqualTo(SortOrder.ARTIST)

            repository.setSortOrder(SortOrder.ALBUM)
            assertThat(awaitItem()).isEqualTo(SortOrder.ALBUM)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `sortOrder round-trips SortOrder_ARTIST`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)

        repository.sortOrder.test {
            assertThat(awaitItem()).isEqualTo(SortOrder.TITLE)

            repository.setSortOrder(SortOrder.ARTIST)
            assertThat(awaitItem()).isEqualTo(SortOrder.ARTIST)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `sortOrder round-trips SortOrder_DURATION`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)

        repository.sortOrder.test {
            assertThat(awaitItem()).isEqualTo(SortOrder.TITLE)

            repository.setSortOrder(SortOrder.DURATION)
            assertThat(awaitItem()).isEqualTo(SortOrder.DURATION)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `sortOrder round-trips SortOrder_ALBUM`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)

        repository.sortOrder.test {
            assertThat(awaitItem()).isEqualTo(SortOrder.TITLE)

            repository.setSortOrder(SortOrder.ALBUM)
            assertThat(awaitItem()).isEqualTo(SortOrder.ALBUM)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `sortOrder round-trips SortOrder_DATE_ADDED`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)

        repository.sortOrder.test {
            assertThat(awaitItem()).isEqualTo(SortOrder.TITLE)

            repository.setSortOrder(SortOrder.DATE_ADDED)
            assertThat(awaitItem()).isEqualTo(SortOrder.DATE_ADDED)

            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * favoritesOnly: defaults to false before anything is saved, reflects
     * setFavoritesOnly calls.
     */

    @Test
    fun `setSortAndFilter writes all three values in one edit`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)

        repository.setSortAndFilter(SortOrder.ARTIST, SortDirection.REVERSED, favoritesOnly = true, minRating = null)

        // Read all three from one snapshot: they must already agree.
        val snapshot = dataStore.data.first()
        assertThat(snapshot[stringPreferencesKey("sort_order")]).isEqualTo("ARTIST")
        assertThat(snapshot[KEY_SORT_DIRECTION]).isEqualTo("REVERSED")
        assertThat(snapshot[booleanPreferencesKey("favorites_only")]).isTrue()
        assertThat(repository.sortOrder.first()).isEqualTo(SortOrder.ARTIST)
        assertThat(repository.sortDirection.first()).isEqualTo(SortDirection.REVERSED)
        assertThat(repository.favoritesOnly.first()).isTrue()
    }

    @Test
    fun `setSortAndFilter overwrites earlier choices including back to the defaults`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        repository.setSortAndFilter(SortOrder.DURATION, SortDirection.REVERSED, favoritesOnly = true, minRating = null)

        repository.setSortAndFilter(SortOrder.TITLE, SortDirection.DEFAULT, favoritesOnly = false, minRating = null)

        assertThat(repository.sortOrder.first()).isEqualTo(SortOrder.TITLE)
        assertThat(repository.sortDirection.first()).isEqualTo(SortDirection.DEFAULT)
        assertThat(repository.favoritesOnly.first()).isFalse()
    }

    @Test
    fun `favoritesOnly emits false before anything is saved`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)

        repository.favoritesOnly.test {
            val emitted = awaitItem()
            assertThat(emitted).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `favoritesOnly emits true after setFavoritesOnly(true)`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)

        repository.favoritesOnly.test {
            assertThat(awaitItem()).isFalse()

            repository.setFavoritesOnly(true)
            assertThat(awaitItem()).isTrue()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `favoritesOnly reflects multiple setFavoritesOnly calls`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)

        repository.favoritesOnly.test {
            assertThat(awaitItem()).isFalse()

            repository.setFavoritesOnly(true)
            assertThat(awaitItem()).isTrue()

            repository.setFavoritesOnly(false)
            assertThat(awaitItem()).isFalse()

            repository.setFavoritesOnly(true)
            assertThat(awaitItem()).isTrue()

            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * sortDirection: defaults to DEFAULT before anything is saved, emits changes
     * as setSortDirection is called, tolerates unknown stored values.
     */

    @Test
    fun `sortDirection emits SortDirection_DEFAULT before anything is saved`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)

        repository.sortDirection.test {
            val emitted = awaitItem()
            assertThat(emitted).isEqualTo(SortDirection.DEFAULT)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `sortDirection round-trips SortDirection_DEFAULT`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)

        repository.sortDirection.test {
            assertThat(awaitItem()).isEqualTo(SortDirection.DEFAULT)

            repository.setSortDirection(SortDirection.DEFAULT)
            assertThat(awaitItem()).isEqualTo(SortDirection.DEFAULT)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `sortDirection round-trips SortDirection_REVERSED`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)

        repository.sortDirection.test {
            assertThat(awaitItem()).isEqualTo(SortDirection.DEFAULT)

            repository.setSortDirection(SortDirection.REVERSED)
            assertThat(awaitItem()).isEqualTo(SortDirection.REVERSED)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `sortDirection falls back to DEFAULT for unknown stored value`() = runTest {
        val dataStore = createTestDataStore()
        // Manually write an unknown value to the datastore
        dataStore.edit { preferences ->
            preferences[KEY_SORT_DIRECTION] = "UNKNOWN_VALUE"
        }
        val repository = PreferencesRepository(dataStore)

        repository.sortDirection.test {
            val emitted = awaitItem()
            assertThat(emitted).isEqualTo(SortDirection.DEFAULT)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `setSortDirection does not affect other preferences`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)

        // Other keys first, direction last: a setSortDirection that clobbered them would show.
        repository.setSortOrder(SortOrder.ARTIST)
        repository.setFavoritesOnly(true)
        repository.setSortDirection(SortDirection.REVERSED)

        repository.sortDirection.test {
            assertThat(awaitItem()).isEqualTo(SortDirection.REVERSED)
            cancelAndIgnoreRemainingEvents()
        }

        repository.sortOrder.test {
            assertThat(awaitItem()).isEqualTo(SortOrder.ARTIST)
            cancelAndIgnoreRemainingEvents()
        }

        repository.favoritesOnly.test {
            assertThat(awaitItem()).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * LastPlayedState: read/save round-trip, null when never saved,
     * null when saved with empty queue, overwrites on subsequent saves,
     * handles all RepeatMode values.
     */

    @Test
    fun `readLastPlayedState returns null when nothing has ever been saved`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)

        val result = repository.readLastPlayedState()

        assertThat(result).isNull()
    }

    @Test
    fun `saveLastPlayedState then readLastPlayedState round-trips all fields with single track`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)
        val saved = LastPlayedState(
            queueTrackIds = listOf(42L),
            currentIndex = 0,
            positionMs = 12345L,
            shuffleEnabled = true,
            repeatMode = RepeatMode.ALL,
        )

        repository.saveLastPlayedState(saved)
        val restored = repository.readLastPlayedState()

        assertThat(restored).isEqualTo(saved)
    }

    @Test
    fun `smartShuffleEnabled round-trips true and false`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        val base = LastPlayedState(
            queueTrackIds = listOf(1L, 2L),
            currentIndex = 0,
            positionMs = 0L,
            shuffleEnabled = false,
            repeatMode = RepeatMode.OFF,
        )

        repository.saveLastPlayedState(base.copy(smartShuffleEnabled = true))
        assertThat(repository.readLastPlayedState()?.smartShuffleEnabled).isTrue()

        repository.saveLastPlayedState(base.copy(smartShuffleEnabled = false))
        assertThat(repository.readLastPlayedState()?.smartShuffleEnabled).isFalse()
    }

    @Test
    fun `state saved by an older version without the smart shuffle key reads as false`() = runTest {
        val dataStore = createTestDataStore()
        dataStore.edit { preferences ->
            preferences[stringPreferencesKey("last_played_queue_track_ids")] = "1,2"
        }

        val restored = PreferencesRepository(dataStore).readLastPlayedState()

        assertThat(restored?.smartShuffleEnabled).isFalse()
    }

    @Test
    fun `saveLastPlayedState then readLastPlayedState round-trips with multiple track IDs`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)
        val trackIds = listOf(1L, 2L, 3L, 4L, 5L)
        val saved = LastPlayedState(
            queueTrackIds = trackIds,
            currentIndex = 2,
            positionMs = 54321L,
            shuffleEnabled = false,
            repeatMode = RepeatMode.OFF,
        )

        repository.saveLastPlayedState(saved)
        val restored = repository.readLastPlayedState()

        assertThat(restored).isEqualTo(saved)
        assertThat(restored?.queueTrackIds).containsExactlyElementsIn(trackIds).inOrder()
    }

    @Test
    fun `saveLastPlayedState with empty queueTrackIds then readLastPlayedState returns null`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)
        val saved = LastPlayedState(
            queueTrackIds = emptyList(),
            currentIndex = 0,
            positionMs = 0L,
            shuffleEnabled = false,
            repeatMode = RepeatMode.OFF,
        )

        repository.saveLastPlayedState(saved)
        val restored = repository.readLastPlayedState()

        assertThat(restored).isNull()
    }

    @Test
    fun `second saveLastPlayedState overwrites the first`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)
        val first = LastPlayedState(
            queueTrackIds = listOf(1L, 2L),
            currentIndex = 0,
            positionMs = 1000L,
            shuffleEnabled = false,
            repeatMode = RepeatMode.OFF,
        )
        val second = LastPlayedState(
            queueTrackIds = listOf(99L, 100L, 101L),
            currentIndex = 1,
            positionMs = 2000L,
            shuffleEnabled = true,
            repeatMode = RepeatMode.ONE,
        )

        repository.saveLastPlayedState(first)
        repository.saveLastPlayedState(second)
        val restored = repository.readLastPlayedState()

        assertThat(restored).isEqualTo(second)
        assertThat(restored?.queueTrackIds).doesNotContain(1L)
        assertThat(restored?.queueTrackIds).doesNotContain(2L)
    }

    @Test
    fun `LastPlayedState round-trips RepeatMode_OFF`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)
        val saved = LastPlayedState(
            queueTrackIds = listOf(1L),
            currentIndex = 0,
            positionMs = 0L,
            shuffleEnabled = false,
            repeatMode = RepeatMode.OFF,
        )

        repository.saveLastPlayedState(saved)
        val restored = repository.readLastPlayedState()

        assertThat(restored?.repeatMode).isEqualTo(RepeatMode.OFF)
    }

    @Test
    fun `LastPlayedState round-trips RepeatMode_ALL`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)
        val saved = LastPlayedState(
            queueTrackIds = listOf(1L),
            currentIndex = 0,
            positionMs = 0L,
            shuffleEnabled = false,
            repeatMode = RepeatMode.ALL,
        )

        repository.saveLastPlayedState(saved)
        val restored = repository.readLastPlayedState()

        assertThat(restored?.repeatMode).isEqualTo(RepeatMode.ALL)
    }

    @Test
    fun `LastPlayedState round-trips RepeatMode_ONE`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)
        val saved = LastPlayedState(
            queueTrackIds = listOf(1L),
            currentIndex = 0,
            positionMs = 0L,
            shuffleEnabled = false,
            repeatMode = RepeatMode.ONE,
        )

        repository.saveLastPlayedState(saved)
        val restored = repository.readLastPlayedState()

        assertThat(restored?.repeatMode).isEqualTo(RepeatMode.ONE)
    }

    @Test
    fun `LastPlayedState round-trips shuffleEnabled true`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)
        val saved = LastPlayedState(
            queueTrackIds = listOf(1L),
            currentIndex = 0,
            positionMs = 0L,
            shuffleEnabled = true,
            repeatMode = RepeatMode.OFF,
        )

        repository.saveLastPlayedState(saved)
        val restored = repository.readLastPlayedState()

        assertThat(restored?.shuffleEnabled).isTrue()
    }

    @Test
    fun `LastPlayedState round-trips shuffleEnabled false`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)
        val saved = LastPlayedState(
            queueTrackIds = listOf(1L),
            currentIndex = 0,
            positionMs = 0L,
            shuffleEnabled = false,
            repeatMode = RepeatMode.OFF,
        )

        repository.saveLastPlayedState(saved)
        val restored = repository.readLastPlayedState()

        assertThat(restored?.shuffleEnabled).isFalse()
    }

    @Test
    fun `LastPlayedState round-trips large position values`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)
        val positionMs = 3_600_000L // 1 hour
        val saved = LastPlayedState(
            queueTrackIds = listOf(1L),
            currentIndex = 0,
            positionMs = positionMs,
            shuffleEnabled = false,
            repeatMode = RepeatMode.OFF,
        )

        repository.saveLastPlayedState(saved)
        val restored = repository.readLastPlayedState()

        assertThat(restored?.positionMs).isEqualTo(positionMs)
    }

    @Test
    fun `LastPlayedState round-trips currentIndex at queue boundary`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)
        val queueTrackIds = listOf(1L, 2L, 3L, 4L, 5L)
        val saved = LastPlayedState(
            queueTrackIds = queueTrackIds,
            currentIndex = 4, // last index
            positionMs = 0L,
            shuffleEnabled = false,
            repeatMode = RepeatMode.OFF,
        )

        repository.saveLastPlayedState(saved)
        val restored = repository.readLastPlayedState()

        assertThat(restored?.currentIndex).isEqualTo(4)
    }

    /**
     * Library filter (i50-a): the minimum track length and the excluded folders, both stored in
     * DataStore and combined into one [LibraryFilter] for the repository to subscribe to.
     */

    @Test
    fun `DEFAULT_MIN_DURATION_SECONDS is 30`() {
        assertThat(DEFAULT_MIN_DURATION_SECONDS).isEqualTo(30)
    }

    @Test
    fun `minDurationSeconds emits 30 before anything is saved`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.minDurationSeconds.test {
            assertThat(awaitItem()).isEqualTo(30)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `minDurationSeconds emits each value set, including 0 for off`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.minDurationSeconds.test {
            assertThat(awaitItem()).isEqualTo(30)

            repository.setMinDurationSeconds(45)
            assertThat(awaitItem()).isEqualTo(45)

            // 0 means "off": it must be stored and read back as 0, not swapped for the default 30.
            repository.setMinDurationSeconds(0)
            assertThat(awaitItem()).isEqualTo(0)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `setMinDurationSeconds 0 is stored as 0 and not replaced by the default`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.setMinDurationSeconds(0)

        assertThat(repository.minDurationSeconds.first()).isEqualTo(0)
    }

    @Test
    fun `setMinDurationSeconds clamps a negative value to 0`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.setMinDurationSeconds(-5)

        assertThat(repository.minDurationSeconds.first()).isEqualTo(0)
    }

    @Test
    fun `excludedFolders is empty before anything is saved`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        assertThat(repository.excludedFolders.first()).isEmpty()
    }

    @Test
    fun `addExcludedFolder adds the folder`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.addExcludedFolder("Music/Rec/")

        assertThat(repository.excludedFolders.first()).containsExactly("Music/Rec/")
    }

    @Test
    fun `adding the same folder twice keeps one entry`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.addExcludedFolder("Music/Rec/")
        repository.addExcludedFolder("Music/Rec/")

        assertThat(repository.excludedFolders.first()).containsExactly("Music/Rec/")
    }

    @Test
    fun `addExcludedFolder keeps the folders already excluded`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.addExcludedFolder("Music/Rec/")
        repository.addExcludedFolder("Podcasts/")

        assertThat(repository.excludedFolders.first()).containsExactly("Music/Rec/", "Podcasts/")
    }

    @Test
    fun `removeExcludedFolder removes only that folder`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        repository.addExcludedFolder("Music/Rec/")
        repository.addExcludedFolder("Podcasts/")

        repository.removeExcludedFolder("Music/Rec/")

        assertThat(repository.excludedFolders.first()).containsExactly("Podcasts/")
    }

    @Test
    fun `removeExcludedFolder for a folder that is not excluded is a no-op`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        // Removing from an empty set must not throw and must leave it empty.
        repository.removeExcludedFolder("Music/Rec/")
        assertThat(repository.excludedFolders.first()).isEmpty()

        repository.addExcludedFolder("Music/Rec/")
        repository.removeExcludedFolder("Nope/")
        assertThat(repository.excludedFolders.first()).containsExactly("Music/Rec/")
    }

    @Test
    fun `excludedFolders emits each add and remove`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.excludedFolders.test {
            assertThat(awaitItem()).isEmpty()

            repository.addExcludedFolder("Music/Rec/")
            assertThat(awaitItem()).containsExactly("Music/Rec/")

            repository.addExcludedFolder("Podcasts/")
            assertThat(awaitItem()).containsExactly("Music/Rec/", "Podcasts/")

            repository.removeExcludedFolder("Music/Rec/")
            assertThat(awaitItem()).containsExactly("Podcasts/")

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `changing the minimum length leaves the excluded folders alone and the other way round`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        repository.addExcludedFolder("Music/Rec/")

        repository.setMinDurationSeconds(60)

        assertThat(repository.excludedFolders.first()).containsExactly("Music/Rec/")
        assertThat(repository.minDurationSeconds.first()).isEqualTo(60)

        repository.removeExcludedFolder("Music/Rec/")

        assertThat(repository.minDurationSeconds.first()).isEqualTo(60)
    }

    @Test
    fun `libraryFilter defaults to 30 seconds and no excluded folders`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        assertThat(repository.libraryFilter.first()).isEqualTo(LibraryFilter(30, emptySet()))
    }

    @Test
    fun `libraryFilter re-emits when the minimum length changes`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.libraryFilter.test {
            assertThat(awaitItem()).isEqualTo(LibraryFilter(minDurationSeconds = 30, excludedFolders = emptySet()))

            repository.setMinDurationSeconds(0)
            assertThat(awaitItem()).isEqualTo(LibraryFilter(minDurationSeconds = 0, excludedFolders = emptySet()))

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `libraryFilter re-emits when an excluded folder is added or removed`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.libraryFilter.test {
            assertThat(awaitItem()).isEqualTo(LibraryFilter(minDurationSeconds = 30, excludedFolders = emptySet()))

            repository.addExcludedFolder("Music/Rec/")
            assertThat(awaitItem()).isEqualTo(LibraryFilter(minDurationSeconds = 30, excludedFolders = setOf("Music/Rec/")))

            repository.removeExcludedFolder("Music/Rec/")
            assertThat(awaitItem()).isEqualTo(LibraryFilter(minDurationSeconds = 30, excludedFolders = emptySet()))

            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- replayGainMode (i49-a) ---

    @Test
    fun `replayGainMode emits TRACK before anything is saved`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.replayGainMode.test {
            assertThat(awaitItem()).isEqualTo(ReplayGainMode.TRACK)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `replayGainMode round-trips OFF`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.replayGainMode.test {
            assertThat(awaitItem()).isEqualTo(ReplayGainMode.TRACK)

            repository.setReplayGainMode(ReplayGainMode.OFF)
            assertThat(awaitItem()).isEqualTo(ReplayGainMode.OFF)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `replayGainMode round-trips ALBUM and then back to TRACK`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.replayGainMode.test {
            assertThat(awaitItem()).isEqualTo(ReplayGainMode.TRACK)

            repository.setReplayGainMode(ReplayGainMode.ALBUM)
            assertThat(awaitItem()).isEqualTo(ReplayGainMode.ALBUM)

            repository.setReplayGainMode(ReplayGainMode.TRACK)
            assertThat(awaitItem()).isEqualTo(ReplayGainMode.TRACK)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `replayGainMode reads a value stored under the replay_gain_mode key as its enum name`() = runTest {
        val dataStore = createTestDataStore()
        dataStore.edit { preferences ->
            preferences[stringPreferencesKey("replay_gain_mode")] = "ALBUM"
        }

        PreferencesRepository(dataStore).replayGainMode.test {
            assertThat(awaitItem()).isEqualTo(ReplayGainMode.ALBUM)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `replayGainMode falls back to TRACK for unknown stored value`() = runTest {
        val dataStore = createTestDataStore()
        dataStore.edit { preferences ->
            preferences[stringPreferencesKey("replay_gain_mode")] = "LOUDNESS_UNKNOWN"
        }

        PreferencesRepository(dataStore).replayGainMode.test {
            assertThat(awaitItem()).isEqualTo(ReplayGainMode.TRACK)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- smartShuffleSimilarity (i67-b): strict, balanced (default) or free ---

    @Test
    fun `smartShuffleSimilarity emits BALANCED before anything is saved`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.smartShuffleSimilarity.test {
            assertThat(awaitItem()).isEqualTo(SmartShuffleSimilarity.BALANCED)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `smartShuffleSimilarity round-trips STRICT and FREE and back to BALANCED`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.smartShuffleSimilarity.test {
            assertThat(awaitItem()).isEqualTo(SmartShuffleSimilarity.BALANCED)

            repository.setSmartShuffleSimilarity(SmartShuffleSimilarity.STRICT)
            assertThat(awaitItem()).isEqualTo(SmartShuffleSimilarity.STRICT)

            repository.setSmartShuffleSimilarity(SmartShuffleSimilarity.FREE)
            assertThat(awaitItem()).isEqualTo(SmartShuffleSimilarity.FREE)

            repository.setSmartShuffleSimilarity(SmartShuffleSimilarity.BALANCED)
            assertThat(awaitItem()).isEqualTo(SmartShuffleSimilarity.BALANCED)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a chosen smartShuffleSimilarity is still there for a new repository over the same store`() = runTest {
        val dataStore = createTestDataStore()
        PreferencesRepository(dataStore).setSmartShuffleSimilarity(SmartShuffleSimilarity.FREE)

        PreferencesRepository(dataStore).smartShuffleSimilarity.test {
            assertThat(awaitItem()).isEqualTo(SmartShuffleSimilarity.FREE)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `smartShuffleSimilarity reads a value stored under the smart_shuffle_similarity key as its enum name`() = runTest {
        val dataStore = createTestDataStore()
        dataStore.edit { preferences ->
            preferences[stringPreferencesKey("smart_shuffle_similarity")] = "STRICT"
        }

        PreferencesRepository(dataStore).smartShuffleSimilarity.test {
            assertThat(awaitItem()).isEqualTo(SmartShuffleSimilarity.STRICT)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `smartShuffleSimilarity falls back to BALANCED for an unknown stored value`() = runTest {
        val dataStore = createTestDataStore()
        dataStore.edit { preferences ->
            preferences[stringPreferencesKey("smart_shuffle_similarity")] = "SOMEWHAT_UNKNOWN"
        }

        PreferencesRepository(dataStore).smartShuffleSimilarity.test {
            assertThat(awaitItem()).isEqualTo(SmartShuffleSimilarity.BALANCED)
            cancelAndIgnoreRemainingEvents()
        }
    }

    // --- minRating (i66-b): the minimum-rating filter, off (null) until set ---

    @Test
    fun `minRating emits null, which is off, before anything is saved`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.minRating.test {
            assertThat(awaitItem()).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `setSortAndFilter round-trips a minimum rating`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.setSortAndFilter(SortOrder.RATING, SortDirection.DEFAULT, favoritesOnly = false, minRating = 3)

        assertThat(repository.minRating.first()).isEqualTo(3)
    }

    @Test
    fun `setSortAndFilter with a null minRating turns the filter back off`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        repository.setSortAndFilter(SortOrder.TITLE, SortDirection.DEFAULT, favoritesOnly = false, minRating = 4)
        assertThat(repository.minRating.first()).isEqualTo(4)

        repository.setSortAndFilter(SortOrder.TITLE, SortDirection.DEFAULT, favoritesOnly = false, minRating = null)

        assertThat(repository.minRating.first()).isNull()
    }

    @Test
    fun `setSortAndFilter writes the minimum rating in the same edit as sort and filter`() = runTest {
        val dataStore = createTestDataStore()
        val repository = PreferencesRepository(dataStore)

        repository.setSortAndFilter(SortOrder.RATING, SortDirection.REVERSED, favoritesOnly = true, minRating = 5)

        // One snapshot must hold all four choices together.
        val snapshot = dataStore.data.first()
        assertThat(snapshot[stringPreferencesKey("sort_order")]).isEqualTo("RATING")
        assertThat(snapshot[KEY_SORT_DIRECTION]).isEqualTo("REVERSED")
        assertThat(snapshot[booleanPreferencesKey("favorites_only")]).isTrue()
        assertThat(snapshot[intPreferencesKey("min_rating")]).isEqualTo(5)
    }

    @Test
    fun `minRating survives reopening the store from the same file`() = runBlocking {
        // A restart: write through one DataStore, shut it down, then open a fresh one on the same file. Real time
        // on Dispatchers.IO, not runTest: DataStore releases the file only once its scope has really finished.
        withTimeout(TIMEOUT_MS) {
            val file = tempFolder.newFile("reopen_test.preferences_pb")
            val firstJob = SupervisorJob()
            val firstScope = CoroutineScope(firstJob + Dispatchers.IO)
            PreferencesRepository(PreferenceDataStoreFactory.create(scope = firstScope, produceFile = { file }))
                .setSortAndFilter(SortOrder.RATING, SortDirection.DEFAULT, favoritesOnly = false, minRating = 2)
            firstJob.cancelAndJoin()

            val secondJob = SupervisorJob()
            val secondScope = CoroutineScope(secondJob + Dispatchers.IO)
            val reopened = PreferencesRepository(PreferenceDataStoreFactory.create(scope = secondScope, produceFile = { file }))
            try {
                assertThat(reopened.minRating.first()).isEqualTo(2)
                assertThat(reopened.sortOrder.first()).isEqualTo(SortOrder.RATING)
            } finally {
                secondJob.cancelAndJoin()
            }
        }
    }

    @Test
    fun `minRating reads a stored 0 as off`() = runTest {
        val dataStore = createTestDataStore()
        dataStore.edit { preferences -> preferences[intPreferencesKey("min_rating")] = 0 }

        assertThat(PreferencesRepository(dataStore).minRating.first()).isNull()
    }

    @Test
    fun `minRating reads a stored 6 as off`() = runTest {
        val dataStore = createTestDataStore()
        dataStore.edit { preferences -> preferences[intPreferencesKey("min_rating")] = 6 }

        assertThat(PreferencesRepository(dataStore).minRating.first()).isNull()
    }

    // --- autoPlayOnHeadset (i51-a): resume the queue when a headset connects, off until set ---

    @Test
    fun `autoPlayOnHeadset emits false before anything is saved`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.autoPlayOnHeadset.test {
            assertThat(awaitItem()).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `autoPlayOnHeadset emits each setAutoPlayOnHeadset value, true then back to false`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.autoPlayOnHeadset.test {
            assertThat(awaitItem()).isFalse()

            repository.setAutoPlayOnHeadset(true)
            assertThat(awaitItem()).isTrue()

            repository.setAutoPlayOnHeadset(false)
            assertThat(awaitItem()).isFalse()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `autoPlayOnHeadset survives reopening the store from the same file`() = runBlocking {
        // A restart: the setting is written through one DataStore, which is shut down, then read back from a fresh one.
        withTimeout(TIMEOUT_MS) {
            val file = tempFolder.newFile("reopen_autoplay_test.preferences_pb")
            val firstJob = SupervisorJob()
            val firstScope = CoroutineScope(firstJob + Dispatchers.IO)
            PreferencesRepository(PreferenceDataStoreFactory.create(scope = firstScope, produceFile = { file }))
                .setAutoPlayOnHeadset(true)
            firstJob.cancelAndJoin()

            val secondJob = SupervisorJob()
            val secondScope = CoroutineScope(secondJob + Dispatchers.IO)
            val reopened = PreferencesRepository(PreferenceDataStoreFactory.create(scope = secondScope, produceFile = { file }))
            try {
                assertThat(reopened.autoPlayOnHeadset.first()).isTrue()
            } finally {
                secondJob.cancelAndJoin()
            }
        }
    }

    @Test
    fun `setAutoPlayOnHeadset does not affect the sort and filter choices`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        repository.setSortAndFilter(SortOrder.ARTIST, SortDirection.REVERSED, favoritesOnly = true, minRating = 4)

        repository.setAutoPlayOnHeadset(true)

        assertThat(repository.sortOrder.first()).isEqualTo(SortOrder.ARTIST)
        assertThat(repository.sortDirection.first()).isEqualTo(SortDirection.REVERSED)
        assertThat(repository.favoritesOnly.first()).isTrue()
        assertThat(repository.minRating.first()).isEqualTo(4)
    }

    @Test
    fun `setSortAndFilter does not reset autoPlayOnHeadset`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        repository.setAutoPlayOnHeadset(true)

        repository.setSortAndFilter(SortOrder.TITLE, SortDirection.DEFAULT, favoritesOnly = false, minRating = null)

        assertThat(repository.autoPlayOnHeadset.first()).isTrue()
    }

    // --- i99: snapshot() / restore() of the backed-up settings ---

    /** Sets every backed-up setting to a non-default value; the snapshot of this store is [fullSettings]. */
    private suspend fun changeEverything(repository: PreferencesRepository) {
        repository.setSortAndFilter(SortOrder.ARTIST, SortDirection.REVERSED, favoritesOnly = true, minRating = 3)
        repository.setReplayGainMode(ReplayGainMode.ALBUM)
        repository.setSmartShuffleSimilarity(SmartShuffleSimilarity.FREE)
        repository.setAutoPlayOnHeadset(true)
        repository.setThemeMode(ThemeMode.DARK)
        repository.setMinDurationSeconds(45)
        repository.addExcludedFolder("Podcasts/")
        repository.addExcludedFolder("Music/Recordings/")
    }

    @Test
    fun `snapshot holds every backed-up setting of a store with each one changed`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        changeEverything(repository)

        assertThat(repository.snapshot()).isEqualTo(fullSettings())
    }

    @Test
    fun `snapshot of a fresh store holds the defaults, with the rating filter off`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        assertThat(repository.snapshot()).isEqualTo(
            BackupSettings(
                sortOrder = "TITLE",
                sortDirection = "DEFAULT",
                replayGainMode = "TRACK",
                smartShuffleSimilarity = "BALANCED",
                autoPlayOnHeadset = false,
                favoritesOnly = false,
                minRating = null,
                minDurationSeconds = 30,
                excludedFolders = emptyList(),
                themeMode = "LIGHT",
            ),
        )
    }

    @Test
    fun `restoring a snapshot into a fresh store gives back every backed-up setting`() = runTest {
        val source = PreferencesRepository(createTestDataStore())
        changeEverything(source)
        val snapshot = source.snapshot()

        val target = PreferencesRepository(createTestDataStore("restored.preferences_pb"))
        target.restore(snapshot)

        assertThat(target.snapshot()).isEqualTo(snapshot)
        assertThat(target.sortOrder.first()).isEqualTo(SortOrder.ARTIST)
        assertThat(target.sortDirection.first()).isEqualTo(SortDirection.REVERSED)
        assertThat(target.replayGainMode.first()).isEqualTo(ReplayGainMode.ALBUM)
        assertThat(target.smartShuffleSimilarity.first()).isEqualTo(SmartShuffleSimilarity.FREE)
        assertThat(target.autoPlayOnHeadset.first()).isTrue()
        assertThat(target.favoritesOnly.first()).isTrue()
        assertThat(target.minRating.first()).isEqualTo(3)
        assertThat(target.minDurationSeconds.first()).isEqualTo(45)
        assertThat(target.excludedFolders.first()).containsExactly("Music/Recordings/", "Podcasts/")
        assertThat(target.themeMode.first()).isEqualTo(ThemeMode.DARK)
    }

    @Test
    fun `a snapshot of the defaults restored over changed settings brings the defaults back, minimum length 0 included`() = runTest {
        val source = PreferencesRepository(createTestDataStore())
        source.setMinDurationSeconds(0) // "off" is a real value, not the default 30
        val defaults = source.snapshot()

        val target = PreferencesRepository(createTestDataStore("target.preferences_pb"))
        changeEverything(target)
        target.restore(defaults)

        assertThat(target.snapshot()).isEqualTo(defaults)
        assertThat(target.snapshot().minDurationSeconds).isEqualTo(0)
        assertThat(target.snapshot().excludedFolders).isEmpty()
        assertThat(target.minRating.first()).isNull()
    }

    @Test
    fun `an empty BackupSettings changes nothing`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        changeEverything(repository)
        val before = repository.snapshot()

        repository.restore(noSettings())

        assertThat(repository.snapshot()).isEqualTo(before)
    }

    @Test
    fun `null fields in the restored block leave the saved settings alone`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        repository.setSortAndFilter(SortOrder.ARTIST, SortDirection.REVERSED, favoritesOnly = true, minRating = null)
        repository.setReplayGainMode(ReplayGainMode.ALBUM)
        repository.setSmartShuffleSimilarity(SmartShuffleSimilarity.STRICT)
        repository.setAutoPlayOnHeadset(true)
        repository.setMinDurationSeconds(45)
        repository.addExcludedFolder("Podcasts/")

        // Only the sort order is in the block. The folder list is repeated so that this test is about the nulls.
        repository.restore(
            BackupSettings(
                sortOrder = "ALBUM",
                sortDirection = null,
                replayGainMode = null,
                smartShuffleSimilarity = null,
                autoPlayOnHeadset = null,
                favoritesOnly = null,
                minRating = null,
                minDurationSeconds = null,
                excludedFolders = listOf("Podcasts/"),
            ),
        )

        assertThat(repository.sortOrder.first()).isEqualTo(SortOrder.ALBUM)
        assertThat(repository.sortDirection.first()).isEqualTo(SortDirection.REVERSED)
        assertThat(repository.replayGainMode.first()).isEqualTo(ReplayGainMode.ALBUM)
        assertThat(repository.smartShuffleSimilarity.first()).isEqualTo(SmartShuffleSimilarity.STRICT)
        assertThat(repository.autoPlayOnHeadset.first()).isTrue()
        assertThat(repository.favoritesOnly.first()).isTrue()
        assertThat(repository.minDurationSeconds.first()).isEqualTo(45)
        assertThat(repository.excludedFolders.first()).containsExactly("Podcasts/")
    }

    @Test
    fun `unknown enum names in the restored block leave the saved settings alone`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        repository.setSortAndFilter(SortOrder.ARTIST, SortDirection.REVERSED, favoritesOnly = false, minRating = null)
        repository.setReplayGainMode(ReplayGainMode.ALBUM)
        repository.setSmartShuffleSimilarity(SmartShuffleSimilarity.STRICT)

        repository.restore(
            BackupSettings(
                sortOrder = "NOT_A_SORT",
                sortDirection = "SIDEWAYS",
                replayGainMode = "LOUD",
                smartShuffleSimilarity = "MAYBE",
                autoPlayOnHeadset = null,
                favoritesOnly = null,
                minRating = null,
                minDurationSeconds = null,
                excludedFolders = emptyList(),
            ),
        )

        assertThat(repository.sortOrder.first()).isEqualTo(SortOrder.ARTIST)
        assertThat(repository.sortDirection.first()).isEqualTo(SortDirection.REVERSED)
        assertThat(repository.replayGainMode.first()).isEqualTo(ReplayGainMode.ALBUM)
        assertThat(repository.smartShuffleSimilarity.first()).isEqualTo(SmartShuffleSimilarity.STRICT)
    }

    /**
     * Documented exception (see `PreferencesRepository.restore`): in a block that has settings, a null
     * minRating turns the saved rating filter off, so a snapshot taken with the filter off round-trips.
     * This conflicts with the plain "null leaves it alone" rule; see the report.
     */
    @Test
    fun `a snapshot with the rating filter off turns a saved rating filter off`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        repository.setSortAndFilter(SortOrder.TITLE, SortDirection.DEFAULT, favoritesOnly = false, minRating = 4)

        repository.restore(
            BackupSettings(
                sortOrder = "TITLE",
                sortDirection = null,
                replayGainMode = null,
                smartShuffleSimilarity = null,
                autoPlayOnHeadset = null,
                favoritesOnly = null,
                minRating = null,
                minDurationSeconds = null,
                excludedFolders = emptyList(),
            ),
        )

        assertThat(repository.minRating.first()).isNull()
    }

    @Test
    fun `an out-of-range minRating in the restored block leaves the saved rating filter alone`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        repository.setSortAndFilter(SortOrder.TITLE, SortDirection.DEFAULT, favoritesOnly = false, minRating = 4)

        repository.restore(
            BackupSettings(
                sortOrder = "ALBUM",
                sortDirection = null,
                replayGainMode = null,
                smartShuffleSimilarity = null,
                autoPlayOnHeadset = null,
                favoritesOnly = null,
                minRating = 9,
                minDurationSeconds = null,
                excludedFolders = emptyList(),
            ),
        )

        assertThat(repository.minRating.first()).isEqualTo(4)
    }

    @Test
    fun `a negative minimum length in the restored block leaves the saved minimum length alone`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        repository.setMinDurationSeconds(45)

        repository.restore(
            BackupSettings(
                sortOrder = "ALBUM",
                sortDirection = null,
                replayGainMode = null,
                smartShuffleSimilarity = null,
                autoPlayOnHeadset = null,
                favoritesOnly = null,
                minRating = null,
                minDurationSeconds = -5,
                excludedFolders = emptyList(),
            ),
        )

        assertThat(repository.minDurationSeconds.first()).isEqualTo(45)
    }

    @Test
    fun `restoring replaces the excluded folders, and an empty list clears them`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        repository.addExcludedFolder("Podcasts/")

        repository.restore(
            BackupSettings(
                sortOrder = "ALBUM",
                sortDirection = null,
                replayGainMode = null,
                smartShuffleSimilarity = null,
                autoPlayOnHeadset = null,
                favoritesOnly = null,
                minRating = null,
                minDurationSeconds = null,
                excludedFolders = listOf("Music/Recordings/"),
            ),
        )
        assertThat(repository.excludedFolders.first()).containsExactly("Music/Recordings/")

        repository.restore(
            BackupSettings(
                sortOrder = "ALBUM",
                sortDirection = null,
                replayGainMode = null,
                smartShuffleSimilarity = null,
                autoPlayOnHeadset = null,
                favoritesOnly = null,
                minRating = null,
                minDurationSeconds = null,
                excludedFolders = emptyList(),
            ),
        )
        assertThat(repository.excludedFolders.first()).isEmpty()
    }

    // --- themeMode (i125-b): LIGHT (default), DARK or SYSTEM, stored by name ---

    @Test
    fun `themeMode emits LIGHT before anything is saved`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.themeMode.test {
            assertThat(awaitItem()).isEqualTo(ThemeMode.LIGHT)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `themeMode round-trips DARK and SYSTEM and back to LIGHT`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.themeMode.test {
            assertThat(awaitItem()).isEqualTo(ThemeMode.LIGHT)

            repository.setThemeMode(ThemeMode.DARK)
            assertThat(awaitItem()).isEqualTo(ThemeMode.DARK)

            repository.setThemeMode(ThemeMode.SYSTEM)
            assertThat(awaitItem()).isEqualTo(ThemeMode.SYSTEM)

            repository.setThemeMode(ThemeMode.LIGHT)
            assertThat(awaitItem()).isEqualTo(ThemeMode.LIGHT)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a chosen themeMode is still there for a new repository over the same store`() = runTest {
        val dataStore = createTestDataStore()
        PreferencesRepository(dataStore).setThemeMode(ThemeMode.SYSTEM)

        PreferencesRepository(dataStore).themeMode.test {
            assertThat(awaitItem()).isEqualTo(ThemeMode.SYSTEM)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `themeMode reads a value stored under the theme_mode key as its enum name`() = runTest {
        val dataStore = createTestDataStore()
        dataStore.edit { preferences ->
            preferences[stringPreferencesKey("theme_mode")] = "DARK"
        }

        PreferencesRepository(dataStore).themeMode.test {
            assertThat(awaitItem()).isEqualTo(ThemeMode.DARK)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `themeMode falls back to LIGHT for an unknown stored value`() = runTest {
        val dataStore = createTestDataStore()
        dataStore.edit { preferences ->
            preferences[stringPreferencesKey("theme_mode")] = "MIDNIGHT_UNKNOWN"
        }

        PreferencesRepository(dataStore).themeMode.test {
            assertThat(awaitItem()).isEqualTo(ThemeMode.LIGHT)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `snapshot carries the chosen theme by its enum name`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        repository.setThemeMode(ThemeMode.DARK)

        assertThat(repository.snapshot().themeMode).isEqualTo("DARK")
    }

    // --- Helper ---

    /**
     * Creates a real [androidx.datastore.preferences.core.Preferences] DataStore
     * backed by a temporary file and scoped to a [TestScope] with
     * [UnconfinedTestDispatcher] to drive its coroutines during tests.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun createTestDataStore(fileName: String = "preferences_test.preferences_pb") =
        PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher()),
            produceFile = {
                tempFolder.newFile(fileName)
            },
        )
}

private const val TIMEOUT_MS = 10_000L
