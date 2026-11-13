package com.fadhli.sonata.data.online

import java.net.URLEncoder

/** Candidates requested per search (`limit`). */
const val MUSICBRAINZ_SEARCH_LIMIT = 10

private const val LUCENE_SPECIALS = "+-!(){}[]^\"~*?:\\/"

internal fun escapeLucene(raw: String): String = buildString {
    for (c in raw.trim()) {
        if (c in LUCENE_SPECIALS) append('\\')
        append(c)
    }
}

/**
 * `release:"<title>" AND artist:"<artist>"`, with the title and artist trimmed, and every Lucene special character
 * (`+ - ! ( ) { } [ ] ^ " ~ * ? : \ /`) backslash-escaped inside the phrases.
 */
fun musicBrainzReleaseQuery(albumTitle: String, albumArtist: String): String =
    "release:\"${escapeLucene(albumTitle)}\" AND artist:\"${escapeLucene(albumArtist)}\""

/** `https://musicbrainz.org/ws/2/release/?query=<url-encoded query>&fmt=json&limit=10`. Nothing else in the URL. */
fun musicBrainzReleaseSearchUrl(albumTitle: String, albumArtist: String): String {
    val query = URLEncoder.encode(musicBrainzReleaseQuery(albumTitle, albumArtist), "UTF-8")
    return "https://musicbrainz.org/ws/2/release/?query=$query&fmt=json&limit=$MUSICBRAINZ_SEARCH_LIMIT"
}

/** `https://musicbrainz.org/ws/2/release/<mbid>?fmt=json`: the lookup whose `cover-art-archive.front` says if there is front art. */
fun musicBrainzReleaseLookupUrl(releaseId: String): String =
    "https://musicbrainz.org/ws/2/release/${URLEncoder.encode(releaseId, "UTF-8")}?fmt=json"
