package com.fadhli.sonata.playback

import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import kotlin.math.pow

/** User choice for ReplayGain. Stored by name in PreferencesRepository; default TRACK. */
enum class ReplayGainMode { OFF, TRACK, ALBUM }

/** Raw ReplayGain values read from a file's tags; any field is null when the tag is missing or invalid. */
data class ReplayGainInfo(
    val trackGainDb: Float?,
    val trackPeak: Float?,
    val albumGainDb: Float?,
    val albumPeak: Float?,
)

private const val MAX_GAIN_DB = 60f

private fun parseFinite(raw: String?, stripDb: Boolean): Float? {
    if (raw == null) return null
    var text = raw.trim()
    if (stripDb && text.endsWith("db", ignoreCase = true)) text = text.dropLast(2).trim()
    if (text.isEmpty()) return null
    val value = text.replace(',', '.').toFloatOrNull() ?: return null
    return value.takeIf { it.isFinite() }
}

/**
 * Parses a ReplayGain gain tag such as "-7.53 dB", "-7.53dB", "+2.10 dB", " -7.53 ", "-7,53 dB".
 * Returns null for null/blank/garbage/NaN/infinite input and for values outside -60..+60 dB.
 */
fun parseReplayGainGainDb(raw: String?): Float? =
    parseFinite(raw, stripDb = true)?.takeIf { it in -MAX_GAIN_DB..MAX_GAIN_DB }

/**
 * Parses a ReplayGain peak tag such as "0.988525" or "1.2" (comma decimal allowed).
 * Returns null for null/blank/garbage/NaN/infinite input and for values <= 0.
 */
fun parseReplayGainPeak(raw: String?): Float? =
    parseFinite(raw, stripDb = false)?.takeIf { it > 0f }

/**
 * Linear volume factor for [info] under [mode]: applies the choice (TRACK/ALBUM with fallback to the
 * other), 10^(gainDb/20), then the clipping guard (min with 1/peak when a peak is known, min with 1.0
 * when not). Returns exactly 1.0f for OFF or when no gain tag applies.
 */
fun replayGainFactor(info: ReplayGainInfo, mode: ReplayGainMode): Float {
    val useTrackFirst = when (mode) {
        ReplayGainMode.OFF -> return 1.0f
        ReplayGainMode.TRACK -> true
        ReplayGainMode.ALBUM -> false
    }
    val trackGain = info.trackGainDb
    val albumGain = info.albumGainDb
    val gainDb: Float
    val peak: Float?
    if (useTrackFirst) {
        if (trackGain != null) { gainDb = trackGain; peak = info.trackPeak }
        else if (albumGain != null) { gainDb = albumGain; peak = info.albumPeak }
        else return 1.0f
    } else {
        if (albumGain != null) { gainDb = albumGain; peak = info.albumPeak }
        else if (trackGain != null) { gainDb = trackGain; peak = info.trackPeak }
        else return 1.0f
    }
    val factor = 10.0.pow(gainDb / 20.0).toFloat()
    // Clipping guard: never push the known peak past full scale; without a peak, no positive boost.
    val limit = if (peak != null) 1f / peak else 1f
    return minOf(factor, limit)
}

/**
 * Reads ReplayGain tags from Media3 metadata entries: ID3v2 `TextInformationFrame` with id "TXXX"
 * (key = description, value = first of values) and `VorbisComment` (FLAC/Ogg/Opus). Keys are matched
 * case-insensitively against REPLAYGAIN_TRACK_GAIN / _TRACK_PEAK / _ALBUM_GAIN / _ALBUM_PEAK.
 *
 * TODO(i49): MP4/M4A iTunes freeform atoms (MdtaMetadataEntry) and Opus R128_TRACK_GAIN / header
 * output gain are not read yet.
 */
@androidx.annotation.OptIn(UnstableApi::class)
fun replayGainInfoFrom(metadata: List<Metadata>): ReplayGainInfo {
    var trackGain: Float? = null
    var trackPeak: Float? = null
    var albumGain: Float? = null
    var albumPeak: Float? = null

    fun accept(key: String?, value: String?) {
        when (key?.uppercase()) {
            "REPLAYGAIN_TRACK_GAIN" -> parseReplayGainGainDb(value)?.let { trackGain = it }
            "REPLAYGAIN_TRACK_PEAK" -> parseReplayGainPeak(value)?.let { trackPeak = it }
            "REPLAYGAIN_ALBUM_GAIN" -> parseReplayGainGainDb(value)?.let { albumGain = it }
            "REPLAYGAIN_ALBUM_PEAK" -> parseReplayGainPeak(value)?.let { albumPeak = it }
        }
    }

    for (block in metadata) {
        for (i in 0 until block.length()) {
            when (val entry = block.get(i)) {
                is TextInformationFrame ->
                    if (entry.id == "TXXX") accept(entry.description, entry.values.firstOrNull())
                is VorbisComment -> accept(entry.key, entry.value)
                else -> Unit
            }
        }
    }
    return ReplayGainInfo(trackGain, trackPeak, albumGain, albumPeak)
}
