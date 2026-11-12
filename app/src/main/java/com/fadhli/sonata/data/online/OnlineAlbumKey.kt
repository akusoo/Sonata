package com.fadhli.sonata.data.online

/** Separates title and artist in a key; a control character, so no title or artist can contain it. */
private const val KEY_SEPARATOR = '\u001F'

private val WHITESPACE = Regex("\\s+")

/**
 * One key per album: the library's title and primary artist, lowercased, trimmed and whitespace-collapsed, joined by
 * [KEY_SEPARATOR]. Not the MediaStore album id (it can change on rescan). Punctuation is kept; matching folds it later.
 *
 * Returns null (never queried) for a blank or `Unknown`/`<unknown>` title and for a missing, blank or unknown artist.
 */
fun onlineAlbumKey(albumTitle: String?, albumArtist: String?): String? {
    val title = cleanKeyPart(albumTitle) ?: return null
    val artist = cleanKeyPart(albumArtist) ?: return null
    return title + KEY_SEPARATOR + artist
}

private fun cleanKeyPart(raw: String?): String? {
    val cleaned = raw?.replace(KEY_SEPARATOR, ' ')?.trim()?.replace(WHITESPACE, " ")?.lowercase().orEmpty()
    if (cleaned.isEmpty() || cleaned == "unknown" || cleaned == "<unknown>") return null
    return cleaned
}
