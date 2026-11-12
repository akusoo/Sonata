package com.fadhli.sonata.data.online

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Wires the Online sources settings to the worker (i116-a). While the switch is OFF (the default) this holds one
 * collector on the switch and nothing else: the worker and the network monitor are created through the providers only
 * when the switch is first ON, and no request can happen ([requestsAllowed] is false). Turning the switch on starts the
 * network monitor and the worker; turning it off stops both. Wi-Fi-only and network changes wake the worker so it
 * retries then, never in a loop.
 *
 * [requestsAllowed] is the one gate ([onlineRequestsAllowed]) over the latest values; the queue and the HTTP layer call
 * it before every request.
 */
class OnlineSourcesCoordinator(
    private val enabled: Flow<Boolean>,
    private val wifiOnly: Flow<Boolean>,
    private val network: () -> OnlineNetworkMonitor,
    private val worker: () -> OnlineWorker,
    private val scope: CoroutineScope,
) {
    @Volatile private var enabledNow = false
    @Volatile private var wifiOnlyNow = true
    @Volatile private var networkNow = OnlineNetworkState.NONE

    fun requestsAllowed(): Boolean =
        onlineRequestsAllowed(enabledNow, wifiOnlyNow, networkNow.available, networkNow.unmetered)

    /** Begins watching the switch. Call once, from the application scope. */
    fun start() {
        scope.launch {
            enabled.distinctUntilChanged().collectLatest { on ->
                enabledNow = on
                if (!on) return@collectLatest
                val monitor = network()
                val queue = worker()
                monitor.start()
                queue.start()
                try {
                    coroutineScope {
                        launch { wifiOnly.collect { wifiOnlyNow = it; queue.wake() } }
                        launch { monitor.state.collect { networkNow = it; queue.wake() } }
                        awaitCancellation()
                    }
                } finally {
                    enabledNow = false
                    queue.stop()
                    monitor.stop()
                    networkNow = OnlineNetworkState.NONE
                }
            }
        }
    }
}
