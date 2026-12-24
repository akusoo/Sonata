package com.fadhli.sonata.data.remote

import app.cash.turbine.test
import com.fadhli.sonata.MainDispatcherRule
import com.fadhli.sonata.data.online.OnlineNetworkState
import com.google.common.truth.Truth.assertThat
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * [RemoteLibrarySync]: the switch, the credentials, the first-sync delay, paging and the complete-sync missing rule,
 * failures, one sync at a time, and the network-driven pings (i135-a, decisions 8 and 9). Everything is faked: the sync
 * is driven on the test scheduler, so the ten-second delay is virtual and no test touches the network.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RemoteLibrarySyncTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeSubsonicApi()
    private val settings = FakeRemoteSettings()
    private val catalog = FakeRemoteCatalog()
    private val network = FakeNetworkMonitor()
    private var now = 1_000L

    private fun TestScope.newSync(): RemoteLibrarySync = RemoteLibrarySync(
        settings = settings,
        api = api,
        catalog = catalog,
        network = network,
        scope = backgroundScope,
        ioDispatcher = mainDispatcherRule.dispatcher,
        clock = { now },
    )

    // --- switch and credentials: nothing runs ---

    @Test
    fun `switch off means zero API calls, no network callback, and state OFF`() = runTest(mainDispatcherRule.dispatcher) {
        settings.enabled = false
        val sync = newSync()

        sync.start()
        network.mutableState.value = OnlineNetworkState(available = true, unmetered = true)
        advanceTimeBy(RemoteLibrarySync.INITIAL_DELAY_MS * 2)
        runCurrent()

        assertThat(sync.refresh()).isNull()
        assertThat(api.totalCalls).isEqualTo(0)
        assertThat(network.starts).isEqualTo(0)
        sync.expectState(RemoteServerState.OFF)
    }

    @Test
    fun `missing server settings mean no request, nothing recorded, and state NOT_CONFIGURED`() = runTest(mainDispatcherRule.dispatcher) {
        settings.connection = RemoteConnection.NotConfigured
        val sync = newSync()

        sync.start()
        advanceTimeBy(RemoteLibrarySync.INITIAL_DELAY_MS)
        runCurrent()

        assertThat(sync.refresh()).isNull()
        assertThat(api.totalCalls).isEqualTo(0)
        assertThat(settings.recorded).isEmpty()
        sync.expectState(RemoteServerState.NOT_CONFIGURED)
    }

    @Test
    fun `an unreadable password means no request and state NEEDS_PASSWORD`() = runTest(mainDispatcherRule.dispatcher) {
        settings.connection = RemoteConnection.NeedsPassword
        val sync = newSync()

        assertThat(sync.refresh()).isNull()
        assertThat(api.totalCalls).isEqualTo(0)
        sync.expectState(RemoteServerState.NEEDS_PASSWORD)
    }

    // --- start-up timing ---

    @Test
    fun `the first automatic sync waits ten seconds after start`() = runTest(mainDispatcherRule.dispatcher) {
        api.page = { offset -> SubsonicOutcome.Success(songsFrom(offset, 2)) }
        val sync = newSync()

        sync.start()
        advanceTimeBy(RemoteLibrarySync.INITIAL_DELAY_MS - 1)
        runCurrent()
        assertThat(api.pageRequests).isEmpty()

        advanceTimeBy(1)
        runCurrent()
        assertThat(api.pageRequests).containsExactly(0 to RemoteLibrarySync.PAGE_SIZE)
    }

    @Test
    fun `a fresh network monitor with the switch on sends no request before the initial delay`() = runTest(mainDispatcherRule.dispatcher) {
        val sync = newSync()

        sync.start()
        // A real monitor reports its first state right after registration: that is a baseline, not a comeback.
        network.mutableState.value = OnlineNetworkState(available = true, unmetered = true)
        advanceTimeBy(RemoteLibrarySync.INITIAL_DELAY_MS - 1)
        runCurrent()

        assertThat(api.totalCalls).isEqualTo(0)
        assertThat(network.starts).isEqualTo(0)
    }

    @Test
    fun `the first network state after the initial sync is a baseline, not a comeback, so no redundant ping`() = runTest(mainDispatcherRule.dispatcher) {
        val sync = newSync()

        sync.start()
        advanceTimeBy(RemoteLibrarySync.INITIAL_DELAY_MS)
        runCurrent()
        network.mutableState.value = OnlineNetworkState(available = true, unmetered = true)
        runCurrent()

        assertThat(api.pings).isEmpty()
        sync.expectState(RemoteServerState.REACHABLE)
    }

    @Test
    fun `calling start twice still runs one automatic sync`() = runTest(mainDispatcherRule.dispatcher) {
        api.page = { offset -> SubsonicOutcome.Success(songsFrom(offset, 2)) }
        val sync = newSync()

        sync.start()
        sync.start()
        advanceTimeBy(RemoteLibrarySync.INITIAL_DELAY_MS)
        runCurrent()

        assertThat(api.pageRequests).hasSize(1)
    }

    // --- paging and the complete-sync rule ---

    @Test
    fun `a short page ends a complete sync, reports the song count, and marks the rest missing`() = runTest(mainDispatcherRule.dispatcher) {
        now = 5_000L
        api.page = { offset -> if (offset == 0) SubsonicOutcome.Success(songsFrom(0, 500)) else SubsonicOutcome.Success(songsFrom(500, 37)) }
        val sync = newSync()

        val result = sync.refresh()

        assertThat(result).isEqualTo(RemoteSyncResult.Ok(537))
        assertThat(api.pageRequests).containsExactly(0 to 500, 500 to 500).inOrder()
        assertThat(catalog.pages.map { it.first.size }).containsExactly(500, 37).inOrder()
        assertThat(catalog.pages.map { it.second }).containsExactly(5_000L, 5_000L).inOrder()
        assertThat(catalog.markedSince).containsExactly(5_000L)
        assertThat(settings.recorded).containsExactly(5_000L to RemoteSyncResult.Ok(537))
        sync.expectState(RemoteServerState.REACHABLE)
    }

    @Test
    fun `a full page followed by an empty page ends the sync there`() = runTest(mainDispatcherRule.dispatcher) {
        api.page = { offset -> if (offset == 0) SubsonicOutcome.Success(songsFrom(0, 500)) else SubsonicOutcome.Success(emptyList()) }
        val sync = newSync()

        val result = sync.refresh()

        assertThat(result).isEqualTo(RemoteSyncResult.Ok(500))
        assertThat(api.pageRequests).containsExactly(0 to 500, 500 to 500).inOrder()
        assertThat(catalog.markedSince).hasSize(1)
    }

    @Test
    fun `an empty library is a complete sync of zero songs, so every row is marked missing`() = runTest(mainDispatcherRule.dispatcher) {
        now = 9_000L
        val sync = newSync()

        val result = sync.refresh()

        assertThat(result).isEqualTo(RemoteSyncResult.Ok(0))
        assertThat(api.pageRequests).containsExactly(0 to 500)
        assertThat(catalog.markedSince).containsExactly(9_000L)
    }

    @Test
    fun `an empty first page while the catalog has rows marks nothing missing`() = runTest(mainDispatcherRule.dispatcher) {
        catalog.hasRowsValue = true
        val sync = newSync()

        val result = sync.refresh()

        assertThat(result).isEqualTo(RemoteSyncResult.Ok(0))
        assertThat(catalog.markedSince).isEmpty()
    }

    // --- failures: silent, and never a missing flag from a partial run ---

    @Test
    fun `a failed page marks nothing missing, keeps the pages already fetched, and reports UNREACHABLE`() = runTest(mainDispatcherRule.dispatcher) {
        api.page = { offset ->
            if (offset == 0) SubsonicOutcome.Success(songsFrom(0, 500)) else SubsonicOutcome.Failure(RemoteError.UNREACHABLE)
        }
        val sync = newSync()

        val result = sync.refresh()

        assertThat(result).isEqualTo(RemoteSyncResult.Unreachable)
        assertThat(catalog.pages).hasSize(1)
        assertThat(catalog.markedSince).isEmpty()
        assertThat(settings.recorded).containsExactly(now to RemoteSyncResult.Unreachable)
        sync.expectState(RemoteServerState.UNREACHABLE)
    }

    @Test
    fun `an auth failure mid-sync is AUTH_FAILED, changes no missing flag, and sets the state`() = runTest(mainDispatcherRule.dispatcher) {
        api.page = { SubsonicOutcome.Failure(RemoteError.AUTH_FAILED) }
        val sync = newSync()

        val result = sync.refresh()

        assertThat(result).isEqualTo(RemoteSyncResult.AuthFailed)
        assertThat(catalog.markedSince).isEmpty()
        sync.expectState(RemoteServerState.AUTH_FAILED)
    }

    @Test
    fun `a server error is SERVER_ERROR and the state shows the library as unreachable`() = runTest(mainDispatcherRule.dispatcher) {
        api.page = { SubsonicOutcome.Failure(RemoteError.SERVER_ERROR) }
        val sync = newSync()

        val result = sync.refresh()

        assertThat(result).isEqualTo(RemoteSyncResult.ServerError)
        assertThat(catalog.markedSince).isEmpty()
        sync.expectState(RemoteServerState.UNREACHABLE)
    }

    @Test
    fun `an exception thrown by the API is treated as unreachable and never escapes`() = runTest(mainDispatcherRule.dispatcher) {
        api.throwOnPage = IOException("socket closed")
        val sync = newSync()

        val result = sync.refresh()

        assertThat(result).isEqualTo(RemoteSyncResult.Unreachable)
        assertThat(catalog.markedSince).isEmpty()
    }

    // --- one sync at a time ---

    @Test
    fun `a second refresh while one is running joins it and makes no second request`() = runTest(mainDispatcherRule.dispatcher) {
        val gate = CompletableDeferred<Unit>()
        api.gate = gate
        api.page = { SubsonicOutcome.Success(songsFrom(0, 3)) }
        val sync = newSync()

        val first = async { sync.refresh() }
        val second = async { sync.refresh() }
        runCurrent()
        assertThat(api.pageRequests).hasSize(1)

        gate.complete(Unit)
        runCurrent()

        assertThat(first.await()).isEqualTo(RemoteSyncResult.Ok(3))
        assertThat(second.await()).isEqualTo(RemoteSyncResult.Ok(3))
        assertThat(api.pageRequests).hasSize(1)
        assertThat(settings.recorded).hasSize(1)
    }

    // --- the network: one ping on each comeback, never a sync, never a loop ---

    @Test
    fun `the network coming back after a loss sends exactly one ping with the saved server, and state REACHABLE`() = runTest(mainDispatcherRule.dispatcher) {
        val sync = startedAndSynced()

        comeback()

        assertThat(api.pings).containsExactly(testServer)
        assertThat(api.pageRequests).isEmpty()
        assertThat(settings.recorded).isEmpty()
        sync.expectState(RemoteServerState.REACHABLE)
    }

    @Test
    fun `each comeback of the network sends one ping, a metered switch does not`() = runTest(mainDispatcherRule.dispatcher) {
        startedAndSynced()

        comeback()
        network.mutableState.value = OnlineNetworkState(available = true, unmetered = false)
        runCurrent()
        comeback(unmetered = false)

        assertThat(api.pings).hasSize(2)
    }

    @Test
    fun `losing the network shows UNREACHABLE and sends no request`() = runTest(mainDispatcherRule.dispatcher) {
        val sync = startedAndSynced()

        network.mutableState.value = OnlineNetworkState.NONE
        runCurrent()

        assertThat(api.pings).isEmpty()
        assertThat(api.pageRequests).isEmpty()
        sync.expectState(RemoteServerState.UNREACHABLE)
    }

    @Test
    fun `a ping refused as auth failure sets AUTH_FAILED`() = runTest(mainDispatcherRule.dispatcher) {
        val sync = startedAndSynced()
        api.pingResult = SubsonicOutcome.Failure(RemoteError.AUTH_FAILED)

        comeback()

        sync.expectState(RemoteServerState.AUTH_FAILED)
    }

    @Test
    fun `a ping that gets a server error is shown as UNREACHABLE`() = runTest(mainDispatcherRule.dispatcher) {
        val sync = startedAndSynced()
        api.pingResult = SubsonicOutcome.Failure(RemoteError.SERVER_ERROR)

        comeback()

        sync.expectState(RemoteServerState.UNREACHABLE)
    }

    /** Starts, lets the first sync run, then reports the network as up (the baseline), and forgets those calls. */
    private fun TestScope.startedAndSynced(): RemoteLibrarySync {
        val sync = newSync()
        sync.start()
        advanceTimeBy(RemoteLibrarySync.INITIAL_DELAY_MS)
        runCurrent()
        network.mutableState.value = OnlineNetworkState(available = true, unmetered = true)
        runCurrent()
        api.pings.clear()
        api.pageRequests.clear()
        settings.recorded.clear()
        return sync
    }

    /** A loss followed by a comeback of the network. */
    private fun TestScope.comeback(unmetered: Boolean = true) {
        network.mutableState.value = OnlineNetworkState.NONE
        runCurrent()
        network.mutableState.value = OnlineNetworkState(available = true, unmetered = unmetered)
        runCurrent()
    }

    /** Checks the state now, through Turbine, so the assertion sees the value the UI would see. */
    private suspend fun RemoteLibrarySync.expectState(expected: RemoteServerState) {
        state.test {
            assertThat(expectMostRecentItem()).isEqualTo(expected)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
