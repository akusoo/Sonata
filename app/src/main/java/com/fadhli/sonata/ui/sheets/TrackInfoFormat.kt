package com.fadhli.sonata.ui.sheets

import com.fadhli.sonata.data.library.TrackDetails
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** The rows of the track info ledger, in display order. */
internal enum class TrackInfoField { FORMAT, BITRATE, SAMPLE_RATE, SIZE, ADDED, PATH }

internal data class TrackInfoRow(val field: TrackInfoField, val value: String)

/** [hero] is the one-line summary above the ledger (null when nothing is known); [rows] omit unknown fields. */
internal data class TrackInfoDisplay(val hero: String?, val rows: List<TrackInfoRow>)

/**
 * What the TRACK INFO sheet shows for [details]. The hero joins the codec, bitrate and sample rate that are
 * known with " · "; the ledger lists format, bitrate, sample rate, size, added and path in that order, leaving
 * out any the reader could not fill (added always shows: MediaStore always has it).
 */
internal fun buildTrackInfo(details: TrackDetails, zone: ZoneId = ZoneId.systemDefault()): TrackInfoDisplay {
    val codec = formatCodec(details.mimeType)
    val bitrate = details.bitrateBps?.let(::formatBitrate)
    val sampleRate = details.sampleRateHz?.let(::formatSampleRate)
    val size = details.sizeBytes?.let(::formatFileSize)
    val path = details.path?.takeIf { it.isNotBlank() }

    val hero = listOfNotNull(codec, bitrate, sampleRate).joinToString(" · ").takeIf { it.isNotEmpty() }
    val rows = buildList {
        codec?.let { add(TrackInfoRow(TrackInfoField.FORMAT, it)) }
        bitrate?.let { add(TrackInfoRow(TrackInfoField.BITRATE, it)) }
        sampleRate?.let { add(TrackInfoRow(TrackInfoField.SAMPLE_RATE, it)) }
        size?.let { add(TrackInfoRow(TrackInfoField.SIZE, it)) }
        add(TrackInfoRow(TrackInfoField.ADDED, formatDateAdded(details.dateAddedSeconds, zone)))
        path?.let { add(TrackInfoRow(TrackInfoField.PATH, it)) }
    }
    return TrackInfoDisplay(hero, rows)
}

/** A short codec name for a MIME type ("audio/mpeg" is "MP3"), or null for a null or blank type. */
internal fun formatCodec(mimeType: String?): String? {
    val type = mimeType?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
    return when (type) {
        "audio/mpeg" -> "MP3"
        "audio/flac", "audio/x-flac" -> "FLAC"
        "audio/mp4", "audio/mp4a-latm", "audio/aac", "audio/aacp" -> "AAC"
        "audio/ogg" -> "OGG"
        "audio/opus" -> "OPUS"
        "audio/wav", "audio/x-wav" -> "WAV"
        else -> type.substringAfter('/').uppercase()
    }
}

/** Bits per second as whole kilobits: 320000 is "320 kbps". */
internal fun formatBitrate(bitrateBps: Int): String = "${(bitrateBps + 500) / 1000} kbps"

/** Hertz as kilohertz with up to one decimal: 44100 is "44.1 kHz", 48000 is "48 kHz". */
internal fun formatSampleRate(sampleRateHz: Int): String {
    // Integer tenths of a kilohertz, so rounding never depends on float representation.
    val tenths = (sampleRateHz + 50) / 100
    return if (tenths % 10 == 0) "${tenths / 10} kHz" else "${tenths / 10}.${tenths % 10} kHz"
}

/** Bytes in binary units: under 1 KB "N B", under 1 MB whole "N KB", under 1 GB "N.N MB", else "N.NN GB". */
internal fun formatFileSize(sizeBytes: Long): String = when {
    sizeBytes < KIB -> "$sizeBytes B"
    sizeBytes < MIB -> "${sizeBytes / KIB} KB"
    sizeBytes < GIB -> String.format(Locale.US, "%.1f MB", sizeBytes.toDouble() / MIB)
    else -> String.format(Locale.US, "%.2f GB", sizeBytes.toDouble() / GIB)
}

private const val KIB = 1024L
private const val MIB = 1024L * KIB
private const val GIB = 1024L * MIB

/** Epoch seconds as an ISO date (yyyy-MM-dd) in [zone]. */
internal fun formatDateAdded(epochSeconds: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochSecond(epochSeconds).atZone(zone).toLocalDate().toString()
