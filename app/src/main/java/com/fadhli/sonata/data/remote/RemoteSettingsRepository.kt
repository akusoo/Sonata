package com.fadhli.sonata.data.remote

import com.fadhli.sonata.data.prefs.PreferencesRepository
import kotlinx.coroutines.flow.first

/** The narrow view the sync needs of the user's remote settings. */
interface RemoteSettings {
    /** The Remote library switch (default OFF). */
    suspend fun isEnabled(): Boolean

    /** What the sync can connect with right now. Never throws; a password that does not decrypt is [RemoteConnection.NeedsPassword]. */
    suspend fun connection(): RemoteConnection

    /** Stores the time and outcome of a complete or partial library sync (not of a ping). */
    suspend fun recordSync(at: Long, result: RemoteSyncResult)
}

/** Whether the server can be used. Only [Ready] carries credentials. */
sealed interface RemoteConnection {
    /** No URL or no username saved yet. */
    data object NotConfigured : RemoteConnection

    /** URL and username are saved, but there is no password, or the stored one does not decrypt (for example after a restore onto a new phone). */
    data object NeedsPassword : RemoteConnection

    data class Ready(val server: RemoteServer) : RemoteConnection
}

/**
 * The credential store (i135-a decision 3) and the remote switch / last-sync record. URL, username, the switch and the
 * last-sync values live in [PreferencesRepository] (DataStore); the password is encrypted with [cipher] before it is
 * stored. Server settings are not part of the backup file.
 */
class RemoteSettingsRepository(
    private val preferences: PreferencesRepository,
    private val cipher: SecretCipher,
) : RemoteSettings {

    override suspend fun isEnabled(): Boolean = preferences.remoteLibraryEnabled.first()

    suspend fun setEnabled(enabled: Boolean) = preferences.setRemoteLibraryEnabled(enabled)

    /**
     * Checks and normalizes [rawUrl]. On [ServerUrlCheck.Valid] stores the normalized URL, [username] and the encrypted
     * [password] together; on NotHttps, Invalid or StorageFailed stores nothing. A blank [password] keeps the stored one.
     */
    suspend fun save(rawUrl: String, username: String, password: String): ServerUrlCheck {
        val check = checkServerUrl(rawUrl)
        if (check !is ServerUrlCheck.Valid) return check
        // Encrypt first so a Keystore failure stores nothing. A blank password keeps the one already stored.
        val secret = if (password.isEmpty()) {
            null
        } else {
            try {
                cipher.encrypt(password)
            } catch (_: Exception) {
                return ServerUrlCheck.StorageFailed
            }
        }
        preferences.setRemoteServer(check.baseUrl, username.trim())
        if (secret != null) preferences.setRemotePassword(secret)
        return check
    }

    override suspend fun connection(): RemoteConnection {
        val url = preferences.remoteServerUrl.first()
        val username = preferences.remoteServerUsername.first()
        if (url.isEmpty() || username.isEmpty()) return RemoteConnection.NotConfigured
        val secret = preferences.remotePassword.first() ?: return RemoteConnection.NeedsPassword
        val password = try {
            cipher.decrypt(secret)
        } catch (_: Exception) {
            null
        }
        if (password.isNullOrEmpty()) return RemoteConnection.NeedsPassword
        return RemoteConnection.Ready(RemoteServer(url, username, password))
    }

    override suspend fun recordSync(at: Long, result: RemoteSyncResult) = preferences.setRemoteLastSync(at, result)
}
