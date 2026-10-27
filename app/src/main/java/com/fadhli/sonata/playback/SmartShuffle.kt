package com.fadhli.sonata.playback

import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.smartshuffle.SmartShuffleSignals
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

// ---- i67-b: learned transitions, skip penalties, similarity setting. CONTRACT ONLY: the values are the PM's
// decisions (handoff i67-b); the code that uses them is still the i67-a body until the implementers land.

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
    // i67-b CONTRACT (stub, not read yet): the smart-shuffle session's start (null = no session, so no session
    // penalty) and the "how similar" level. Learned transitions and skipped suggestions come in through [signals].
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

    var follows = lastQueued
    while (picked.size < count) {
        val outOfFamily = random.nextDouble() < SMART_SHUFFLE_OUT_OF_FAMILY_SHARE
        val first = if (outOfFamily) unrelated else related
        val second = if (outOfFamily) related else unrelated
        val pool = (first.filterNot { it.id in pickedIds }).ifEmpty { second.filterNot { it.id in pickedIds } }
        val next = if (pool.isNotEmpty()) {
            pickFromPool(pool, follows, signals, random)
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
    ratings.isEmpty() && favorites.isEmpty() && listens.isEmpty() && tapCounts.isEmpty()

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
 * Spread, then basket, then uniform track. [pool] is non-empty. The spread rule (no shared artist or album with
 * [follows]) gives way when every track in the pool breaks it.
 */
private fun pickFromPool(pool: List<Track>, follows: Track?, signals: SmartShuffleSignals, random: Random): Track {
    val spread = if (follows == null) {
        pool
    } else {
        pool.filter { it.albumId != follows.albumId && !sharesArtist(follows.artists, it) }.ifEmpty { pool }
    }
    val baskets = spread.groupBy { basketOf(it, signals) }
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
    return members[random.nextInt(members.size)]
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
