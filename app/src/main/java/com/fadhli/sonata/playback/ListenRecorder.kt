package com.fadhli.sonata.playback

import com.fadhli.sonata.data.listen.ListenRepository
import com.fadhli.sonata.data.listen.ListenSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * [ListenTracker.Sink] that writes to [ListenRepository] on [scope] (the application scope, so a service
 * being destroyed never cancels a pending write). Calls from the tracker are queued on one channel and
 * consumed by a single coroutine on [dispatcher], so an instance's insert always lands before its updates.
 * A failed write is dropped (history is best effort and must never crash playback).
 */
class ListenRecorder(
    private val repository: ListenRepository,
    scope: CoroutineScope,
    dispatcher: CoroutineDispatcher,
) : ListenTracker.Sink {

    private sealed interface Command {
        data class Start(val trackId: Long, val startedAt: Long, val durationMs: Long?, val source: ListenSource) : Command
        data class Progress(val listenedMs: Long, val durationMs: Long?) : Command
    }

    private val commands = Channel<Command>(Channel.UNLIMITED)

    init {
        scope.launch(dispatcher) {
            var rowId: Long? = null
            for (command in commands) {
                try {
                    when (command) {
                        is Command.Start -> {
                            rowId = null
                            rowId = repository.start(command.trackId, command.startedAt, command.durationMs, command.source)
                        }
                        is Command.Progress -> rowId?.let { repository.updateProgress(it, command.listenedMs, command.durationMs) }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Best effort: drop this write.
                }
            }
        }
    }

    override fun onStart(trackId: Long, startedAt: Long, durationMs: Long?, source: ListenSource) {
        commands.trySend(Command.Start(trackId, startedAt, durationMs, source))
    }

    override fun onProgress(listenedMs: Long, durationMs: Long?) {
        commands.trySend(Command.Progress(listenedMs, durationMs))
    }

    /**
     * No more calls will come (the service is going away). The consumer still writes what is already
     * queued, such as the final flush from `onDestroy`, and then ends, so a recreated service does not
     * leave one suspended coroutine behind per cycle.
     */
    fun close() {
        commands.close()
    }
}
