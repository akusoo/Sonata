package com.fadhli.sonata.ui.nowplaying

import androidx.media3.common.C
import com.fadhli.sonata.R
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Tests the pure formatting logic for the Now Playing screen: elapsed time label,
 * remaining time label with the minus sign (U+2212), save link state, and the
 * play/pause glyph choice. These functions drive the UI without touching
 * Compose or ViewModels.
 */
class NowPlayingFormatTest {

    // --- formatElapsedLabel --------------------------------------------------

    @Test
    fun `elapsed label for zero position is zero-zero`() {
        assertThat(formatElapsedLabel(0L)).isEqualTo("00:00")
    }

    @Test
    fun `elapsed label floors seconds at exact boundaries`() {
        assertThat(formatElapsedLabel(59_999L)).isEqualTo("00:59")
        assertThat(formatElapsedLabel(60_000L)).isEqualTo("01:00")
    }

    @Test
    fun `elapsed label floors seconds in the middle of a second`() {
        assertThat(formatElapsedLabel(118_000L)).isEqualTo("01:58")
        assertThat(formatElapsedLabel(118_500L)).isEqualTo("01:58")
        assertThat(formatElapsedLabel(118_999L)).isEqualTo("01:58")
    }

    @Test
    fun `elapsed label is zero-padded for under an hour`() {
        assertThat(formatElapsedLabel(1_000L)).isEqualTo("00:01")
        assertThat(formatElapsedLabel(61_000L)).isEqualTo("01:01")
        assertThat(formatElapsedLabel(599_999L)).isEqualTo("09:59")
    }

    @Test
    fun `elapsed label uses hours format for an hour or more`() {
        assertThat(formatElapsedLabel(3_600_000L)).isEqualTo("1:00:00")
        assertThat(formatElapsedLabel(3_909_000L)).isEqualTo("1:05:09")
        assertThat(formatElapsedLabel(7_200_000L)).isEqualTo("2:00:00")
    }

    @Test
    fun `elapsed label hour is unpadded`() {
        assertThat(formatElapsedLabel(3_600_000L)).startsWith("1:")
        assertThat(formatElapsedLabel(3_661_000L)).startsWith("1:")
    }

    @Test
    fun `elapsed label negative position clamps to zero-zero`() {
        assertThat(formatElapsedLabel(-1L)).isEqualTo("00:00")
        assertThat(formatElapsedLabel(-999_999L)).isEqualTo("00:00")
    }

    @Test
    fun `elapsed label uses locale US digits`() {
        // Exact test: if any formatting locale's digits were used, this would fail.
        // A simple check: the result contains ASCII digits, not other digit forms.
        val result = formatElapsedLabel(123_456L)
        assertThat(result).matches("\\d+:\\d+(?::\\d+)?")
    }

    // --- formatRemainingLabel ------------------------------------------------

    @Test
    fun `remaining label is zero when position equals duration`() {
        assertThat(formatRemainingLabel(positionMs = 100_000L, durationMs = 100_000L))
            .isEqualTo("−00:00")
    }

    @Test
    fun `remaining label has leading minus sign U+2212 not hyphen`() {
        val label = formatRemainingLabel(positionMs = 10_000L, durationMs = 100_000L)
        assertThat(label).startsWith("−")
        // Verify it is exactly U+2212
        assertThat(label[0]).isEqualTo('−')
    }

    @Test
    fun `remaining label floors seconds`() {
        // position 118_000, duration 312_000: remaining = 312 - 118 = 194 s = 3:14
        assertThat(formatRemainingLabel(positionMs = 118_000L, durationMs = 312_000L))
            .isEqualTo("−03:14")
        // position 118_500, duration 312_000: floor(312_000/1000) - floor(118_500/1000) = 312 - 118 = 194 s
        assertThat(formatRemainingLabel(positionMs = 118_500L, durationMs = 312_000L))
            .isEqualTo("−03:14")
        // position 118_999, duration 312_000: floor(312_000/1000) - floor(118_999/1000) = 312 - 118 = 194 s
        assertThat(formatRemainingLabel(positionMs = 118_999L, durationMs = 312_000L))
            .isEqualTo("−03:14")
    }

    @Test
    fun `remaining label position is clamped into 0 to duration`() {
        // Position beyond duration clamps to duration, so remaining is 0
        assertThat(formatRemainingLabel(positionMs = 312_001L, durationMs = 312_000L))
            .isEqualTo("−00:00")
        // Negative position clamps to 0
        assertThat(formatRemainingLabel(positionMs = -1_000L, durationMs = 100_000L))
            .isEqualTo("−01:40")
    }

    @Test
    fun `remaining label is zero-padded for under an hour remaining`() {
        assertThat(formatRemainingLabel(positionMs = 0L, durationMs = 1_000L))
            .isEqualTo("−00:01")
        assertThat(formatRemainingLabel(positionMs = 0L, durationMs = 61_000L))
            .isEqualTo("−01:01")
    }

    @Test
    fun `remaining label uses hours format for an hour or more remaining`() {
        assertThat(formatRemainingLabel(positionMs = 0L, durationMs = 3_600_000L))
            .isEqualTo("−1:00:00")
        assertThat(formatRemainingLabel(positionMs = 0L, durationMs = 3_909_000L))
            .isEqualTo("−1:05:09")
    }

    @Test
    fun `remaining label unknown duration returns minus sign plus dashes`() {
        assertThat(formatRemainingLabel(positionMs = 0L, durationMs = C.TIME_UNSET))
            .isEqualTo("−--:--")
        assertThat(formatRemainingLabel(positionMs = 100_000L, durationMs = C.TIME_UNSET))
            .isEqualTo("−--:--")
    }

    @Test
    fun `remaining label zero or negative duration returns minus sign plus dashes`() {
        assertThat(formatRemainingLabel(positionMs = 0L, durationMs = 0L))
            .isEqualTo("−--:--")
        assertThat(formatRemainingLabel(positionMs = 100_000L, durationMs = -1_000L))
            .isEqualTo("−--:--")
    }

    @Test
    fun `elapsed and remaining sum to duration for a few positions`() {
        // Helper to extract the numeric part from the labels for summing
        fun labelToSeconds(label: String): Long {
            val trimmed = label.trimStart('−', '-')
            val parts = trimmed.split(":")
            return when (parts.size) {
                2 -> (parts[0].toLong() * 60) + parts[1].toLong()
                3 -> (parts[0].toLong() * 3600) + (parts[1].toLong() * 60) + parts[2].toLong()
                else -> 0L
            }
        }

        val duration = 600_000L // 10 minutes
        for (position in listOf(0L, 100_000L, 300_000L, 599_999L)) {
            val elapsedLabel = formatElapsedLabel(position)
            val remainingLabel = formatRemainingLabel(position, duration)
            val elapsedSec = labelToSeconds(elapsedLabel)
            val remainingSec = labelToSeconds(remainingLabel)
            assertThat(elapsedSec + remainingSec).isEqualTo(duration / 1000)
        }
    }

    // --- saveLinkSpec --------------------------------------------------------

    @Test
    fun `save link spec is null when there is no track`() {
        assertThat(saveLinkSpec(hasTrack = false, isFavorite = false)).isNull()
        assertThat(saveLinkSpec(hasTrack = false, isFavorite = true)).isNull()
    }

    @Test
    fun `save link spec for unfavorited track requests save`() {
        val spec = saveLinkSpec(hasTrack = true, isFavorite = false)
        assertThat(spec).isNotNull()
        assertThat(spec?.isSaved).isFalse()
        assertThat(spec?.labelRes).isEqualTo(R.string.now_playing_save_link)
        assertThat(spec?.descriptionRes).isEqualTo(R.string.track_favorite_content_description)
    }

    @Test
    fun `save link spec for favorited track shows saved state`() {
        val spec = saveLinkSpec(hasTrack = true, isFavorite = true)
        assertThat(spec).isNotNull()
        assertThat(spec?.isSaved).isTrue()
        assertThat(spec?.labelRes).isEqualTo(R.string.now_playing_saved_link)
        assertThat(spec?.descriptionRes).isEqualTo(R.string.track_unfavorite_content_description)
    }

    // --- equalizerLinkVisible (i16) -------------------------------------------

    @Test
    fun `equalizer link is hidden when there is no track even if a system panel exists`() {
        assertThat(equalizerLinkVisible(hasTrack = false, panelAvailable = true)).isFalse()
    }

    @Test
    fun `equalizer link is hidden when there is no track and no system panel`() {
        assertThat(equalizerLinkVisible(hasTrack = false, panelAvailable = false)).isFalse()
    }

    @Test
    fun `equalizer link is hidden with a track but no system panel`() {
        assertThat(equalizerLinkVisible(hasTrack = true, panelAvailable = false)).isFalse()
    }

    @Test
    fun `equalizer link is shown with a track and a system panel`() {
        assertThat(equalizerLinkVisible(hasTrack = true, panelAvailable = true)).isTrue()
    }

    // --- playPauseGlyph ------------------------------------------------------

    @Test
    fun `play pause glyph is pause bars when playing`() {
        assertThat(playPauseGlyph(isPlaying = true)).isEqualTo(PlayPauseGlyph.PauseBars)
    }

    @Test
    fun `play pause glyph is play triangle when not playing`() {
        assertThat(playPauseGlyph(isPlaying = false)).isEqualTo(PlayPauseGlyph.PlayTriangle)
    }
}
