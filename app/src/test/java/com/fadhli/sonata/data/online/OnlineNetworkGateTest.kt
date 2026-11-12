package com.fadhli.sonata.data.online

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/**
 * [onlineRequestsAllowed] (i116-a, decision 4): the one gate checked before every request.
 * Allowed = enabled AND networkAvailable AND (NOT wifiOnly OR networkUnmetered).
 */
class OnlineNetworkGateTest {

    private data class Case(
        val enabled: Boolean,
        val wifiOnly: Boolean,
        val networkAvailable: Boolean,
        val networkUnmetered: Boolean,
        val allowed: Boolean,
    )

    @Test
    fun `the switch off blocks every request, whatever the network`() {
        for (wifiOnly in listOf(true, false)) {
            for (available in listOf(true, false)) {
                for (unmetered in listOf(true, false)) {
                    assertThat(
                        onlineRequestsAllowed(
                            enabled = false,
                            wifiOnly = wifiOnly,
                            networkAvailable = available,
                            networkUnmetered = unmetered,
                        ),
                    ).isFalse()
                }
            }
        }
    }

    @Test
    fun `the switch on follows the full table`() {
        val cases = listOf(
            // Wi-Fi only ON (the default): only an unmetered network passes.
            Case(enabled = true, wifiOnly = true, networkAvailable = true, networkUnmetered = true, allowed = true),
            Case(enabled = true, wifiOnly = true, networkAvailable = true, networkUnmetered = false, allowed = false),
            Case(enabled = true, wifiOnly = true, networkAvailable = false, networkUnmetered = false, allowed = false),
            // Wi-Fi only OFF: any network passes.
            Case(enabled = true, wifiOnly = false, networkAvailable = true, networkUnmetered = true, allowed = true),
            Case(enabled = true, wifiOnly = false, networkAvailable = true, networkUnmetered = false, allowed = true),
            Case(enabled = true, wifiOnly = false, networkAvailable = false, networkUnmetered = false, allowed = false),
        )
        for (case in cases) {
            assertWithMessage("$case").that(
                onlineRequestsAllowed(
                    enabled = case.enabled,
                    wifiOnly = case.wifiOnly,
                    networkAvailable = case.networkAvailable,
                    networkUnmetered = case.networkUnmetered,
                ),
            ).isEqualTo(case.allowed)
        }
    }

    @Test
    fun `mobile data is blocked while Wi-Fi only is on`() {
        assertThat(
            onlineRequestsAllowed(enabled = true, wifiOnly = true, networkAvailable = true, networkUnmetered = false),
        ).isFalse()
    }

    @Test
    fun `mobile data is allowed once Wi-Fi only is turned off`() {
        assertThat(
            onlineRequestsAllowed(enabled = true, wifiOnly = false, networkAvailable = true, networkUnmetered = false),
        ).isTrue()
    }

    @Test
    fun `no network at all blocks the request even with Wi-Fi only off`() {
        assertThat(
            onlineRequestsAllowed(enabled = true, wifiOnly = false, networkAvailable = false, networkUnmetered = false),
        ).isFalse()
    }
}
