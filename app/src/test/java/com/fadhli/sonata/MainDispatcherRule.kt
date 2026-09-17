package com.fadhli.sonata

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * Routes `Dispatchers.Main` — what `viewModelScope.launch` actually
 * dispatches onto — through [dispatcher] for the duration of a test.
 *
 * Without this, no test in this project ever calls `Dispatchers.setMain`,
 * so `viewModelScope.launch { ... }` silently runs on a real
 * `Dispatchers.Default` background thread, completely disconnected from
 * `runTest`'s own virtual-time scheduler. A test that calls
 * `testScheduler.advanceUntilIdle()` and then immediately asserts a
 * `viewModelScope`-launched side effect (e.g. MockK `coVerify`) is racing
 * that real thread, not actually synchronized with it — it can pass by
 * coincidence in a quick local run and fail non-deterministically under
 * load or in CI. `advanceUntilIdle()` alone does not fix this; it only
 * drains `runTest`'s own scheduler, which the launched coroutine was never
 * running on in the first place.
 *
 * [dispatcher] must be passed into every affected test's own `runTest(...)`
 * call (`runTest(mainDispatcherRule.dispatcher) { ... }`) so it's backed by
 * the *same* scheduler `advanceUntilIdle()`/Turbine's cooperative awaiting
 * drive — a `StandardTestDispatcher()` constructed separately, with its own
 * scheduler, would just never advance at all (an `UnconfinedTestDispatcher`
 * was tried instead of this and rejected: it makes a `stateIn`-backed
 * `StateFlow`'s upstream collection run eagerly/synchronously to completion
 * on first subscription, which collapses a Loading-then-Loaded sequence
 * before Turbine's `.test { }` ever observes the intermediate `Loading`
 * value — `StandardTestDispatcher` cooperatively queues instead, so
 * Turbine can observe each emission in order).
 *
 * Apply via `@get:Rule val mainDispatcherRule = MainDispatcherRule()` on any
 * test class whose ViewModel under test calls `viewModelScope.launch` and
 * whose tests assert on what that launch does.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
