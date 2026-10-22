package com.fadhli.sonata.ui.library

import com.fadhli.sonata.data.library.LibraryRescanner
import com.fadhli.sonata.data.library.RescanResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * The one manual-rescan path (i14), shared by the Library screen and Settings (i15-a). It owns the in-flight
 * guard and the result channel, so a second tap from either screen while a scan runs is ignored, and there is
 * one feedback stream for the snackbar.
 *
 * Process-scoped on purpose: built once in `SonataApplication` with an application [scope], so a scan started
 * from Settings is not cancelled when that screen closes.
 */
class LibraryRescanCoordinator(
    private val rescanner: LibraryRescanner,
    private val scope: CoroutineScope,
) {
    private val rescanning = MutableStateFlow(false)
    private val rescanEvents = Channel<RescanResult>(Channel.BUFFERED)

    /** True while a scan is running; the rescan actions are disabled meanwhile. */
    val isRescanning: StateFlow<Boolean> = rescanning.asStateFlow()

    /**
     * One-shot outcomes for the feedback message. Not state: a result is an event, shown once. Collect it from
     * one place only (the app's snackbar host), since each result is delivered to a single collector.
     */
    val results: Flow<RescanResult> = rescanEvents.receiveAsFlow()

    /** Starts a manual library rescan. A call while one is already running is ignored. */
    fun rescan() {
        // Set synchronously (not inside the launched coroutine) so a second call can't slip in first.
        if (!rescanning.compareAndSet(expect = false, update = true)) return
        scope.launch {
            try {
                rescanEvents.send(rescanner.rescan())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // A scanner or storage failure must not crash the app; report it like a timeout ("try again").
                rescanEvents.send(RescanResult(pathsSent = 0, timedOut = true))
            } finally {
                rescanning.value = false
            }
        }
    }
}
