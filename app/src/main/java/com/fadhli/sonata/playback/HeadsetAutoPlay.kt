package com.fadhli.sonata.playback

// i51-a STUB: contract only, written test-first. Bodies are TODO() until the
// playback-engineer implements them; signatures may change if the tests still hold.

/**
 * Whether Sonata should resume the queue because a headset output just appeared.
 * True only on a real none -> at least-one transition, with the preference on, a
 * non-empty queue, nothing already playing, and no other app playing.
 */
fun shouldAutoPlay(
    enabled: Boolean,
    headsetWasConnected: Boolean,
    headsetIsConnected: Boolean,
    queueSize: Int,
    isPlaying: Boolean,
    otherAppPlaying: Boolean,
): Boolean = TODO("i51-a: shouldAutoPlay not implemented yet")

/** Whether an output device of [type] counts as a headset on a device running API [sdkInt]. */
fun isHeadsetOutput(type: Int, sdkInt: Int): Boolean = TODO("i51-a: isHeadsetOutput not implemented yet")

/**
 * Tracks whether a headset output is connected, from successive output-device lists.
 *
 * The first [update] is the starting state (the callback's initial call lists devices already connected),
 * never a connection. Later updates return true only on the update where no headset was connected and at
 * least one now is; further device entries for the same connection return false.
 */
class HeadsetConnectionTracker(private val sdkInt: Int) {

    /** Whether a headset output was connected as of the last [update]. */
    val isConnected: Boolean
        get() = TODO("i51-a: HeadsetConnectionTracker.isConnected not implemented yet")

    /** [outputDeviceTypes] are the `AudioDeviceInfo.type` values of the current output devices. */
    fun update(outputDeviceTypes: List<Int>): Boolean =
        TODO("i51-a: HeadsetConnectionTracker.update not implemented yet")
}
