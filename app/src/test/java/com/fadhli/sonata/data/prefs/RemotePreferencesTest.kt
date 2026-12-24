package com.fadhli.sonata.data.prefs

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.test
import com.fadhli.sonata.data.remote.EncryptedSecret
import com.fadhli.sonata.data.remote.RemoteStreamQuality
import com.fadhli.sonata.data.remote.RemoteSyncResult
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The remote library preferences (i135-a, decision 4) on a real temp-file DataStore, as in [OnlineSourcesPreferencesTest].
 * Defaults: switch OFF, explainer not shown, no server, SMALLER streams on mobile, no sync yet. Server settings and the
 * remote switch are NOT part of the backup file.
 */
class RemotePreferencesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `the remote library is off by default`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.remoteLibraryEnabled.test {
            assertThat(awaitItem()).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `the remote explainer has not been shown by default`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        assertThat(repository.remoteExplainerShown.first()).isFalse()
    }

    @Test
    fun `the server url and username are empty by default, and no password is stored`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        assertThat(repository.remoteServerUrl.first()).isEmpty()
        assertThat(repository.remoteServerUsername.first()).isEmpty()
        assertThat(repository.remotePassword.first()).isNull()
    }

    @Test
    fun `mobile stream quality is SMALLER by default`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        assertThat(repository.remoteMobileQuality.first()).isEqualTo(RemoteStreamQuality.SMALLER)
    }

    @Test
    fun `no sync has been recorded by default`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        assertThat(repository.remoteLastSyncAt.first()).isNull()
        assertThat(repository.remoteLastSyncResult.first()).isNull()
    }

    @Test
    fun `each remote setting emits the value it was set to`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.remoteLibraryEnabled.test {
            assertThat(awaitItem()).isFalse()
            repository.setRemoteLibraryEnabled(true)
            assertThat(awaitItem()).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
        repository.remoteExplainerShown.test {
            assertThat(awaitItem()).isFalse()
            repository.setRemoteExplainerShown(true)
            assertThat(awaitItem()).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
        repository.setRemoteServer("https://music.example.ts.net:8443/key", "fadli")
        assertThat(repository.remoteServerUrl.first()).isEqualTo("https://music.example.ts.net:8443/key")
        assertThat(repository.remoteServerUsername.first()).isEqualTo("fadli")

        val secret = EncryptedSecret(ciphertext = "Y2lwaGVy", iv = "aXY=")
        repository.setRemotePassword(secret)
        assertThat(repository.remotePassword.first()).isEqualTo(secret)
        repository.setRemotePassword(null)
        assertThat(repository.remotePassword.first()).isNull()

        repository.setRemoteMobileQuality(RemoteStreamQuality.ORIGINAL)
        assertThat(repository.remoteMobileQuality.first()).isEqualTo(RemoteStreamQuality.ORIGINAL)
    }

    @Test
    fun `the last sync time and result are written together and read back`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        repository.setRemoteLastSync(at = 1_700_000_000_000L, result = RemoteSyncResult.Ok(537))

        assertThat(repository.remoteLastSyncAt.first()).isEqualTo(1_700_000_000_000L)
        assertThat(repository.remoteLastSyncResult.first()).isEqualTo(RemoteSyncResult.Ok(537))
    }

    @Test
    fun `every kind of last sync outcome round-trips, including a zero song count`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())

        listOf(
            RemoteSyncResult.Ok(0),
            RemoteSyncResult.AuthFailed,
            RemoteSyncResult.Unreachable,
            RemoteSyncResult.ServerError,
        ).forEach { outcome ->
            repository.setRemoteLastSync(at = 2_000L, result = outcome)

            assertThat(repository.remoteLastSyncResult.first()).isEqualTo(outcome)
        }
    }

    @Test
    fun `the remote settings survive a new repository over the same store`() = runTest {
        val dataStore = createTestDataStore()
        PreferencesRepository(dataStore).apply {
            setRemoteLibraryEnabled(true)
            setRemoteServer("https://music.example.ts.net:8443/key", "fadli")
            setRemoteMobileQuality(RemoteStreamQuality.ORIGINAL)
        }

        val reopened = PreferencesRepository(dataStore)

        assertThat(reopened.remoteLibraryEnabled.first()).isTrue()
        assertThat(reopened.remoteServerUsername.first()).isEqualTo("fadli")
        assertThat(reopened.remoteMobileQuality.first()).isEqualTo(RemoteStreamQuality.ORIGINAL)
    }

    @Test
    fun `remote settings are not part of the backup snapshot`() = runTest {
        val repository = PreferencesRepository(createTestDataStore())
        val before = repository.snapshot()

        repository.setRemoteLibraryEnabled(true)
        repository.setRemoteServer("https://music.example.ts.net:8443/key", "fadli")
        repository.setRemotePassword(EncryptedSecret(ciphertext = "Y2lwaGVy", iv = "aXY="))
        repository.setRemoteMobileQuality(RemoteStreamQuality.ORIGINAL)
        repository.setRemoteLastSync(at = 3_000L, result = RemoteSyncResult.Ok(10))

        assertThat(repository.snapshot()).isEqualTo(before)
    }

    private fun createTestDataStore() =
        PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher()),
            produceFile = { tempFolder.newFile("remote_preferences_test.preferences_pb") },
        )
}
