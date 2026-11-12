package com.fadhli.sonata.data.online

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What the gate needs to know about the network right now. */
data class OnlineNetworkState(val available: Boolean, val unmetered: Boolean) {
    companion object {
        val NONE = OnlineNetworkState(available = false, unmetered = false)
    }
}

/** A network state source that costs nothing until [start]; an interface so the coordinator test uses a fake. */
interface OnlineNetworkMonitor {
    val state: StateFlow<OnlineNetworkState>
    fun start()
    fun stop()
}

/**
 * `ConnectivityManager` default-network callback (needs `ACCESS_NETWORK_STATE`). Registered only between [start] and
 * [stop], i.e. only while the Online sources switch is on. "Available" means the default network has validated
 * internet; "unmetered" is `NET_CAPABILITY_NOT_METERED` (Wi-Fi, and mobile plans the carrier flags unmetered).
 */
class AndroidOnlineNetworkMonitor(context: Context) : OnlineNetworkMonitor {

    private val connectivity = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val _state = MutableStateFlow(OnlineNetworkState.NONE)
    override val state: StateFlow<OnlineNetworkState> = _state

    private var callback: ConnectivityManager.NetworkCallback? = null

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            _state.value = OnlineNetworkState(
                available = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                unmetered = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            )
        }

        override fun onLost(network: Network) {
            _state.value = OnlineNetworkState.NONE
        }
    }

    @Synchronized
    override fun start() {
        if (callback != null) return
        try {
            connectivity.registerDefaultNetworkCallback(networkCallback)
            callback = networkCallback
        } catch (_: RuntimeException) {
            // Silent by design: with no callback the state stays NONE and nothing is requested.
        }
    }

    @Synchronized
    override fun stop() {
        if (callback == null) return
        try {
            connectivity.unregisterNetworkCallback(networkCallback)
        } catch (_: RuntimeException) {
        }
        callback = null
        _state.value = OnlineNetworkState.NONE
    }
}
