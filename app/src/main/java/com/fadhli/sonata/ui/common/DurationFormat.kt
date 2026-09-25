package com.fadhli.sonata.ui.common

/**
 * Formats a duration in milliseconds as "Mm Ss" (minutes and seconds).
 * Clamps negative values to "0m 0s".
 * Minutes can exceed 60 and are shown as a single number without hours (e.g. "75m 30s").
 *
 * Examples:
 * - 2_530_000 ms (42 min 10 sec) -> "42m 10s"
 * - 45_000 ms (45 sec) -> "0m 45s"
 * - 0 ms -> "0m 0s"
 * - 4_530_000 ms (75 min 30 sec) -> "75m 30s"
 * - 59_999 ms (59.999 sec) -> "0m 59s"
 * - negative -> "0m 0s"
 */
internal fun formatMinutesSeconds(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0L) / 1000
    return "${totalSeconds / 60}m ${totalSeconds % 60}s"
}

/**
 * Formats a duration in milliseconds as "Hh Mm" (hours and minutes) when >= 1 hour,
 * or just "Mm" (minutes) when < 1 hour.
 * Clamps negative values to "0m".
 *
 * Examples:
 * - 11_520_000 ms (3h12m) -> "3h 12m"
 * - 3_600_000 ms (1h) -> "1h 0m"
 * - 3_659_999 ms (1h 0m 59s) -> "1h 0m"
 * - 2_520_000 ms (42 min) -> "42m"
 * - 59_999 ms (59.999 sec) -> "0m"
 * - negative -> "0m"
 */
internal fun formatHoursMinutes(durationMs: Long): String {
    val totalMinutes = durationMs.coerceAtLeast(0L) / 60_000
    val hours = totalMinutes / 60
    return if (hours > 0) "${hours}h ${totalMinutes % 60}m" else "${totalMinutes}m"
}
