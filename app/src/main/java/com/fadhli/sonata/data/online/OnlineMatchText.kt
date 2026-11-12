package com.fadhli.sonata.data.online

import java.util.Locale

private val EDITION_WORDS = setOf(
    "edition", "deluxe", "remaster", "remastered", "expanded", "anniversary", "bonus", "reissue", "special",
)

/**
 * Text folding used before comparing a local album with a MusicBrainz release: lowercase (Locale.ROOT); apostrophes
 * (straight and curly) dropped; any other non letter/digit becomes a space; runs of spaces collapse; trimmed.
 */
fun normalizeMatchText(raw: String): String {
    val out = StringBuilder(raw.length)
    var pendingSpace = false
    for (ch in raw.lowercase(Locale.ROOT)) {
        when {
            ch == '\'' || ch == '’' -> Unit
            ch.isLetterOrDigit() -> {
                if (pendingSpace && out.isNotEmpty()) out.append(' ')
                pendingSpace = false
                out.append(ch)
            }
            else -> pendingSpace = true
        }
    }
    return out.toString()
}

/**
 * Strips TRAILING bracketed groups ("(...)" or "[...]") whose normalized content contains an edition word
 * (edition, deluxe, remaster, remastered, expanded, anniversary, bonus, reissue, special), repeating while the tail
 * still matches, then applies [normalizeMatchText]. A bracket in the middle, or one with no edition word such as
 * "(Live)", is kept. If stripping would leave nothing, the title is kept whole.
 */
fun normalizeAlbumTitleForMatch(raw: String): String {
    var title = raw.trim()
    while (true) {
        val open = when {
            title.endsWith(')') -> title.lastIndexOf('(')
            title.endsWith(']') -> title.lastIndexOf('[')
            else -> -1
        }
        if (open < 0) break
        val inner = normalizeMatchText(title.substring(open + 1, title.length - 1))
        if (inner.split(' ').none { it in EDITION_WORDS }) break
        val rest = title.substring(0, open).trim()
        if (normalizeMatchText(rest).isEmpty()) break
        title = rest
    }
    return normalizeMatchText(title)
}
