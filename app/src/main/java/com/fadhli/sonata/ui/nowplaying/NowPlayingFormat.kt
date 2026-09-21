package com.fadhli.sonata.ui.nowplaying

import androidx.annotation.StringRes
import com.fadhli.sonata.R

/**
 * Formats elapsed time labels for the Now Playing screen's scrub line.
 *
 * Returns a zero-padded time string with seconds floored (not rounded).
 * Under an hour: "MM:SS" (e.g. "01:58", "00:00").
 * An hour or more: "H:MM:SS" with unpadded hour (e.g. "1:05:09").
 *
 * Negative positions clamp to "00:00".
 */
internal fun formatElapsedLabel(positionMs: Long): String = TODO("not implemented")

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
internal fun formatRemainingLabel(positionMs: Long, durationMs: Long): String =
    TODO("not implemented")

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
internal fun saveLinkSpec(hasTrack: Boolean, isFavorite: Boolean): SaveLinkSpec? =
    TODO("not implemented")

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
internal fun playPauseGlyph(isPlaying: Boolean): PlayPauseGlyph = TODO("not implemented")
