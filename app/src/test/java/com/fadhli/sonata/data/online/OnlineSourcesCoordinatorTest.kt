package com.fadhli.sonata.data.online

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnlineSourcesCoordinatorTest {

    private class FakeMonitor : OnlineNetworkMonitor {
        override val state = MutableStateFlow(OnlineNetworkState.NONE)
        var started = 0
        var stopped = 0
        override fun start() { started++ }
        override fun stop() { stopped++ }
    }

    private class FakeWorker : OnlineWorker {
        var started = 0
        var stopped = 0
        var wakes = 0
        override fun start() { started++ }
        override fun stop() { stopped++ }
        override fun wake() { wakes++ }
    }

    private class Setup {
        val enabled = MutableStateFlow(false)
        val wifiOnly = MutableStateFlow(true)
        val monitor = FakeMonitor()
        val worker = FakeWorker()
        var monitorCreated = 0
        var workerCreated = 0
        val scope = TestScope()
        val coordinator = OnlineSourcesCoordinator(
            enabled = enabled,
            wifiOnly = wifiOnly,
            network = { monitorCreated++; monitor },
            worker = { workerCreated++; worker },
            scope = scope,
        )
    }

    @Test
    fun `with the switch off at start nothing is created, started or allowed`() {
        val s = Setup()

        s.coordinator.start()
        s.scope.runCurrent()

        assertThat(s.monitorCreated).isEqualTo(0)
        assertThat(s.workerCreated).isEqualTo(0)
        assertThat(s.coordinator.requestsAllowed()).isFalse()
        s.scope.cancel()
    }

    @Test
    fun `turning the switch on starts the monitor and worker, and requests wait for the network`() {
        val s = Setup()
        s.coordinator.start()
        s.enabled.value = true
        s.scope.runCurrent()

        assertThat(s.monitor.started).isEqualTo(1)
        assertThat(s.worker.started).isEqualTo(1)
        assertThat(s.coordinator.requestsAllowed()).isFalse()

        s.monitor.state.value = OnlineNetworkState(available = true, unmetered = true)
        s.scope.runCurrent()
        assertThat(s.coordinator.requestsAllowed()).isTrue()
        assertThat(s.worker.wakes).isAtLeast(1)
        s.scope.cancel()
    }

    @Test
    fun `mobile data is refused while Wi-Fi only is on and allowed once it is turned off`() {
        val s = Setup()
        s.coordinator.start()
        s.enabled.value = true
        s.monitor.state.value = OnlineNetworkState(available = true, unmetered = false)
        s.scope.runCurrent()
        assertThat(s.coordinator.requestsAllowed()).isFalse()

        s.wifiOnly.value = false
        s.scope.runCurrent()
        assertThat(s.coordinator.requestsAllowed()).isTrue()
        s.scope.cancel()
    }

    @Test
    fun `turning the switch off stops the worker and the monitor and closes the gate`() {
        val s = Setup()
        s.coordinator.start()
        s.enabled.value = true
        s.monitor.state.value = OnlineNetworkState(available = true, unmetered = true)
        s.scope.runCurrent()

        s.enabled.value = false
        s.scope.runCurrent()

        assertThat(s.worker.stopped).isEqualTo(1)
        assertThat(s.monitor.stopped).isEqualTo(1)
        assertThat(s.coordinator.requestsAllowed()).isFalse()
        s.scope.cancel()
    }
}
