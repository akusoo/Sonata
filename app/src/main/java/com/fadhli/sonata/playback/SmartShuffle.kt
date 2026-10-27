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
 * CONTRACT STUB: the body is TODO; see docs/handoffs/i67-a-weighted-smart-shuffle.md.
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
): List<Track> = TODO("i67-a: weighted pick")

/** How many tracks to add to bring an Up Next of [upNextCount] tracks up to [target]; never negative. */
internal fun smartShuffleTopUpCount(upNextCount: Int, target: Int = SMART_SHUFFLE_TARGET): Int =
    (target - upNextCount).coerceAtLeast(0)

/**
 * True when nothing follows the current item in a queue of [queueSize]: the current item is the last
 * one. False when nothing is current ([currentIndex] out of range) or the queue is empty.
 */
internal fun isUpNextEmpty(currentIndex: Int, queueSize: Int): Boolean =
    queueSize > 0 && currentIndex == queueSize - 1
