package com.fadhli.sonata.data.crash

import java.time.ZonedDateTime

/**
 * Wraps the previous default handler: writes the scrubbed report, then ALWAYS calls the previous handler so
 * Android's normal crash behaviour is unchanged. Every failure while reporting is swallowed.
 */
class CrashHandler(
    private val store: CrashReportStore,
    private val environment: () -> CrashEnvironment,
    private val clock: () -> ZonedDateTime,
    private val previous: Thread.UncaughtExceptionHandler?,
) : Thread.UncaughtExceptionHandler {

    private val reentered = ThreadLocal<Boolean>()

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        // Re-entry (the handler or the previous one crashing back into us): the outer call is already on it.
        if (reentered.get() == true) return
        reentered.set(true)
        try {
            try {
                store.write(buildCrashReport(throwable, thread.name, environment(), clock()))
            } catch (_: Throwable) {
                // Never let reporting get in the way of the normal crash path.
            }
            try {
                previous?.uncaughtException(thread, throwable)
            } catch (_: Throwable) {
            }
        } finally {
            reentered.remove()
        }
    }

    companion object {
        fun install(
            store: CrashReportStore,
            environment: () -> CrashEnvironment,
            clock: () -> ZonedDateTime,
        ): CrashHandler {
            val handler = CrashHandler(store, environment, clock, Thread.getDefaultUncaughtExceptionHandler())
            Thread.setDefaultUncaughtExceptionHandler(handler)
            return handler
        }
    }
}
