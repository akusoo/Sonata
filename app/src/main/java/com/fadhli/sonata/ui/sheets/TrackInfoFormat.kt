package com.fadhli.sonata.ui.sheets

import com.fadhli.sonata.data.library.TrackDetails
import java.time.ZoneId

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
internal fun buildTrackInfo(details: TrackDetails, zone: ZoneId = ZoneId.systemDefault()): TrackInfoDisplay =
    TODO("3c-3: not implemented yet")

/** A short codec name for a MIME type ("audio/mpeg" is "MP3"), or null for a null or blank type. */
internal fun formatCodec(mimeType: String?): String? = TODO("3c-3: not implemented yet")

/** Bits per second as whole kilobits: 320000 is "320 kbps". */
internal fun formatBitrate(bitrateBps: Int): String = TODO("3c-3: not implemented yet")

/** Hertz as kilohertz with up to one decimal: 44100 is "44.1 kHz", 48000 is "48 kHz". */
internal fun formatSampleRate(sampleRateHz: Int): String = TODO("3c-3: not implemented yet")

/** Bytes in binary units: under 1 KB "N B", under 1 MB whole "N KB", under 1 GB "N.N MB", else "N.NN GB". */
internal fun formatFileSize(sizeBytes: Long): String = TODO("3c-3: not implemented yet")

/** Epoch seconds as an ISO date (yyyy-MM-dd) in [zone]. */
internal fun formatDateAdded(epochSeconds: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    TODO("3c-3: not implemented yet")
