package com.fadhli.sonata.ui.nowplaying

import androidx.annotation.StringRes
import com.fadhli.sonata.R
import java.util.Locale

/**
 * Formats elapsed time labels for the Now Playing screen's scrub line.
 *
 * Returns a zero-padded time string with seconds floored (not rounded).
 * Under an hour: "MM:SS" (e.g. "01:58", "00:00").
 * An hour or more: "H:MM:SS" with unpadded hour (e.g. "1:05:09").
 *
 * Negative positions clamp to "00:00".
 */
internal fun formatElapsedLabel(positionMs: Long): String =
    formatClock(positionMs.coerceAtLeast(0L) / 1000)

/** [totalSeconds] as "MM:SS", or "H:MM:SS" from an hour up. Locale.US so digits are always ASCII. */
private fun formatClock(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = totalSeconds / 60 % 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/** U+2212, a real minus sign (a hyphen-minus is narrower and reads as a dash in the mono face). */
private const val MINUS = "\u2212"

/**
 * Formats remaining time labels for the Now Playing screen's scrub line.
 *
 * Returns a time string with a leading real minus sign (U+2212, "−", not a hyphen-minus)
 * and the same format as [formatElapsedLabel]. Seconds are floored.
 *
 * The position is clamped into 0..duration. Unknown or invalid duration
 * (C.TIME_UNSET, zero, or negative) returns "−--:--".
 *
 * Examples:
 *   - position 118_000, duration 312_000 -> "−03:14"
 *   - position == duration -> "−00:00"
 *   - position beyond duration -> "−00:00"
 *   - duration C.TIME_UNSET -> "−--:--"
 */
internal fun formatRemainingLabel(positionMs: Long, durationMs: Long): String {
    if (!isScrubbable(durationMs)) return "$MINUS--:--"
    // Whole seconds of each, so the elapsed and remaining labels always add up to the total.
    val remainingSeconds = durationMs / 1000 - positionMs.coerceIn(0L, durationMs) / 1000
    return MINUS + formatClock(remainingSeconds)
}

/**
 * State for the save/favorite link on the Now Playing screen.
 *
 * - labelRes: the visible text (R.string.now_playing_save_link or now_playing_saved_link)
 * - descriptionRes: the TalkBack description (track_favorite_content_description or
 *   track_unfavorite_content_description)
 * - isSaved: true when the track is favorited, false otherwise
 */
internal data class SaveLinkSpec(
    @param:StringRes val labelRes: Int,
    @param:StringRes val descriptionRes: Int,
    val isSaved: Boolean,
)

/**
 * Returns the save link state for the Now Playing screen.
 *
 * Rules:
 *   - No track -> null (link is hidden)
 *   - Track and not favorite -> SaveLinkSpec(R.string.now_playing_save_link, ..., false)
 *   - Track and favorite -> SaveLinkSpec(R.string.now_playing_saved_link, ..., true)
 *   - Favorite flag without a track still -> null (favorite without track is meaningless)
 */
internal fun saveLinkSpec(hasTrack: Boolean, isFavorite: Boolean): SaveLinkSpec? = when {
    !hasTrack -> null
    isFavorite -> SaveLinkSpec(
        labelRes = R.string.now_playing_saved_link,
        descriptionRes = R.string.track_unfavorite_content_description,
        isSaved = true,
    )
    else -> SaveLinkSpec(
        labelRes = R.string.now_playing_save_link,
        descriptionRes = R.string.track_favorite_content_description,
        isSaved = false,
    )
}

/**
 * Whether the `eq` link (hand-off to the system equalizer panel, i16) is shown on Now Playing.
 *
 * CONTRACT STUB (i16, tests-first): the implementing subagent owns the behaviour.
 *
 * Rules:
 *   - No track -> hidden
 *   - Track and no system panel on the device -> hidden
 *   - Track and system panel available -> shown
 */
internal fun equalizerLinkVisible(hasTrack: Boolean, panelAvailable: Boolean): Boolean =
    TODO("i16: equalizerLinkVisible not implemented")

/**
 * The two glyphs drawn inside the play/pause circle on the Now Playing screen.
 */
internal enum class PlayPauseGlyph {
    /** Pause: two vertical bars */
    PauseBars,
    /** Play: a triangle pointing right */
    PlayTriangle,
}

/**
 * Returns the play/pause glyph to draw based on playback state.
 *
 * - Playing -> PauseBars (pause the track)
 * - Not playing -> PlayTriangle (start the track)
 */
internal fun playPauseGlyph(isPlaying: Boolean): PlayPauseGlyph =
    if (isPlaying) PlayPauseGlyph.PauseBars else PlayPauseGlyph.PlayTriangle
