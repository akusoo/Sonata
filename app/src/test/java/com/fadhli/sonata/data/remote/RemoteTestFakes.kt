package com.fadhli.sonata.data.remote

import com.fadhli.sonata.data.db.RemoteTrackDao
import com.fadhli.sonata.data.db.RemoteTrackEntity
import com.fadhli.sonata.data.online.OnlineNetworkMonitor
import com.fadhli.sonata.data.online.OnlineNetworkState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A throwaway server used wherever a test needs a connection that is ready. Never contacted: the API is faked. */
internal val testServer = RemoteServer(
    baseUrl = "https://music.example.ts.net:8443/key",
    username = "fadli",
    password = "sesame",
)

/** Scripted [SubsonicApi]: records every request, never touches the network. */
internal class FakeSubsonicApi : SubsonicApi {
    var pingResult: SubsonicOutcome<Unit> = SubsonicOutcome.Success(Unit)

    /** Answer for a `search3` page, by its offset. Default: an empty library. */
    var page: (offset: Int) -> SubsonicOutcome<List<RemoteSong>> = { SubsonicOutcome.Success(emptyList()) }

    /** When set, every page request waits on it before answering (used to hold a sync open). */
    var gate: CompletableDeferred<Unit>? = null

    /** When set, every page request throws this instead of answering. */
    var throwOnPage: Throwable? = null

    val pings = mutableListOf<RemoteServer>()
    val pageRequests = mutableListOf<Pair<Int, Int>>()

    /** Every request this fake was asked to make: the number the "switch off means zero calls" rules count. */
    val totalCalls: Int get() = pings.size + pageRequests.size

    override suspend fun ping(server: RemoteServer): SubsonicOutcome<Unit> {
        pings += server
        return pingResult
    }

    override suspend fun songsPage(server: RemoteServer, offset: Int, count: Int): SubsonicOutcome<List<RemoteSong>> {
        pageRequests += offset to count
        gate?.await()
        throwOnPage?.let { throw it }
        return page(offset)
    }
}

/** A [RemoteSettings] with a fixed switch and connection. Records what the sync writes back. */
internal class FakeRemoteSettings(
    var enabled: Boolean = true,
    var connection: RemoteConnection = RemoteConnection.Ready(testServer),
) : RemoteSettings {
    val recorded = mutableListOf<Pair<Long, RemoteSyncResult>>()

    override suspend fun isEnabled(): Boolean = enabled

    override suspend fun connection(): RemoteConnection = connection

    override suspend fun recordSync(at: Long, result: RemoteSyncResult) {
        recorded += at to result
    }
}

/** Records the catalog writes the sync makes, in order. */
internal class FakeRemoteCatalog : RemoteCatalog {
    /** Each upserted page with the `seenAt` it was written with. */
    val pages = mutableListOf<Pair<List<RemoteSong>, Long>>()

    /** The `syncStartedAt` of every missing-marking call (only a complete sync makes one). */
    val markedSince = mutableListOf<Long>()

    /** Whether the catalog already holds rows (the guard against an empty first page wiping it). */
    var hasRowsValue = false

    override suspend fun hasRows(): Boolean = hasRowsValue

    override suspend fun upsertPage(songs: List<RemoteSong>, seenAt: Long) {
        pages += songs to seenAt
    }

    override suspend fun markMissingNotSeenSince(syncStartedAt: Long) {
        markedSince += syncStartedAt
    }
}

/** A network monitor the test drives by setting [state]. Counts start and stop so "no callback while off" is checkable. */
internal class FakeNetworkMonitor : OnlineNetworkMonitor {
    override val state: StateFlow<OnlineNetworkState> get() = mutableState
    val mutableState = MutableStateFlow(OnlineNetworkState.NONE)
    var starts = 0
        private set
    var stops = 0
        private set

    override fun start() {
        starts++
    }

    override fun stop() {
        stops++
    }
}

/** In-memory [RemoteTrackDao], keyed by id like the real primary key. */
internal class FakeRemoteTrackDao : RemoteTrackDao {
    private val rows = linkedMapOf<Long, RemoteTrackEntity>()

    override suspend fun minId(): Long? = rows.keys.minOrNull()

    override suspend fun findByRemoteId(remoteId: String): RemoteTrackEntity? =
        rows.values.firstOrNull { it.remoteId == remoteId }

    override suspend fun upsert(row: RemoteTrackEntity) {
        rows[row.id] = row
    }

    override suspend fun allOnce(): List<RemoteTrackEntity> = rows.values.sortedBy { it.id }

    override suspend fun markMissingSeenBefore(syncStartedAt: Long) {
        rows.replaceAll { _, row -> if (row.lastSeenAt != syncStartedAt) row.copy(missing = true) else row }
    }
}

/** Fake [SecretCipher]: "encrypts" by reversing, and can be told the key is gone (as after a restore onto a new phone). */
internal class FakeSecretCipher : SecretCipher {
    var keyPresent = true
    var failEncrypt = false
    private var counter = 0

    override fun encrypt(plaintext: String): EncryptedSecret {
        if (failEncrypt) throw java.security.GeneralSecurityException("keystore unavailable")
        return EncryptedSecret(ciphertext = "enc:" + plaintext.reversed(), iv = "iv-${counter++}")
    }

    override fun decrypt(secret: EncryptedSecret): String? {
        if (!keyPresent) return null
        if (!secret.ciphertext.startsWith("enc:")) return null
        return secret.ciphertext.removePrefix("enc:").reversed()
    }
}

/** [count] distinct songs with ids `s-<offset + i>`, for building pages. */
internal fun songsFrom(offset: Int, count: Int): List<RemoteSong> =
    List(count) { i -> RemoteSong(id = "s-${offset + i}", title = "Song ${offset + i}") }
