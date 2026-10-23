package com.fadhli.sonata.data.library

import com.fadhli.sonata.data.model.Track

// 3c-14 CONTRACT STUBS. Every body throws until the implementer replaces it.
// Signatures are the contract the tests in app/src/test pin down; the
// implementer may adjust the internals freely as long as those tests hold.

/**
 * Splits a raw artist tag into the individual artists it credits, in order of
 * first appearance: separators `&`, `,`, `;`, `/`, standalone `x`/`×`,
 * `feat.`/`feat`/`ft.`/`ft`/`featuring` (and their parenthesised forms).
 * Trims, drops empties, de-duplicates case-insensitively keeping the first
 * spelling. Blank or separator-only input yields `listOf(UNKNOWN_TAG)`.
 */
internal fun splitArtists(raw: String): List<String> =
    throw NotImplementedError("3c-14 stub: splitArtists")

/**
 * Stable synthetic artist id for [name]: a pure function of the normalized
 * (trimmed, lowercased) name, so it is the same across launches and process
 * deaths. Replaces MediaStore's `ARTIST_ID` as artist identity.
 */
internal fun syntheticArtistId(name: String): Long =
    throw NotImplementedError("3c-14 stub: syntheticArtistId")

/**
 * Synthetic id of the first artist [track] credits (the "go to artist" target
 * from a track with several artists).
 */
internal fun primaryArtistId(track: Track): Long =
    throw NotImplementedError("3c-14 stub: primaryArtistId")
