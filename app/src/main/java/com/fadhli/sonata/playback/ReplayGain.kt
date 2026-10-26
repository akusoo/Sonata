package com.fadhli.sonata.playback

import androidx.media3.common.Metadata

// i49-a CONTRACT STUBS. The signatures below are the contract the tests in
// app/src/test/.../playback/ReplayGain*Test.kt and PreferencesRepositoryTest
// are written against. Bodies throw NotImplementedError until the
// implementation lands; the implementer may change bodies (and private
// helpers) freely, but keep these public names and signatures.

/** User choice for ReplayGain. Stored by name in PreferencesRepository; default TRACK. */
enum class ReplayGainMode { OFF, TRACK, ALBUM }

/** Raw ReplayGain values read from a file's tags; any field is null when the tag is missing or invalid. */
data class ReplayGainInfo(
    val trackGainDb: Float?,
    val trackPeak: Float?,
    val albumGainDb: Float?,
    val albumPeak: Float?,
)

/**
 * Parses a ReplayGain gain tag such as "-7.53 dB", "-7.53dB", "+2.10 dB", " -7.53 ", "-7,53 dB".
 * Returns null for null/blank/garbage/NaN/infinite input and for values outside -60..+60 dB.
 */
fun parseReplayGainGainDb(raw: String?): Float? = throw NotImplementedError("i49-a contract stub")

/**
 * Parses a ReplayGain peak tag such as "0.988525" or "1.2" (comma decimal allowed).
 * Returns null for null/blank/garbage/NaN/infinite input and for values <= 0.
 */
fun parseReplayGainPeak(raw: String?): Float? = throw NotImplementedError("i49-a contract stub")

/**
 * Linear volume factor for [info] under [mode]: applies the choice (TRACK/ALBUM with fallback to the
 * other), 10^(gainDb/20), then the clipping guard (min with 1/peak when a peak is known, min with 1.0
 * when not). Returns exactly 1.0f for OFF or when no gain tag applies.
 */
fun replayGainFactor(info: ReplayGainInfo, mode: ReplayGainMode): Float =
    throw NotImplementedError("i49-a contract stub")

/**
 * Reads ReplayGain tags from Media3 metadata entries: ID3v2 `TextInformationFrame` with id "TXXX"
 * (key = description, value = first of values) and `VorbisComment` (FLAC/Ogg/Opus). Keys are matched
 * case-insensitively against REPLAYGAIN_TRACK_GAIN / _TRACK_PEAK / _ALBUM_GAIN / _ALBUM_PEAK.
 */
fun replayGainInfoFrom(metadata: List<Metadata>): ReplayGainInfo =
    throw NotImplementedError("i49-a contract stub")
