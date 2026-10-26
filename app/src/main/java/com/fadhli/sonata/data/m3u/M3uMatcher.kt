package com.fadhli.sonata.data.m3u

import com.fadhli.sonata.data.model.Track

/**
 * Result of matching M3U entries against the library (i55-a). CONTRACT ONLY.
 *
 * @property matched resolved tracks in file order, duplicates removed (first occurrence kept).
 * @property notFound the original path line of each entry that resolved to no track.
 * @property duplicates number of entries that resolved to a track already matched earlier in the file.
 */
data class M3uMatchResult(
    val matched: List<Track>,
    val notFound: List<String>,
    val duplicates: Int,
)

/** Matches parsed entries against a library list (i55-a). STUB: contract only, not implemented. */
object M3uMatcher {

    fun match(entries: List<M3uEntry>, library: List<Track>): M3uMatchResult =
        TODO("i55-a: M3uMatcher.match not implemented yet")
}
