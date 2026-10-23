package com.fadhli.sonata.data.library

import com.fadhli.sonata.data.model.Track
import java.util.Locale

/*
 * Artist identity (3c-14). Artists are derived from the track list, and an artist is a NAME, not a
 * MediaStore ARTIST_ID: MediaStore gives every distinct tag string its own id, which made
 * "A & B" a fake third artist. A tag is split into the real artists it credits, and each name gets a
 * stable synthetic id.
 */

/** Symbol separators; they split even without surrounding spaces ("Alpha&Beta"). Parentheses are boundaries too. */
private val SYMBOL_SEPARATORS = Regex("[&,;/×()]")

/** Word separators `feat.`/`feat`/`ft.`/`ft`/`featuring`, only as a whole whitespace-delimited word. */
private val FEATURE_MARKER = Regex("(?i)(?<![^\\s])(?:feat\\.?|ft\\.?|featuring)(?![^\\s])")

/** `x` only when surrounded by whitespace inside a segment, so "Xavier" and a leading "X Ambassadors" stay whole. */
private val STANDALONE_X = Regex("\\s+[xX]\\s+")

/**
 * Splits a raw artist tag into the individual artists it credits, in order of
 * first appearance: separators `&`, `,`, `;`, `/`, standalone `x`/`×`,
 * `feat.`/`feat`/`ft.`/`ft`/`featuring` (and their parenthesised forms).
 * `with` is deliberately NOT a separator (it occurs inside real names/titles
 * such as "Tony Bennett with Lady Gaga" more often than it is safe to split).
 * Trims, drops empties, de-duplicates case-insensitively keeping the first
 * spelling. Blank or separator-only input yields `listOf(UNKNOWN_TAG)`.
 */
internal fun splitArtists(raw: String): List<String> {
    val seen = HashSet<String>()
    val result = ArrayList<String>(2)
    for (segment in raw.split(SYMBOL_SEPARATORS)) {
        for (markerPart in segment.split(FEATURE_MARKER)) {
            for (part in markerPart.split(STANDALONE_X)) {
                val name = part.trim()
                if (name.isNotEmpty() && seen.add(name.lowercase(Locale.ROOT))) result.add(name)
            }
        }
    }
    return if (result.isEmpty()) listOf(UNKNOWN_TAG) else result
}

private const val FNV_OFFSET_BASIS = -3750763034362895579L // 0xcbf29ce484222325
private const val FNV_PRIME = 1099511628211L // 0x100000001b3

/**
 * Stable synthetic artist id for [name]: a pure function of the normalized
 * (trimmed, lowercased) name, so it is the same across launches and process
 * deaths (navigation routes and the saved back stack carry it). Replaces
 * MediaStore's `ARTIST_ID` as artist identity.
 *
 * Scheme: 64-bit FNV-1a over the UTF-8 bytes of `name.trim().lowercase(ROOT)`.
 * Collision risk accepted: with a personal library of a few thousand artists the
 * birthday probability of any two distinct names colliding is around n^2 / 2^65
 * (about 1e-12 for 5,000 artists). A collision would merge two artists' pages;
 * there is no detection. The id is a plain Long and may be negative or zero.
 */
internal fun syntheticArtistId(name: String): Long {
    var hash = FNV_OFFSET_BASIS
    for (byte in name.trim().lowercase(Locale.ROOT).toByteArray(Charsets.UTF_8)) {
        hash = (hash xor (byte.toLong() and 0xff)) * FNV_PRIME
    }
    return hash
}

/**
 * Synthetic id of the first artist [track] credits (the "go to artist" target
 * from a track with several artists).
 */
internal fun primaryArtistId(track: Track): Long = syntheticArtistId(track.artists.first())
