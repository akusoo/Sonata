package com.fadhli.sonata.data.prefs

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The Online sources preferences (i116-a, decision 11) on a real temp-file DataStore, as in
 * [PreferencesRepositoryTest]. Defaults: switch OFF, Wi-Fi only ON, explainer not yet shown.
 */
class OnlineSourcesPreferencesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `online sources is off by default`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.onlineSourcesEnabled.test {
            assertThat(awaitItem()).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `wi-fi only is on by default`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.onlineWifiOnly.test {
            assertThat(awaitItem()).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the explainer has not been shown by default`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.onlineExplainerShown.test {
            assertThat(awaitItem()).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `each online setting emits the value it was set to`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.onlineSourcesEnabled.test {
            assertThat(awaitItem()).isFalse()
            repository.setOnlineSourcesEnabled(true)
            assertThat(awaitItem()).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
        repository.onlineWifiOnly.test {
            assertThat(awaitItem()).isTrue()
            repository.setOnlineWifiOnly(false)
            assertThat(awaitItem()).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
        repository.onlineExplainerShown.test {
            assertThat(awaitItem()).isFalse()
            repository.setOnlineExplainerShown(true)
            assertThat(awaitItem()).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the online settings survive a new repository over the same store`() = runTest {
        val dataStore = createTestDataStore()
        PreferencesRepository(dataStore).apply {
            setOnlineSourcesEnabled(true)
            setOnlineWifiOnly(false)
        }

        val reopened = PreferencesRepository(dataStore)

        assertThat(reopened.onlineSourcesEnabled.first()).isTrue()
        assertThat(reopened.onlineWifiOnly.first()).isFalse()
    }

    private fun createTestDataStore() =
        PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher()),
            produceFile = { tempFolder.newFile("online_preferences_test.preferences_pb") },
        )
}
