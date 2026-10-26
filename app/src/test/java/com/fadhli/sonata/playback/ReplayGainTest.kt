package com.fadhli.sonata.playback

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * i49-a PART 1: ReplayGain tag parsing, the TRACK/ALBUM choice, and the linear factor with its clipping
 * guard. Pure functions, no Android, no Media3 objects.
 *
 * Expected factors are 10^(dB/20) rounded: -6.02 dB is ~0.5, +3 dB is ~1.41254, -3 dB is ~0.70795,
 * -1 dB is ~0.89125. Tolerance is 1e-3 because the spec only asks for "~" values.
 */
class ReplayGainTest {

    // ---- Gain tag parser -------------------------------------------------------------------------

    @Test
    fun `gain parses dB suffix with a space`() {
        assertThat(parseReplayGainGainDb("-7.53 dB")).isEqualTo(-7.53f)
    }

    @Test
    fun `gain parses dB suffix without a space`() {
        assertThat(parseReplayGainGainDb("-7.53dB")).isEqualTo(-7.53f)
    }

    @Test
    fun `gain parses an explicit plus sign`() {
        assertThat(parseReplayGainGainDb("+2.10 dB")).isEqualTo(2.10f)
    }

    @Test
    fun `gain ignores surrounding whitespace`() {
        assertThat(parseReplayGainGainDb(" -7.53 ")).isEqualTo(-7.53f)
    }

    @Test
    fun `gain accepts a comma as the decimal separator`() {
        assertThat(parseReplayGainGainDb("-7,53 dB")).isEqualTo(-7.53f)
    }

    @Test
    fun `gain accepts an uppercase or lowercase dB suffix`() {
        assertThat(parseReplayGainGainDb("-7.53 DB")).isEqualTo(-7.53f)
        assertThat(parseReplayGainGainDb("-7.53 db")).isEqualTo(-7.53f)
    }

    @Test
    fun `gain accepts a bare number without the dB suffix`() {
        assertThat(parseReplayGainGainDb("-7.53")).isEqualTo(-7.53f)
    }

    @Test
    fun `gain returns null for null, empty and blank input`() {
        assertThat(parseReplayGainGainDb(null)).isNull()
        assertThat(parseReplayGainGainDb("")).isNull()
        assertThat(parseReplayGainGainDb("   ")).isNull()
    }

    @Test
    fun `gain returns null for non-numeric garbage`() {
        assertThat(parseReplayGainGainDb("abc")).isNull()
        assertThat(parseReplayGainGainDb("dB")).isNull()
        assertThat(parseReplayGainGainDb("1.2.3")).isNull()
        assertThat(parseReplayGainGainDb("--7")).isNull()
    }

    @Test
    fun `gain returns null for NaN and infinity`() {
        assertThat(parseReplayGainGainDb("NaN")).isNull()
        assertThat(parseReplayGainGainDb("Infinity")).isNull()
        assertThat(parseReplayGainGainDb("-Infinity")).isNull()
    }

    @Test
    fun `gain accepts exactly -60 and +60 dB`() {
        assertThat(parseReplayGainGainDb("-60 dB")).isEqualTo(-60f)
        assertThat(parseReplayGainGainDb("60 dB")).isEqualTo(60f)
    }

    @Test
    fun `gain returns null outside -60 to +60 dB`() {
        assertThat(parseReplayGainGainDb("-60.01 dB")).isNull()
        assertThat(parseReplayGainGainDb("+60.5 dB")).isNull()
        assertThat(parseReplayGainGainDb("-120 dB")).isNull()
        assertThat(parseReplayGainGainDb("1000 dB")).isNull()
    }

    // ---- Peak tag parser -------------------------------------------------------------------------

    @Test
    fun `peak parses a six-digit fraction`() {
        assertThat(parseReplayGainPeak("0.988525")).isEqualTo(0.988525f)
    }

    @Test
    fun `peak parses a value above one`() {
        assertThat(parseReplayGainPeak("1.2")).isEqualTo(1.2f)
    }

    @Test
    fun `peak accepts a comma as the decimal separator`() {
        assertThat(parseReplayGainPeak("0,988525")).isEqualTo(0.988525f)
    }

    @Test
    fun `peak returns null for zero and negative values`() {
        assertThat(parseReplayGainPeak("0")).isNull()
        assertThat(parseReplayGainPeak("0.0")).isNull()
        assertThat(parseReplayGainPeak("-0.5")).isNull()
    }

    @Test
    fun `peak returns null for null, blank and garbage`() {
        assertThat(parseReplayGainPeak(null)).isNull()
        assertThat(parseReplayGainPeak("")).isNull()
        assertThat(parseReplayGainPeak("   ")).isNull()
        assertThat(parseReplayGainPeak("loud")).isNull()
    }

    @Test
    fun `peak returns null for NaN and infinity`() {
        assertThat(parseReplayGainPeak("NaN")).isNull()
        assertThat(parseReplayGainPeak("Infinity")).isNull()
    }

    // ---- Choice: TRACK / ALBUM / OFF with fallback -----------------------------------------------

    @Test
    fun `OFF returns exactly 1 even when tags are present`() {
        val info = info(trackGainDb = -6.02f, trackPeak = 0.5f, albumGainDb = -3f, albumPeak = 0.5f)

        assertThat(replayGainFactor(info, ReplayGainMode.OFF)).isEqualTo(1.0f)
    }

    @Test
    fun `TRACK uses the track gain and peak, not the album values`() {
        val info = info(trackGainDb = -6.02f, trackPeak = 0.9f, albumGainDb = -1f, albumPeak = 0.9f)

        assertFactor(replayGainFactor(info, ReplayGainMode.TRACK), 0.5f)
    }

    @Test
    fun `TRACK falls back to album gain and peak when the track gain is missing`() {
        // +3 dB with album peak 0.9 -> capped at 1/0.9. Without the album peak it would be ~1.41254.
        val info = info(albumGainDb = 3f, albumPeak = 0.9f)

        assertFactor(replayGainFactor(info, ReplayGainMode.TRACK), 1f / 0.9f)
    }

    @Test
    fun `ALBUM uses the album gain and peak, not the track values`() {
        val info = info(trackGainDb = -6.02f, trackPeak = 0.5f, albumGainDb = 3f, albumPeak = 0.9f)

        assertFactor(replayGainFactor(info, ReplayGainMode.ALBUM), 1f / 0.9f)
    }

    @Test
    fun `ALBUM falls back to track gain and peak when the album gain is missing`() {
        val info = info(trackGainDb = 3f, trackPeak = 0.9f)

        assertFactor(replayGainFactor(info, ReplayGainMode.ALBUM), 1f / 0.9f)
    }

    @Test
    fun `TRACK and ALBUM return exactly 1 when no gain tag exists at all`() {
        val none = info()

        assertThat(replayGainFactor(none, ReplayGainMode.TRACK)).isEqualTo(1.0f)
        assertThat(replayGainFactor(none, ReplayGainMode.ALBUM)).isEqualTo(1.0f)
    }

    @Test
    fun `TRACK and ALBUM return exactly 1 when only peak tags exist`() {
        // A peak with no gain is not a gain: nothing to apply.
        val peaksOnly = info(trackPeak = 0.5f, albumPeak = 0.5f)

        assertThat(replayGainFactor(peaksOnly, ReplayGainMode.TRACK)).isEqualTo(1.0f)
        assertThat(replayGainFactor(peaksOnly, ReplayGainMode.ALBUM)).isEqualTo(1.0f)
    }

    // ---- Linear factor and clipping guard --------------------------------------------------------

    @Test
    fun `negative gain without a peak applies in full`() {
        val info = info(trackGainDb = -6.02f)

        assertFactor(replayGainFactor(info, ReplayGainMode.TRACK), 0.5f)
    }

    @Test
    fun `positive gain without a peak is not boosted`() {
        val info = info(trackGainDb = 3f)

        assertThat(replayGainFactor(info, ReplayGainMode.TRACK)).isEqualTo(1.0f)
    }

    @Test
    fun `positive gain is capped at 1 divided by the peak`() {
        // 10^(3/20) ~ 1.41254 would clip a 0.9 peak; the guard limits it to 1/0.9.
        val info = info(trackGainDb = 3f, trackPeak = 0.9f)

        assertFactor(replayGainFactor(info, ReplayGainMode.TRACK), 1f / 0.9f)
    }

    @Test
    fun `positive gain applies in full when the peak leaves enough headroom`() {
        // 10^(3/20) ~ 1.41254; 1/0.5 = 2.0 is looser, so the gain itself is the limit.
        val info = info(trackGainDb = 3f, trackPeak = 0.5f)

        assertFactor(replayGainFactor(info, ReplayGainMode.TRACK), 1.41254f)
    }

    @Test
    fun `positive gain with a peak of exactly 1 gets no boost`() {
        val info = info(trackGainDb = 3f, trackPeak = 1f)

        assertFactor(replayGainFactor(info, ReplayGainMode.TRACK), 1f)
    }

    @Test
    fun `zero dB gain gives exactly 1`() {
        val info = info(trackGainDb = 0f, trackPeak = 0.8f)

        assertThat(replayGainFactor(info, ReplayGainMode.TRACK)).isEqualTo(1.0f)
    }

    @Test
    fun `negative gain with a peak above one still applies the gain`() {
        // Gain 10^(-3/20) ~ 0.70795 is tighter than 1/1.2 ~ 0.8333, so the gain wins.
        val info = info(trackGainDb = -3f, trackPeak = 1.2f)

        assertFactor(replayGainFactor(info, ReplayGainMode.TRACK), 0.70795f)
    }

    @Test
    fun `negative gain is limited by 1 divided by the peak when the peak is tighter`() {
        // Gain 10^(-1/20) ~ 0.89125 is looser than 1/1.2 ~ 0.8333, so the peak guard wins.
        val info = info(trackGainDb = -1f, trackPeak = 1.2f)

        assertFactor(replayGainFactor(info, ReplayGainMode.TRACK), 1f / 1.2f)
    }

    // ---- helpers ---------------------------------------------------------------------------------

    private fun info(
        trackGainDb: Float? = null,
        trackPeak: Float? = null,
        albumGainDb: Float? = null,
        albumPeak: Float? = null,
    ) = ReplayGainInfo(
        trackGainDb = trackGainDb,
        trackPeak = trackPeak,
        albumGainDb = albumGainDb,
        albumPeak = albumPeak,
    )

    private fun assertFactor(actual: Float, expected: Float) {
        assertThat(actual).isWithin(1e-3f).of(expected)
    }
}
