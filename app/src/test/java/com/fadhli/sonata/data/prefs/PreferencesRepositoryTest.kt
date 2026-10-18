package com.fadhli.sonata.data.prefs

import android.util.Log
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import app.cash.turbine.test
import com.fadhli.sonata.playback.RepeatMode
import com.fadhli.sonata.ui.library.SortDirection
import com.fadhli.sonata.ui.library.SortOrder
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

        repository.setSortAndFilter(SortOrder.ARTIST, SortDirection.REVERSED, favoritesOnly = true)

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
        repository.setSortAndFilter(SortOrder.DURATION, SortDirection.REVERSED, favoritesOnly = true)

        repository.setSortAndFilter(SortOrder.TITLE, SortDirection.DEFAULT, favoritesOnly = false)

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

    // --- Helper ---

    /**
     * Creates a real [androidx.datastore.preferences.core.Preferences] DataStore
     * backed by a temporary file and scoped to a [TestScope] with
     * [UnconfinedTestDispatcher] to drive its coroutines during tests.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun createTestDataStore() =
        PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher()),
            produceFile = {
                tempFolder.newFile("preferences_test.preferences_pb")
            },
        )
}
