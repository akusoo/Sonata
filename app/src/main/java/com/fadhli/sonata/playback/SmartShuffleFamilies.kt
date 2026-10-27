package com.fadhli.sonata.playback

import java.util.Locale

/**
 * Coarse genre families for weighted smart shuffle (i67-a). The declaration order below is the match order of the
 * keyword table in [familyOf]: families are checked one by one and the first family with a matching keyword wins,
 * so "synthpop" (POP before ELECTRONIC) and "j-rock" (ROCK before POP) land deterministically. OTHER is never
 * matched by keyword: it is what a genre becomes when nothing matches, and it relates only to the identical name.
 */
internal enum class SmartShuffleFamily {
    ROCK,
    POP,
    HIPHOP_RNB,
    ELECTRONIC,
    JAZZ_BLUES,
    CLASSICAL_SOUNDTRACK,
    FOLK_ACOUSTIC,
    OTHER,
}

/**
 * The keyword table, in match order. A keyword matches when the lowercased genre CONTAINS it (so "alternative rock"
 * hits "rock" and "synthpop" hits "pop"), except the keywords in [WORD_ONLY_KEYWORDS], which must equal a whole
 * token of the genre. Entries marked "synonym" are additions to the PM's starting list (spaced or spelled-out
 * variants of listed keywords).
 */
private val FAMILY_KEYWORDS: List<Pair<SmartShuffleFamily, List<String>>> = listOf(
    SmartShuffleFamily.ROCK to listOf(
        "rock", "metal", "punk", "alternative", "grunge", "indie", "emo", "hardcore", "shoegaze", "post-rock",
        "post rock", // synonym
    ),
    SmartShuffleFamily.POP to listOf(
        "pop", "k-pop", "kpop", "j-pop", "jpop", "c-pop", "mandopop", "dance-pop", "idol", "dangdut",
        "k pop", "j pop", "c pop", // synonyms
    ),
    SmartShuffleFamily.HIPHOP_RNB to listOf(
        "hip hop", "hip-hop", "hiphop", "rap", "trap", "r&b", "rnb", "soul", "funk",
        "r & b", "rhythm and blues", // synonyms
    ),
    SmartShuffleFamily.ELECTRONIC to listOf(
        "electronic", "electronica", "edm", "house", "techno", "trance", "dubstep", "drum and bass", "dnb", "synth",
        "ambient", "lo-fi", "lofi",
        "drum & bass", "drum n bass", "lo fi", // synonyms
    ),
    SmartShuffleFamily.JAZZ_BLUES to listOf("jazz", "blues", "swing", "bossa nova"),
    SmartShuffleFamily.CLASSICAL_SOUNDTRACK to listOf(
        "classical", "soundtrack", "score", "ost", "orchestral", "opera", "anime", "game",
    ),
    SmartShuffleFamily.FOLK_ACOUSTIC to listOf(
        "folk", "acoustic", "singer-songwriter", "country", "keroncong",
        "singer songwriter", // synonym
    ),
)

/** Short or ambiguous keywords that must match a whole token ("game" must not hit "Gamelan"; "emo" not "Memoir"). */
private val WORD_ONLY_KEYWORDS: Set<String> = setOf("ost", "game", "score", "emo", "idol")

private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")

/** [genre] trimmed and lowercased; null when it is null or blank (no genre). */
internal fun normalizeGenre(genre: String?): String? =
    genre?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }

/**
 * The family of [genre] (case-insensitive). Null when the track has no genre, where blank counts as no genre.
 * OTHER when the genre matches no keyword.
 */
internal fun familyOf(genre: String?): SmartShuffleFamily? {
    val normalized = normalizeGenre(genre) ?: return null
    val tokens by lazy(LazyThreadSafetyMode.NONE) { normalized.split(NON_WORD).filter { it.isNotEmpty() }.toSet() }
    for ((family, keywords) in FAMILY_KEYWORDS) {
        for (keyword in keywords) {
            val matches = if (keyword in WORD_ONLY_KEYWORDS) keyword in tokens else normalized.contains(keyword)
            if (matches) return family
        }
    }
    return SmartShuffleFamily.OTHER
}
