package com.fadhli.sonata.data.remote

import com.fadhli.sonata.data.online.OnlineNetworkMonitor
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * The sync and the reachability state of the remote library (i135-a, decisions 8 and 9).
 *
 * Triggers: once per app start (first run [INITIAL_DELAY_MS] after [start]), on [refresh], and once per network comeback
 * (a single ping). Never a polling loop. One sync at a time: a second [refresh] joins the running one. While the switch
 * is off nothing here makes a request or registers a network callback. Failures are silent: they only set [state] and
 * the stored last-sync result. No URL is ever logged.
 */
class RemoteLibrarySync(
    private val settings: RemoteSettings,
    private val api: SubsonicApi,
    private val catalog: RemoteCatalog,
    /**
     * Its own instance, NOT the Online sources one: `OnlineNetworkMonitor.stop()` clears its single callback, so sharing
     * it would let turning Online sources off silence the remote library.
     */
    private val network: OnlineNetworkMonitor,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {

    private val _state = MutableStateFlow(RemoteServerState.OFF)

    /** The state the Settings UI reads. */
    val state: StateFlow<RemoteServerState> = _state

    private val lock = Any()
    private var started = false
    private var watching = false
    private var running: Deferred<RemoteSyncResult?>? = null

    /**
     * Called once from `SonataApplication`. When the switch is on, schedules the first sync [INITIAL_DELAY_MS] later on
     * [scope] and starts watching the network. When the switch is off it registers nothing and makes no request. Calling
     * it again does nothing.
     */
    fun start() {
        synchronized(lock) {
            if (started) return
            started = true
        }
        scope.launch(ioDispatcher) {
            if (!settings.isEnabled()) {
                _state.value = RemoteServerState.OFF
                return@launch
            }
            delay(INITIAL_DELAY_MS)
            // Only now: registering earlier would make the monitor's first state look like a comeback and ping early.
            watchNetwork()
            refresh()
        }
    }

    /**
     * Runs a complete sync now, or joins the one already running. Returns the outcome, or null when nothing ran (switch off
     * or credentials not complete).
     */
    suspend fun refresh(): RemoteSyncResult? {
        val job = synchronized(lock) {
            running ?: scope.async(ioDispatcher) {
                try {
                    runSync()
                } finally {
                    synchronized(lock) { running = null }
                }
            }.also { running = it }
        }
        return job.await()
    }

    private suspend fun runSync(): RemoteSyncResult? {
        if (!settings.isEnabled()) {
            _state.value = RemoteServerState.OFF
            return null
        }
        val server = when (val connection = settings.connection()) {
            RemoteConnection.NotConfigured -> {
                _state.value = RemoteServerState.NOT_CONFIGURED
                return null
            }
            RemoteConnection.NeedsPassword -> {
                _state.value = RemoteServerState.NEEDS_PASSWORD
                return null
            }
            is RemoteConnection.Ready -> connection.server
        }
        val startedAt = clock()
        val result = try {
            fetchAll(server, startedAt)
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            RemoteSyncResult.Unreachable
        } catch (_: Exception) {
            RemoteSyncResult.ServerError
        }
        _state.value = when (result) {
            is RemoteSyncResult.Ok -> RemoteServerState.REACHABLE
            RemoteSyncResult.AuthFailed -> RemoteServerState.AUTH_FAILED
            RemoteSyncResult.Unreachable, RemoteSyncResult.ServerError -> RemoteServerState.UNREACHABLE
        }
        try {
            settings.recordSync(clock(), result)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Silent by design: the state is already set, only the stored last-sync record is lost.
        }
        // Idempotent; registered here too so a sync started by refresh() (switch turned on later) watches the network.
        watchNetwork()
        return result
    }

    /** Pages through the whole catalog. Only when every page arrived are the unseen rows marked missing. */
    private suspend fun fetchAll(server: RemoteServer, startedAt: Long): RemoteSyncResult {
        var offset = 0
        var total = 0
        while (true) {
            when (val page = api.songsPage(server, offset, PAGE_SIZE)) {
                is SubsonicOutcome.Failure -> return page.error.toSyncResult()
                is SubsonicOutcome.Success -> {
                    catalog.upsertPage(page.value, startedAt)
                    total += page.value.size
                    if (page.value.size < PAGE_SIZE) break
                    offset += PAGE_SIZE
                }
            }
        }
        // An empty first page over a non-empty catalog is more likely a server hiccup than an emptied library: keep the rows.
        if (total > 0 || !catalog.hasRows()) catalog.markMissingNotSeenSince(startedAt)
        return RemoteSyncResult.Ok(total)
    }

    /**
     * One collector on the network state, registered once and only while the switch is on: loss shows UNREACHABLE, each
     * comeback sends exactly one ping, unless the state is already REACHABLE (the first state a fresh monitor reports is a
     * baseline, not a comeback). Called after the initial delay, never at cold start.
     */
    private fun watchNetwork() {
        synchronized(lock) {
            if (watching) return
            watching = true
        }
        network.start()
        var wasAvailable = network.state.value.available
        scope.launch(ioDispatcher) {
            network.state.collect { net ->
                val available = net.available
                if (available == wasAvailable) return@collect
                wasAvailable = available
                if (available) { if (_state.value != RemoteServerState.REACHABLE) pingNow() } else markLost()
            }
        }
    }

    private suspend fun markLost() {
        if (settings.isEnabled() && settings.connection() is RemoteConnection.Ready) {
            _state.value = RemoteServerState.UNREACHABLE
        }
    }

    private suspend fun pingNow() {
        if (!settings.isEnabled()) {
            _state.value = RemoteServerState.OFF
            return
        }
        val server = when (val connection = settings.connection()) {
            RemoteConnection.NotConfigured -> {
                _state.value = RemoteServerState.NOT_CONFIGURED
                return
            }
            RemoteConnection.NeedsPassword -> {
                _state.value = RemoteServerState.NEEDS_PASSWORD
                return
            }
            is RemoteConnection.Ready -> connection.server
        }
        val outcome = try {
            api.ping(server)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            SubsonicOutcome.Failure(RemoteError.UNREACHABLE)
        }
        _state.value = when (outcome) {
            is SubsonicOutcome.Success -> RemoteServerState.REACHABLE
            is SubsonicOutcome.Failure ->
                if (outcome.error == RemoteError.AUTH_FAILED) RemoteServerState.AUTH_FAILED else RemoteServerState.UNREACHABLE
        }
    }

    private fun RemoteError.toSyncResult(): RemoteSyncResult = when (this) {
        RemoteError.AUTH_FAILED -> RemoteSyncResult.AuthFailed
        RemoteError.UNREACHABLE -> RemoteSyncResult.Unreachable
        RemoteError.SERVER_ERROR -> RemoteSyncResult.ServerError
    }

    companion object {
        /** The first automatic sync runs this long after start, so cold start is untouched. */
        const val INITIAL_DELAY_MS = 10_000L

        /** Page size for `search3` (`songCount`). A page shorter than this ends a complete sync. */
        const val PAGE_SIZE = 500
    }
}
