package com.fadhli.sonata.playback

import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.smartshuffle.SmartShuffleSignals
import kotlin.math.pow
import kotlin.random.Random

/** Smart shuffle keeps about this many tracks in Up Next. */
internal const val SMART_SHUFFLE_TARGET = 20

/** A track listened to within this window is skipped by the picker (cooldown). */
internal const val SMART_SHUFFLE_COOLDOWN_MS = 24L * 60 * 60 * 1000

/** The first relaxed cooldown, used when the full cooldown leaves fewer than [SMART_SHUFFLE_TARGET] candidates. */
internal const val SMART_SHUFFLE_RELAXED_COOLDOWN_MS = 6L * 60 * 60 * 1000

/** Per pick, the chance the pick comes from tracks outside the reference's family. i67-b turns it into a setting. */
internal const val SMART_SHUFFLE_OUT_OF_FAMILY_SHARE = 0.15

/** Untagged tracks are related to a reference by a shared artist, or by years at most this far apart. */
internal const val SMART_SHUFFLE_YEAR_WINDOW = 5

/** At least this many LISTENED plays makes a track "often listened" (HIGH basket). */
internal const val SMART_SHUFFLE_OFTEN_LISTENED = 3

/** Basket weights (HIGH: favorite, rating 4-5 or often listened; MID: listened or tapped; NEW: neither). */
internal const val SMART_SHUFFLE_HIGH_WEIGHT = 0.5
internal const val SMART_SHUFFLE_MID_WEIGHT = 0.3
internal const val SMART_SHUFFLE_NEW_WEIGHT = 0.2

// ---- i67-b: learned transitions, skip penalties, similarity setting. The values are the PM's decisions (handoff i67-b).

/** Two LISTENED plays are one transition when the second started at most this long after the first's listened end. */
internal const val SMART_SHUFFLE_TRANSITION_WINDOW_MS = 30L * 60 * 1000

/** Confidence constant K: the learned weight counts n / (n + K) where n = transitions out of the reference's group. */
internal const val SMART_SHUFFLE_CONFIDENCE_K = 50

/** A SKIPPED smart-shuffle suggestion counts against its track for this long. */
internal const val SMART_SHUFFLE_SKIP_WINDOW_MS = 60L * 24 * 60 * 60 * 1000

/** Persistent per-track penalty: each skipped suggestion in the window multiplies the track's weight by this. */
internal const val SMART_SHUFFLE_SKIP_TRACK_FACTOR = 0.5

/** Floor of the persistent per-track penalty. */
internal const val SMART_SHUFFLE_SKIP_TRACK_FLOOR = 0.125

/** Session penalty per skipped suggestion (this session only): candidates sharing an artist. */
internal const val SMART_SHUFFLE_SESSION_ARTIST_FACTOR = 0.5
internal const val SMART_SHUFFLE_SESSION_ARTIST_FLOOR = 0.25

/** Session penalty per skipped suggestion (this session only): candidates sharing the exact genre. */
internal const val SMART_SHUFFLE_SESSION_GENRE_FACTOR = 0.75
internal const val SMART_SHUFFLE_SESSION_GENRE_FLOOR = 0.5

/**
 * Ceiling on how far learned history can raise the out-of-family share: at most this multiple of the setting
 * (strict 0.15, balanced 0.45) and never above [SMART_SHUFFLE_OUT_SHARE_MAX] (free 0.60).
 */
internal const val SMART_SHUFFLE_OUT_SHARE_MAX_FACTOR = 3.0
internal const val SMART_SHUFFLE_OUT_SHARE_MAX = 0.60

/** Artist-transition boost: the artist count at which the boost starts, and the count at which it reaches [SMART_SHUFFLE_ARTIST_BOOST_MAX]. */
internal const val SMART_SHUFFLE_ARTIST_BOOST_MIN_COUNT = 3
internal const val SMART_SHUFFLE_ARTIST_BOOST_FULL_COUNT = 10
internal const val SMART_SHUFFLE_ARTIST_BOOST_MAX = 2.0

/**
 * The "how similar" setting (i67-b): the share of picks drawn from outside the playing track's family, per level.
 * [balanced] equals i67-a's [SMART_SHUFFLE_OUT_OF_FAMILY_SHARE], so nothing changes until the setting is changed.
 * The learned weights shape how this share is spread over the other families; they do not change its size.
 */
enum class SmartShuffleSimilarity(val outOfFamilyShare: Double) {
    STRICT(0.05),
    BALANCED(0.15),
    FREE(0.40),
}

/**
 * Weighted smart-shuffle pick (i67-a). Up to [count] distinct tracks, ONE AT A TIME. Each pick is relative to
 * [playing] (the track playing now; null when there is none), and the spread rule compares it with the track the
 * pick directly follows ([lastQueued] for the first pick, then the previous pick).
 *
 * Hard filters, in order: rating 1 or 2 is never picked; [alreadyQueued] and [playing] are never picked; the
 * listen cooldown ([SMART_SHUFFLE_COOLDOWN_MS]) applies, relaxed to [SMART_SHUFFLE_RELAXED_COOLDOWN_MS] and then
 * off when fewer than [SMART_SHUFFLE_TARGET] candidates remain. The ladder is decided once per call.
 *
 * Then: related pool (family, year/artist for untagged) versus the rest, with the rest picked with probability
 * [SMART_SHUFFLE_OUT_OF_FAMILY_SHARE]; the other pool when the chosen one is empty; spread (no shared artist or
 * album with the followed track; gives way when every candidate breaks it); then a basket by weight among the
 * non-empty baskets, then a uniform track within it.
 *
 * With no genre anywhere in the pool or on [playing] and empty [signals], it is a plain uniform pick over the
 * filtered library (today's behaviour). Empty library, or nothing left, returns fewer than [count] (or none).
 *
 * Ladder when a pool is empty: related -> unrelated -> the whole filtered pool -> plain random over the library
 * minus rating 1-2 and the session (cooldown ignored).
 */
internal fun pickSmartShuffleTracks(
    library: List<Track>,
    signals: SmartShuffleSignals,
    alreadyQueued: Set<Long>,
    playing: Track?,
    lastQueued: Track?,
    count: Int,
    now: Long,
    random: Random,
    // i67-b: the smart-shuffle session's start (null = no session, so no session penalty) and the "how similar"
    // level. Learned transitions and skipped suggestions come in through [signals].
    sessionStartedAt: Long? = null,
    similarity: SmartShuffleSimilarity = SmartShuffleSimilarity.BALANCED,
): List<Track> {
    if (count <= 0 || library.isEmpty()) return emptyList()

    val sessionIds = if (playing == null) alreadyQueued else alreadyQueued + playing.id
    // Hard filters (a), (b): never rating 1-2, never in the session. Also the last rung of the ladder.
    val eligible = library.filter { it.id !in sessionIds && signals.ratings[it.id] !in LOW_RATINGS }
    if (eligible.isEmpty()) return emptyList()

    val filtered = applyCooldown(eligible, signals, now)

    val picked = ArrayList<Track>(minOf(count, eligible.size))
    val pickedIds = HashSet<Long>()

    // No genre on the reference or any candidate and no history: today's plain uniform pick, no preferences.
    val plain = signals.isEmpty() && normalizeGenre(playing?.genre) == null && filtered.all { normalizeGenre(it.genre) == null }
    if (plain) {
        val remaining = ArrayList(filtered)
        while (picked.size < count && remaining.isNotEmpty()) {
            picked += remaining.removeAt(random.nextInt(remaining.size))
        }
        return picked
    }

    val related = ArrayList<Track>()
    val unrelated = ArrayList<Track>()
    val reference = Reference(playing)
    for (candidate in filtered) {
        if (reference.isRelatedTo(candidate)) related += candidate else unrelated += candidate
    }
    val weighting = Weighting(library, signals, playing, now, sessionStartedAt)
    val learning = GroupLearning.of(playing, signals.learned, filtered)
    val outOfFamilyShare = learning?.effectiveOutOfFamilyShare(similarity.outOfFamilyShare) ?: similarity.outOfFamilyShare

    var follows = lastQueued
    while (picked.size < count) {
        val outOfFamily = random.nextDouble() < outOfFamilyShare
        val first = if (outOfFamily) unrelated else related
        val second = if (outOfFamily) related else unrelated
        val firstPool = first.filterNot { it.id in pickedIds }
        val fromUnrelated = if (firstPool.isNotEmpty()) outOfFamily else !outOfFamily
        val pool = firstPool.ifEmpty { second.filterNot { it.id in pickedIds } }
        val next = if (pool.isNotEmpty()) {
            pickFromPool(pool, follows, signals, weighting, if (fromUnrelated) learning else null, random)
        } else {
            // Filtered pool exhausted (only when the cooldown was applied): plain random over the eligible library.
            val rest = eligible.filterNot { it.id in pickedIds }
            if (rest.isEmpty()) break
            rest[random.nextInt(rest.size)]
        }
        picked += next
        pickedIds += next.id
        follows = next
    }
    return picked
}

private val LOW_RATINGS = 1..2

private fun SmartShuffleSignals.isEmpty(): Boolean =
    ratings.isEmpty() && favorites.isEmpty() && listens.isEmpty() && tapCounts.isEmpty() &&
        learned.genrePairs.isEmpty() && learned.artistPairs.isEmpty() && skippedSuggestions.isEmpty()

/**
 * Cooldown (hard filter c), decided once per call: 24 h, then 6 h, then none, taking the first window that leaves at
 * least [SMART_SHUFFLE_TARGET] candidates.
 */
private fun applyCooldown(eligible: List<Track>, signals: SmartShuffleSignals, now: Long): List<Track> {
    for (window in longArrayOf(SMART_SHUFFLE_COOLDOWN_MS, SMART_SHUFFLE_RELAXED_COOLDOWN_MS)) {
        val rested = eligible.filter { track ->
            val last = signals.listens[track.id]?.lastListenedAt
            last == null || now - last >= window
        }
        if (rested.size >= SMART_SHUFFLE_TARGET) return rested
    }
    return eligible
}

/** The playing track's attributes, precomputed once per call; [isRelatedTo] is decision 4 of the handoff. */
private class Reference(track: Track?) {
    private val genre = normalizeGenre(track?.genre)
    private val family = familyOf(track?.genre)
    private val artists = track?.artists.orEmpty()
    private val year = track?.year
    private val familyCache = HashMap<String, SmartShuffleFamily?>()

    fun isRelatedTo(candidate: Track): Boolean {
        val candidateGenre = normalizeGenre(candidate.genre)
        if (family != null && candidateGenre != null) {
            val candidateFamily = familyCache.getOrPut(candidateGenre) { familyOf(candidateGenre) }
            if (family != candidateFamily) return false
            return family != SmartShuffleFamily.OTHER || genre == candidateGenre
        }
        // Untagged on either side: only a shared artist or a close year connects them.
        if (sharesArtist(artists, candidate)) return true
        val candidateYear = candidate.year
        return year != null && candidateYear != null && kotlin.math.abs(year - candidateYear) <= SMART_SHUFFLE_YEAR_WINDOW
    }
}

private fun sharesArtist(artists: List<String>, other: Track): Boolean =
    artists.any { a -> other.artists.any { b -> a.equals(b, ignoreCase = true) } }

private enum class Basket { HIGH, MID, NEW }

private fun basketOf(track: Track, signals: SmartShuffleSignals): Basket {
    val listened = signals.listens[track.id]?.listenedCount ?: 0
    val rating = signals.ratings[track.id] ?: 0
    return when {
        track.id in signals.favorites || rating >= 4 || listened >= SMART_SHUFFLE_OFTEN_LISTENED -> Basket.HIGH
        listened > 0 || (signals.tapCounts[track.id] ?: 0) > 0 -> Basket.MID
        else -> Basket.NEW
    }
}

/**
 * Spread, then (for the unrelated pool, when there is learned history) the group by learned weight, then a basket,
 * then a track by its penalty/boost weight. [pool] is non-empty. The spread rule (no shared artist or album with
 * [follows]) gives way when every track in the pool breaks it.
 */
private fun pickFromPool(
    pool: List<Track>,
    follows: Track?,
    signals: SmartShuffleSignals,
    weighting: Weighting,
    learning: GroupLearning?,
    random: Random,
): Track {
    val spread = if (follows == null) {
        pool
    } else {
        pool.filter { it.albumId != follows.albumId && !sharesArtist(follows.artists, it) }.ifEmpty { pool }
    }
    val candidates = if (learning != null) learning.chooseGroup(spread, random) else spread
    val baskets = candidates.groupBy { basketOf(it, signals) }
    val weights = listOf(
        Basket.HIGH to SMART_SHUFFLE_HIGH_WEIGHT,
        Basket.MID to SMART_SHUFFLE_MID_WEIGHT,
        Basket.NEW to SMART_SHUFFLE_NEW_WEIGHT,
    ).filter { baskets.containsKey(it.first) }
    var roll = random.nextDouble() * weights.sumOf { it.second }
    var chosen = weights.last().first
    for ((basket, weight) in weights) {
        if (roll < weight) {
            chosen = basket
            break
        }
        roll -= weight
    }
    val members = baskets.getValue(chosen)
    return weighting.pickWeighted(members, random)
}

/**
 * Per-track weight inside a basket (i67-b): the persistent skip penalty of the track, the session penalties of its
 * artist and exact genre, and the artist-transition boost. All 1.0 when nothing applies, in which case [pickWeighted]
 * is the plain uniform draw of i67-a (same random consumption).
 */
private class Weighting(
    library: List<Track>,
    signals: SmartShuffleSignals,
    playing: Track?,
    now: Long,
    sessionStartedAt: Long?,
) {
    /** Skipped suggestions per track inside the window and not cleared by a later listen. */
    private val trackSkips: Map<Long, Int> = signals.skippedSuggestions
        .filter { skip ->
            val last = signals.listens[skip.trackId]?.lastListenedAt
            now - skip.startedAt <= SMART_SHUFFLE_SKIP_WINDOW_MS && (last == null || last <= skip.startedAt)
        }
        .groupingBy { it.trackId }
        .eachCount()

    /**
     * The tracks skipped as suggestions in this session, resolved by id from the library passed to the pick. The row of
     * the track playing right now is ignored: an in-progress play has listenedMs 0 for its first 30 s, which reads as a skip.
     */
    private val sessionSkipped: List<Track> =
        if (sessionStartedAt == null || signals.skippedSuggestions.isEmpty()) {
            emptyList()
        } else {
            val byId = library.associateBy { it.id }
            signals.skippedSuggestions
                .filter { it.startedAt >= sessionStartedAt && it.trackId != playing?.id }
                .mapNotNull { byId[it.trackId] }
        }
    private val sessionSkippedGenres: List<String?> = sessionSkipped.map { normalizeGenre(it.genre) }

    private val artistPairs = signals.learned.artistPairs
    private val referenceArtist: String? = if (artistPairs.isEmpty() || playing == null) null else primaryArtistKey(playing)

    private val active = trackSkips.isNotEmpty() || sessionSkipped.isNotEmpty() || referenceArtist != null

    fun pickWeighted(members: List<Track>, random: Random): Track {
        if (!active || members.size == 1) return members[random.nextInt(members.size)]
        val weights = DoubleArray(members.size) { weightOf(members[it]) }
        if (weights.all { it == 1.0 }) return members[random.nextInt(members.size)]
        var roll = random.nextDouble() * weights.sum()
        for (i in members.indices) {
            if (roll < weights[i]) return members[i]
            roll -= weights[i]
        }
        return members.last()
    }

    private fun weightOf(track: Track): Double {
        var weight = 1.0
        trackSkips[track.id]?.let { weight *= penalty(it, SMART_SHUFFLE_SKIP_TRACK_FACTOR, SMART_SHUFFLE_SKIP_TRACK_FLOOR) }
        if (sessionSkipped.isNotEmpty()) {
            val artistSkips = sessionSkipped.count { sharesArtist(it.artists, track) }
            if (artistSkips > 0) weight *= penalty(artistSkips, SMART_SHUFFLE_SESSION_ARTIST_FACTOR, SMART_SHUFFLE_SESSION_ARTIST_FLOOR)
            val genre = normalizeGenre(track.genre)
            if (genre != null) {
                val genreSkips = sessionSkippedGenres.count { it == genre }
                if (genreSkips > 0) weight *= penalty(genreSkips, SMART_SHUFFLE_SESSION_GENRE_FACTOR, SMART_SHUFFLE_SESSION_GENRE_FLOOR)
            }
        }
        if (referenceArtist != null) {
            weight *= artistBoost(artistPairs[referenceArtist to primaryArtistKey(track)] ?: 0)
        }
        return weight
    }

    private fun penalty(skips: Int, factor: Double, floor: Double): Double = maxOf(floor, factor.pow(skips))

    /**
     * 1.0 below [SMART_SHUFFLE_ARTIST_BOOST_MIN_COUNT] transitions, then linear up to [SMART_SHUFFLE_ARTIST_BOOST_MAX]
     * at [SMART_SHUFFLE_ARTIST_BOOST_FULL_COUNT] (the line starts at 1.0 one count below the minimum, so it is continuous).
     */
    private fun artistBoost(count: Int): Double {
        if (count < SMART_SHUFFLE_ARTIST_BOOST_MIN_COUNT) return 1.0
        val start = SMART_SHUFFLE_ARTIST_BOOST_MIN_COUNT - 1
        val progress = (minOf(count, SMART_SHUFFLE_ARTIST_BOOST_FULL_COUNT) - start).toDouble() /
            (SMART_SHUFFLE_ARTIST_BOOST_FULL_COUNT - start)
        return 1.0 + (SMART_SHUFFLE_ARTIST_BOOST_MAX - 1.0) * progress
    }
}

/**
 * Learned family weights for one pick call (i67-b), for a reference whose genre group is [reference]. [total] is
 * n = count(reference -> *), [confidence] is n / (n + K), and [groupCount] is the smoothing constant K (the number of
 * groups candidates can fall into, reference included). Null when the reference has no genre group or no history.
 */
private class GroupLearning(
    private val reference: GenreKey,
    private val pairs: Map<Pair<GenreKey, GenreKey>, Int>,
    private val total: Int,
    private val groupCount: Int,
) {
    private val confidence = total.toDouble() / (total + SMART_SHUFFLE_CONFIDENCE_K)
    private val keyCache = HashMap<String?, GenreKey>()

    private fun keyOf(track: Track): GenreKey = keyCache.getOrPut(track.genre) { genreKeyOf(track.genre) }

    /** Smoothed learned share of group [to] after the reference: (count + 1) / (n + K). */
    private fun learnedShare(to: GenreKey): Double = ((pairs[reference to to] ?: 0) + 1.0) / (total + groupCount)

    /**
     * The out-of-family share for this reference. [base] (the setting) is the starting point: when the reference is
     * left more often than [base] (leave rate L = share of transitions out of its group that go elsewhere), the
     * confidence-weighted excess raises the share, out = base + confidence * max(0, L - base). The history only
     * shapes the distribution, not the size (decision 3), so the result is capped at [SMART_SHUFFLE_OUT_SHARE_MAX_FACTOR]
     * times [base] and at [SMART_SHUFFLE_OUT_SHARE_MAX]: strict stays near 1 in 20, balanced under 1 in 2, free at 3 in 5.
     */
    fun effectiveOutOfFamilyShare(base: Double): Double {
        val leaveRate = (total - (pairs[reference to reference] ?: 0)).toDouble() / total
        val raw = base + confidence * maxOf(0.0, leaveRate - base)
        return minOf(raw, base * SMART_SHUFFLE_OUT_SHARE_MAX_FACTOR, SMART_SHUFFLE_OUT_SHARE_MAX)
    }

    /** The candidates of one group of [pool], drawn by the learned/static blend of the groups' weights. */
    fun chooseGroup(pool: List<Track>, random: Random): List<Track> {
        val groups = pool.groupBy { keyOf(it) }
        if (groups.size <= 1) return pool
        val staticTotal = pool.size.toDouble()
        val learnedTotal = groups.keys.sumOf { learnedShare(it) }
        val entries = groups.entries.toList()
        val weights = DoubleArray(entries.size) { i ->
            val (key, members) = entries[i]
            confidence * (learnedShare(key) / learnedTotal) + (1 - confidence) * (members.size / staticTotal)
        }
        var roll = random.nextDouble() * weights.sum()
        for (i in entries.indices) {
            if (roll < weights[i]) return entries[i].value
            roll -= weights[i]
        }
        return entries.last().value
    }

    companion object {
        fun of(playing: Track?, learned: LearnedTransitions, candidates: List<Track>): GroupLearning? {
            val reference = genreKeyOf(playing?.genre).takeIf { it != GenreKey.None } ?: return null
            val total = learned.genrePairs.entries.sumOf { (key, count) -> if (key.first == reference) count else 0 }
            if (total == 0) return null
            val groups = HashSet<GenreKey>()
            groups += reference
            val seen = HashSet<String?>()
            for (c in candidates) if (seen.add(c.genre)) groups += genreKeyOf(c.genre)
            return GroupLearning(reference, learned.genrePairs, total, groups.size)
        }
    }
}

/** How many tracks to add to bring an Up Next of [upNextCount] tracks up to [target]; never negative. */
internal fun smartShuffleTopUpCount(upNextCount: Int, target: Int = SMART_SHUFFLE_TARGET): Int =
    (target - upNextCount).coerceAtLeast(0)

/**
 * True when nothing follows the current item in a queue of [queueSize]: the current item is the last
 * one. False when nothing is current ([currentIndex] out of range) or the queue is empty.
 */
internal fun isUpNextEmpty(currentIndex: Int, queueSize: Int): Boolean =
    queueSize > 0 && currentIndex == queueSize - 1
