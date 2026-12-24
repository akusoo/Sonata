package com.fadhli.sonata.data.remote

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.fadhli.sonata.data.prefs.PreferencesRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The credential store (i135-a, decision 3) on a real temp-file DataStore, with a [FakeSecretCipher] standing in for the
 * Android Keystore. A decryption failure (key gone after a restore onto a new phone) must read as NEEDS_PASSWORD and must
 * never throw.
 */
class RemoteSettingsRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val cipher = FakeSecretCipher()

    // --- saving the server ---

    @Test
    fun `a valid URL is saved normalized, with the username`() = runTest {
        val preferences = preferencesOver(createTestDataStore())
        val settings = RemoteSettingsRepository(preferences, cipher)

        val check = settings.save(" https://music.example.ts.net:8443/key/ ", "fadli", "sesame")

        assertThat(check).isEqualTo(ServerUrlCheck.Valid("https://music.example.ts.net:8443/key"))
        assertThat(preferences.remoteServerUrl.first()).isEqualTo("https://music.example.ts.net:8443/key")
        assertThat(preferences.remoteServerUsername.first()).isEqualTo("fadli")
    }

    @Test
    fun `a plain http URL is refused and nothing at all is stored`() = runTest {
        val preferences = preferencesOver(createTestDataStore())
        val settings = RemoteSettingsRepository(preferences, cipher)

        val check = settings.save("http://192.168.1.5:4533", "fadli", "sesame")

        assertThat(check).isEqualTo(ServerUrlCheck.NotHttps)
        assertThat(preferences.remoteServerUrl.first()).isEmpty()
        assertThat(preferences.remoteServerUsername.first()).isEmpty()
        assertThat(preferences.remotePassword.first()).isNull()
        assertThat(settings.connection()).isEqualTo(RemoteConnection.NotConfigured)
    }

    @Test
    fun `the password is stored encrypted, never in clear`() = runTest {
        val preferences = preferencesOver(createTestDataStore())
        val settings = RemoteSettingsRepository(preferences, cipher)

        settings.save("https://music.example.ts.net:8443/key", "fadli", "sesame")

        val stored = checkNotNull(preferences.remotePassword.first())
        assertThat(stored.ciphertext).doesNotContain("sesame")
        assertThat(stored.iv).isNotEmpty()
    }

    @Test
    fun `a Keystore failure while encrypting returns StorageFailed, never throws, and stores nothing`() = runTest {
        val preferences = preferencesOver(createTestDataStore())
        val settings = RemoteSettingsRepository(preferences, cipher)
        cipher.failEncrypt = true

        val check = settings.save("https://music.example.ts.net:8443/key", "fadli", "sesame")

        assertThat(check).isEqualTo(ServerUrlCheck.StorageFailed)
        assertThat(preferences.remoteServerUrl.first()).isEmpty()
        assertThat(preferences.remotePassword.first()).isNull()
    }

    @Test
    fun `a blank password keeps the previously stored one`() = runTest {
        val settings = RemoteSettingsRepository(preferencesOver(createTestDataStore()), cipher)
        settings.save("https://music.example.ts.net:8443/key", "fadli", "sesame")

        settings.save("https://other.example.ts.net:8443/key2", "fadli", "")

        assertThat(settings.connection()).isEqualTo(
            RemoteConnection.Ready(RemoteServer("https://other.example.ts.net:8443/key2", "fadli", "sesame")),
        )
    }

    // --- reading the connection ---

    @Test
    fun `with nothing saved the connection is NOT_CONFIGURED`() = runTest {
        val settings = RemoteSettingsRepository(preferencesOver(createTestDataStore()), cipher)

        assertThat(settings.connection()).isEqualTo(RemoteConnection.NotConfigured)
    }

    @Test
    fun `after a save the connection is Ready with the decrypted password`() = runTest {
        val settings = RemoteSettingsRepository(preferencesOver(createTestDataStore()), cipher)
        settings.save("https://music.example.ts.net:8443/key", "fadli", "sesame")

        assertThat(settings.connection()).isEqualTo(
            RemoteConnection.Ready(
                RemoteServer(
                    baseUrl = "https://music.example.ts.net:8443/key",
                    username = "fadli",
                    password = "sesame",
                ),
            ),
        )
    }

    @Test
    fun `a stored password that no longer decrypts reads as NEEDS_PASSWORD and does not throw`() = runTest {
        val settings = RemoteSettingsRepository(preferencesOver(createTestDataStore()), cipher)
        settings.save("https://music.example.ts.net:8443/key", "fadli", "sesame")

        cipher.keyPresent = false

        assertThat(settings.connection()).isEqualTo(RemoteConnection.NeedsPassword)
    }

    @Test
    fun `a URL and username with no password at all read as NEEDS_PASSWORD`() = runTest {
        val preferences = preferencesOver(createTestDataStore())
        preferences.setRemoteServer("https://music.example.ts.net:8443/key", "fadli")
        val settings = RemoteSettingsRepository(preferences, cipher)

        assertThat(settings.connection()).isEqualTo(RemoteConnection.NeedsPassword)
    }

    @Test
    fun `the saved connection survives a new repository over the same store`() = runTest {
        val dataStore = createTestDataStore()
        RemoteSettingsRepository(preferencesOver(dataStore), cipher)
            .save("https://music.example.ts.net:8443/key", "fadli", "sesame")

        val reopened = RemoteSettingsRepository(preferencesOver(dataStore), cipher)

        assertThat(reopened.connection()).isInstanceOf(RemoteConnection.Ready::class.java)
    }

    // --- the switch and the last sync ---

    @Test
    fun `the remote switch is off by default and follows setEnabled`() = runTest {
        val settings = RemoteSettingsRepository(preferencesOver(createTestDataStore()), cipher)

        assertThat(settings.isEnabled()).isFalse()

        settings.setEnabled(true)

        assertThat(settings.isEnabled()).isTrue()
    }

    @Test
    fun `recordSync stores the time and each kind of result, read back through preferences`() = runTest {
        val preferences = preferencesOver(createTestDataStore())
        val settings = RemoteSettingsRepository(preferences, cipher)
        val outcomes = listOf(
            RemoteSyncResult.Ok(537),
            RemoteSyncResult.AuthFailed,
            RemoteSyncResult.Unreachable,
            RemoteSyncResult.ServerError,
        )

        for (outcome in outcomes) {
            settings.recordSync(at = 123_000L, result = outcome)

            assertThat(preferences.remoteLastSyncAt.first()).isEqualTo(123_000L)
            assertThat(preferences.remoteLastSyncResult.first()).isEqualTo(outcome)
        }
    }

    private fun TestScope.createTestDataStore() =
        PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher()),
            produceFile = { tempFolder.newFile("remote_settings_test.preferences_pb") },
        )

    private fun preferencesOver(dataStore: DataStore<Preferences>) =
        PreferencesRepository(dataStore)
}
