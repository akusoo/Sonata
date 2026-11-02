package com.fadhli.sonata.data.crash

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Collections
import java.util.IdentityHashMap

/** App/device facts that go into a crash report. Plain values; the report never opens the database. */
data class CrashEnvironment(
    val versionName: String,
    val versionCode: Long,
    val manufacturer: String,
    val model: String,
    val androidRelease: String,
    val sdkInt: Int,
    val databaseVersion: Int,
)

private const val MAX_REPORT_CHARS = 32_000
private const val TRUNCATED_MARKER = "... (truncated)"
private const val MESSAGE_REMOVED = "(message removed)"

/**
 * Builds the crash report text. Exception messages are never included (they are where file paths, song titles
 * and playlist names end up): only class names and stack frames are kept. Capped at [MAX_REPORT_CHARS]; the header
 * is never cut, trace lines are.
 */
fun buildCrashReport(
    throwable: Throwable,
    threadName: String,
    info: CrashEnvironment,
    now: ZonedDateTime,
): String {
    val header = buildString {
        append("Sonata crash report\n")
        append("time: ").append(DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(now.withNano(0))).append('\n')
        append("version: ").append(info.versionName).append(" (").append(info.versionCode).append(")\n")
        append("device: ").append(info.manufacturer).append(' ').append(info.model).append('\n')
        append("android: ").append(info.androidRelease).append(" (API ").append(info.sdkInt).append(")\n")
        append("database: ").append(info.databaseVersion).append('\n')
        append("thread: ").append(threadName).append('\n')
        append('\n')
    }

    val seen: MutableSet<Throwable> = Collections.newSetFromMap(IdentityHashMap())
    val trace = ArrayList<String>()
    appendThrowable(throwable, "", "", seen, trace)

    val sb = StringBuilder(header)
    val reserve = TRUNCATED_MARKER.length + 1
    for ((i, line) in trace.withIndex()) {
        if (sb.length + line.length + 1 > MAX_REPORT_CHARS - reserve) {
            sb.append(TRUNCATED_MARKER).append('\n')
            return sb.toString()
        }
        sb.append(line).append('\n')
        if (i == trace.lastIndex) return sb.toString()
    }
    return sb.toString()
}

private fun appendThrowable(
    t: Throwable,
    prefix: String,
    indent: String,
    seen: MutableSet<Throwable>,
    out: MutableList<String>,
) {
    if (!seen.add(t)) return
    out += "$indent$prefix${t.javaClass.name}: $MESSAGE_REMOVED"
    for (frame in t.stackTrace) out += "$indent\tat $frame"
    for (s in t.suppressed) appendThrowable(s, "Suppressed: ", "$indent\t", seen, out)
    t.cause?.let { appendThrowable(it, "Caused by: ", indent, seen, out) }
}
