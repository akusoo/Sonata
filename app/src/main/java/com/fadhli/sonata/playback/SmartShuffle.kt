package com.fadhli.sonata.playback

import com.fadhli.sonata.data.model.Track
import kotlin.random.Random

/** Smart shuffle keeps about this many tracks in Up Next. */
internal const val SMART_SHUFFLE_TARGET = 20

/**
 * Up to [count] distinct tracks picked at random from [library], skipping any whose id is in
 * [alreadyQueued] (the current track and everything in Up Next). Never repeats a track, so a small
 * library yields fewer than [count] (or none) rather than padding.
 */
internal fun pickSmartShuffleTracks(
    library: List<Track>,
    alreadyQueued: Set<Long>,
    count: Int,
    random: Random,
): List<Track> = TODO("3c-8: not implemented yet")

/** How many tracks to add to bring an Up Next of [upNextCount] tracks up to [target]; never negative. */
internal fun smartShuffleTopUpCount(upNextCount: Int, target: Int = SMART_SHUFFLE_TARGET): Int =
    TODO("3c-8: not implemented yet")

/**
 * True when nothing follows the current item in a queue of [queueSize]: the current item is the last
 * one. False when nothing is current ([currentIndex] out of range) or the queue is empty.
 */
internal fun isUpNextEmpty(currentIndex: Int, queueSize: Int): Boolean =
    TODO("3c-8: not implemented yet")
